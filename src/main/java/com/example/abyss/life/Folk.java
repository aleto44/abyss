package com.example.abyss.life;

import com.example.abyss.item.Bag;
import com.example.abyss.item.Injuries;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Numbers;
import com.example.abyss.life.Actor.Doing;
import com.example.abyss.life.Look.Held;
import com.example.abyss.life.Soul.Mode;
import com.example.abyss.life.Walks.Route;
import com.example.abyss.world.World;
import com.example.abyss.world.gen.island.TownMap;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.VoxelType;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The people of the island as they answer to what is done to them. Their days go by the clock ({@link Timeline}) and cost nothing;
 * this is the layer of what has happened on top of that. Whoever is spoken to, scared, hit or called leaves their day and is moved
 * step by step from then on ({@link Soul}), until they have found back to where they should be by now. The dead stay away from
 * theirs, and what they did isn't done ({@link Piles}). What lasts is saved with the world. Main thread only.
 */
public final class Folk {

    /** Where things go that somebody lets fall. */
    public interface Litter {
        void drop(Item i, double x, double y, double z);

        /** Something that flew came to a wall or the ground there. */
        default void sticks(Shots.Shot s, double x, double y, double z) {
            drop(s.item, x, y, z);
        }
    }

    /** What there is to be blamed for. */
    public enum Crime {
        THEFT(7, 0), HOLD_UP(22, 40), BLOW(15, 25), KILLING(48, 300), GUARD_BLOW(26, 60), GUARD_KILLING(55, 500), BREAKING(4, 6);

        final float anger;
        final int fine;

        Crime(float anger, int fine) {
            this.anger = anger;
            this.fine = fine;
        }
    }

    /** Something somebody calls out. */
    public record Said(Person who, String what, double until) {
    }

    /** Within so many blocks of a visitor people are followed; further than that from everybody, whoever is off their day is simply back in it. */
    private static final double NEAR = 60;
    private static final double GONE = 150;
    /** From how far people see what somebody does, guards from further. */
    private static final double SEES = 18;
    private static final double WATCHES = 30;
    private static final double HEARS = 11;
    /** Seconds a body lies there, and days until somebody new has come for the place. */
    private static final double LIES = 700;
    private static final double NEWCOMER = 2 * 1200;

    final World world;
    final List<Person> people;
    final Piles piles;
    final TownMap map;
    private final Walks.Now stands;
    private final Walks now;
    private final Ways ways;
    private final Repairs repairs;
    private final List<Visitor> visitors = new ArrayList<>();
    private final Map<String, Standing> standings = new HashMap<>();
    private final List<Person> near = new ArrayList<>();
    /** Everybody who is off their day, the dead too. */
    final Set<Person> off = new LinkedHashSet<>();
    /** Those of them who aren't of the island ({@link Stranger}). */
    final List<Person> strangers = new ArrayList<>();
    /** Strangers too far off for anything but to be seen, and their lights. */
    final List<Person> afar = new ArrayList<>();
    private final Wits wits = new Wits(this);
    /** Seconds from one {@link #tick} to the next. */
    static final float TICK = 1 / 60f;
    private final List<Said> said = new ArrayList<>();
    /** What guards shot. */
    public final Shots shots = new Shots();
    /** Waits for what is worked out in the background: for who runs time faster than it goes, and wants it to come out the same. */
    public boolean patient;
    public Litter litter = (i, x, y, z) -> { };
    private final Timeline.Moment moment = new Timeline.Moment();
    /** The time everybody's day goes by, and the world's age. */
    double t;
    private double age;
    private int ticks;
    private int searches;
    private final Clock clock;
    public final Doors doors;
    /** The doors that players built, once there are players. */
    private Gates gates;
    private final Timeline.Moment soon = new Timeline.Moment();

    /** The time everybody's day goes by, at the simulation's last tick. */
    public double days(com.example.abyss.world.air.Air air) {
        return clock.set(air.day, air.time(), air.age());
    }

    /** How far between the last tick and this one things are drawn. */
    float alpha = 1;

    Folk(World world, List<Person> people, Piles piles, TownMap map, long seed, Clock clock, Doors doors) {
        this.clock = clock;
        this.doors = doors;
        this.world = world;
        this.people = people;
        this.piles = piles;
        this.map = map;
        stands = new Walks.Now(world);
        stands.doors = doors;
        now = new Walks(stands).round(map);
        ways = new Ways(seed, map);
        repairs = new Repairs(this, world, map, seed);
    }

    /** Whoever walks opens these too. */
    public void gates(Gates g) {
        gates = g;
        stands.gates = g;
    }

    List<Visitor> visitors() {
        return visitors;
    }

    void close() {
        ways.close();
        repairs.close();
    }

    public void welcome(Visitor v) {
        visitors.add(v);
    }

    /** Somebody is gone. What the town has against them it keeps. */
    public void leave(Visitor v) {
        visitors.remove(v);
        for (Person p : off) {
            p.talk = p.talk == v ? null : p.talk;
            p.told = p.told == v ? null : p.told;
            if (p.soul != null && p.soul.at == v) {
                p.soul.at = null;
                if (p.soul.mode != Soul.Mode.DEAD && p.soul.mode != Soul.Mode.WORK) {
                    p.soul.go(Soul.Mode.BACK, t, 200);
                }
            }
        }
    }

    /** Whoever isn't at what their day says, where they are and what they are at, for who looks for a fault. */
    public String state() {
        StringBuilder b = new StringBuilder(broken() + " broken");
        for (Person p : off) {
            Soul s = p.soul;
            b.append(String.format("%n  %s %s at %.1f %.1f %.1f, carries %s, does %s, way %s", p.id, s.mode, s.x, s.y, s.z, s.carried, s.stance.doing, s.way == null ? "none" : String.format("%.0f of %.0f", s.along, s.way.length())));
            for (Visitor v : visitors) {
                b.append(String.format(", %.0f from %s", Math.hypot(s.x - v.x(), s.z - v.z()), v.id()));
            }
        }
        return b.append(repairs).toString();
    }

    public Standing standing(Visitor v) {
        return standings.computeIfAbsent(v.id(), k -> new Standing());
    }

    /** Everybody close enough to a visitor to matter. */
    public List<Person> near() {
        return near;
    }

    public List<Said> said() {
        return said;
    }

    public double time() {
        return t;
    }

    public TownMap map() {
        return map;
    }

    // ------------------------------------------------------------------ what they say

    public String greets(Person p, Visitor v, int dice) {
        return p.lacks != null && standing(v).mood() == Standing.Mood.FINE && dice % 2 == 0 ? Words.missing(p.lacks, dice) : Words.greet(p, standing(v), yielding(v), clock.hour(t), dice + p.id.hashCode());
    }

    /** What somebody says who is woken. */
    public String mumbles(Person p, int dice) {
        return Words.mumble(p, clock.hour(t), dice);
    }

    public String works(Person p) {
        return p.lacks != null ? Words.missing(p.lacks, p.id.hashCode()) : Words.work(p, 0);
    }

    public String tells(Person p, int dice) {
        return Words.below(p, dice);
    }

    /** What there is to tell of the town just now: who is dead, what has run out, who is wanted. */
    public String news(Person p, Visitor v, int dice) {
        List<String> news = new ArrayList<>();
        for (Person o : people) {
            if (!Double.isNaN(o.died) && age - o.died < 1200 && o != p) {
                news.add((o.guard() >= 0 ? "They killed one of the guards. " : "They killed the " + o.role + ". ") + o.name() + ", that was.");
            }
        }
        Set<Held> short_ = new LinkedHashSet<>();
        for (Stock s : piles.all()) {
            double h = Piles.hour(t);
            if (s.live == 0 && s.planned(h) > 0) {
                short_.add(s.what);
            }
        }
        for (Held h : short_) {
            news.add("There's no " + Words.thing(h) + " to be had. Whoever was to bring it stands about with empty hands.");
        }
        if (repairs.broken() > 0) {
            news.add("Somebody broke " + repairs.broken() + " blocks out of our walls. The masons are at it.");
        }
        for (Map.Entry<String, Standing> e : standings.entrySet()) {
            if (e.getValue().mood() != Standing.Mood.FINE) {
                news.add(e.getKey().equals(v.id()) ? "The guards are asking about you. I said nothing." : "The guards are looking for somebody.");
            }
        }
        return Words.news(news, dice);
    }

    /** Whether a visitor is close enough to see what goes on at a place. */
    boolean watched(double x, double y, double z, double within) {
        for (Visitor v : visitors) {
            if (Math.hypot(v.x() - x, v.z() - z) < within && Math.abs(v.y() - y) < within) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ what is broken

    /** Something of the world changed at a block: if it was the town's they put it back. */
    public void changed(int x, int y, int z) {
        repairs.changed(x, y, z);
    }

    /** Whether a block is on somebody's plot, and looked after. */
    public boolean keeps(int x, int y, int z) {
        return repairs.at(x, y, z) != null;
    }

    /** How many blocks of the town are broken. */
    public int broken() {
        return repairs.broken();
    }

    /** Told of every block put back, and asked whether somebody stands in the way of one. */
    public interface Mending {
        void mended(int x, int y, int z);

        boolean occupied(int x, int y, int z);
    }

    public void mending(Mending m) {
        repairs.listener = m::mended;
        repairs.occupied = m::occupied;
    }

    /** A block was put where somebody may stand: they step off it, or up onto it. Nobody whose day it is stands where there was a wall. */
    void makeWay(int x, int y, int z) {
        for (Person p : off) {
            Soul s = p.soul;
            if (s == null || Math.abs(s.x - x - 0.5) > 0.75 || Math.abs(s.z - z - 0.5) > 0.75 || s.y >= y + 1 || s.y + 1.7 < y) {
                continue;
            }
            double best = Double.NaN;
            for (int k = 0; k < 8 && Double.isNaN(best); k++) {
                double a = k * Math.PI / 4;
                double tx = x + 0.5 + Math.cos(a) * 1.1;
                double tz = z + 0.5 + Math.sin(a) * 1.1;
                best = foot(tx, s.y + 0.5, tz);
                if (!Double.isNaN(best)) {
                    s.x = tx;
                    s.z = tz;
                }
            }
            s.y = Double.isNaN(best) ? y + 1 : best;
        }
    }

    /** Out of a hole or over rubble, hand and foot, where nobody could walk. True once they are there. */
    boolean scramble(Soul s, double x, double y, double z, float dt) {
        double d = Math.hypot(x - s.x, z - s.z);
        double step = Math.min(d, 1.5 * dt);
        s.way = null;
        if (d < 0.1) {
            s.y = y;
            return true;
        }
        s.x += (x - s.x) / d * step;
        s.z += (z - s.z) / d * step;
        double at = foot(s.x, s.y + 0.4, s.z);
        double up = Double.isNaN(at) ? s.y + (y - s.y) * step / d * 2 : at;
        s.y += Math.clamp(up - s.y, -dt * 6, dt * 3);
        s.turn(Math.atan2(z - s.z, x - s.x), dt * 7);
        s.stance.way = Stance.Way.CLING; // on all fours
        return false;
    }

    void say(Person p, String what) {
        say(p, what, 3.2);
    }

    void say(Person p, String what, double seconds) {
        said.removeIf(s -> s.who == p);
        said.add(new Said(p, what, age + seconds));
    }

    double age() {
        return age;
    }

    /** Somebody calls something out, or says it over their work. */
    public void calls(Person p, String what) {
        say(p, what, 1.6 + what.length() * 0.05);
    }

    /** The ground somebody could step on to there from a height, or NaN. */
    public double ground(double x, double y, double z) {
        return foot(x, y, z);
    }

    /** The first of a trade, or null if there is none, or they are dead. */
    Person who(String role) {
        for (Person p : people) {
            if (p.role.equals(role)) {
                return p.dead() ? null : p;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ time

    /**
     * One tick.
     *
     * @param time the time everybody's day goes by: it doesn't start over
     */
    public void tick(float dt, double time, double worldAge) {
        t = time;
        age = worldAge;
        searches = 2;
        if (ticks++ % 60 == 0) {
            now.forget();
        }
        piles.tick(t);
        repairs.tick(t);
        for (Standing s : standings.values()) {
            s.tick(dt);
        }
        said.removeIf(s -> s.until < age);
        if (ticks % 12 == 1) {
            gather();
        }
        for (int i = 0; i < near.size(); i++) {
            Person p = near.get(i);
            if (!p.off()) {
                if (pace != Pace.EVEN && ashore(p)) {
                    p.late += dt * (1 - pace.at(p, p.x, p.y + 0.9, p.z, p.walking ? 1.4 : 0));
                }
                place(p);
                if (p.walking && gates != null && gates.near(p.x, p.z)) {
                    for (double on = 0.1; on < Gates.REACH / 1.5; on += 0.1) {
                        p.doings.at(t - p.late + on, soon);
                        gates.ahead(p.x, p.y, p.z, soon.x, soon.y, soon.z, 1);
                    }
                }
            }
            if (p.talk != null && (p.dead() || away(p, p.talk) > p.hears() || p.talk.down())) {
                hush(p);
            }
        }
        if (!off.isEmpty()) {
            for (Person p : List.copyOf(off)) {
                Soul s = p.soul;
                float k = pace.at(p, s.x, s.y + 0.9, s.z, Math.hypot(s.x - s.wasX, s.z - s.wasZ) / Math.max(1e-3, dt));
                step(p, dt * k);
                if (s.nailed != null && p.soul == s) {
                    held(p, s);
                }
            }
        }
        doors.tick(world, near, visitors, clock.hour(t), dt);
        if (gates != null) {
            gates.tick(near, visitors, dt);
        }
        if (ticks % 20 == 0) {
            watch();
        }
        fly(dt);
    }

    /** No further from where they are nailed than that part of them reaches. */
    private static void held(Person p, Soul s) {
        double dx = s.x - s.nailed[0];
        double dz = s.z - s.nailed[2];
        double d = Math.hypot(dx, dz);
        double most = s.nailed[3];
        if (d > most) {
            s.x = s.nailed[0] + dx / d * most;
            s.z = s.nailed[2] + dz / d * most;
        }
        if (s.nailed[1] - s.y > 1.9) {
            s.y = s.nailed[1] - 1.9; // hanging from it
            s.high = Double.NaN;
        }
        s.flung = false;
        p.x = s.x;
        p.y = s.y;
        p.z = s.z;
    }

    /** Somebody is met who isn't of the island. They stay until they are told to {@link #goes go}. */
    public Stranger comes(String id, Stranger.Made made, double x, double y, double z, double yaw, Stranger.Mind mind) {
        Stranger s = new Stranger(this, id, made, x, y, z, yaw, mind);
        strangers.add(s.p);
        off.add(s.p);
        near.add(s.p);
        return s;
    }

    /** Somebody who is only to be seen from far off, and whom nobody can have to do with. */
    public Stranger afar(String id, Stranger.Made made, double x, double y, double z, double yaw) {
        Stranger s = new Stranger(this, id, made, x, y, z, yaw, new Stranger.Mind() {
            @Override
            public void goes(float dt) {
            }

            @Override
            public void struck(Visitor by, boolean dead) {
            }

            @Override
            public void swung(Swing swing) {
            }

            @Override
            public Item seen(Kind held) {
                return null;
            }
        });
        afar.add(s.p);
        return s;
    }

    public void nowhere(Stranger s) {
        afar.remove(s.p);
    }

    public void goes(Stranger s) {
        strangers.remove(s.p);
        off.remove(s.p);
        near.remove(s.p);
        said.removeIf(q -> q.who == s.p);
    }

    void fights(Person p, Visitor v) {
        Kind with = p.soul.weapon;
        leave(p, Mode.FIGHT, v, 60);
        p.soul.weapon = with;
        p.soul.landed = true;
        p.soul.strikes = Math.max(p.soul.strikes, t + 0.5);
    }

    void free(Person p) {
        p.soul.go(Mode.WORK, t, 1e9);
        p.soul.keeps = 0;
        p.soul.stance.draws = -1;
        if (p.soul.stance.swing != null) {
            p.soul.stance.swing.drop();
        }
        p.soul.landed = true;
    }

    /** Finds out who is near, and lets go of who is far. */
    private void gather() {
        near.clear();
        for (Person p : strangers) {
            for (Visitor v : visitors) {
                if (away(p, v) < NEAR) {
                    near.add(p);
                    break;
                }
            }
        }
        for (Person p : people) {
            if (p.off()) {
                p.x = p.soul.x;
                p.y = p.soul.y;
                p.z = p.soul.z;
            } else {
                if (!Double.isNaN(p.died) && age - p.died > NEWCOMER) {
                    newcomer(p);
                }
                place(p);
            }
            for (Visitor v : visitors) {
                if (away(p, v) < NEAR) {
                    near.add(p);
                    break;
                }
            }
        }
    }

    /** Where somebody is by their day. */
    private void place(Person p) {
        p.doings.at(t - p.late, moment);
        p.x = moment.x;
        p.y = moment.y;
        p.z = moment.z;
        p.yaw = moment.yaw;
        p.doing = moment.doing;
        p.holding = moment.held;
        p.walking = moment.pace > 0;
    }

    private static double away(Person p, Visitor v) {
        double dx = p.x - v.x();
        double dy = p.y - v.y();
        double dz = p.z - v.z();
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    // ------------------------------------------------------------------ out of their day and back

    /** Takes somebody out of their day. */
    private Soul leave(Person p, Mode to, Visitor v, double lasts) {
        if (p.soul == null) {
            p.soul = new Soul();
        }
        Soul s = p.soul;
        if (s.mode == Mode.PLAN) {
            place(p);
            s.put(p.x, p.y, p.z, p.yaw);
            s.carried = p.holding == p.lacks || p.holding != null && p.holding.shown() ? null : p.holding;
            s.weapon = null;
            s.stance.fallen = 0;
            s.stance.blow = -1;
            s.fresh = true;
            piles.upset(t);
            off.add(p);
        }
        p.talk = null;
        s.at = v;
        if (v != null) {
            s.lastX = v.x();
            s.lastY = v.y();
            s.lastZ = v.z();
            s.seen = t;
        }
        s.go(to, t, lasts);
        if (to != Mode.TALK && to != Mode.BACK && to != Mode.WORK) {
            letFall(p);
        }
        return s;
    }

    /** What they carry in both arms falls when they run or fight. */
    private void letFall(Person p) {
        Soul s = p.soul;
        if (Piles.goods(s.carried)) {
            litter.drop(new Item(Things.kind(s.carried), 1, p.role), s.x + Math.cos(s.yaw) * 0.5, s.y + 0.9, s.z + Math.sin(s.yaw) * 0.5);
            s.carried = null;
        }
    }

    /** Whether they stand on something that stays where it is: whoever is aboard a ship or a car can't leave it. */
    private boolean ashore(Person p) {
        return !Double.isNaN(foot(p.x, p.y, p.z)) && !p.role.equals("sailor") && !p.role.equals("captain") && !p.role.equals("boatman");
    }

    /** Whether the world is there where they are. */
    private boolean known(Person p) {
        return world.getBlock((int) Math.floor(p.x), (int) Math.floor(p.y), (int) Math.floor(p.z)) != World.UNLOADED;
    }

    private void rejoin(Person p) {
        if (p.mind != null) {
            free(p);
            return;
        }
        place(p);
        Soul s = p.soul;
        if (Piles.goods(p.holding) && s.carried != p.holding) {
            p.lacks = p.holding;
        }
        p.strayX = s.x - p.x;
        p.strayY = s.y - p.y;
        p.strayZ = s.z - p.z;
        p.strayed = Math.hypot(p.strayX, p.strayZ) < 2 ? 1 : 0;
        s.mode = Mode.PLAN;
        off.remove(p);
    }

    /** Somebody else has come for the place: another face, and nothing against anybody. */
    private void newcomer(Person p) {
        p.died = Double.NaN;
        p.before++;
        p.soul = null;
        p.flesh = null;
        p.health = p.tough();
        p.pockets = null;
        p.hooks = new ArrayList<>(p.look.hooks);
        p.colours = Looks.another(p.look, p.figure, p.id.hashCode() + p.before * 7);
        off.remove(p);
    }

    // ------------------------------------------------------------------ meeting them

    /** Stops to talk with somebody, or goes on. */
    public void talk(Person p, Visitor v, boolean on) {
        if (!on) {
            hush(p);
            return;
        }
        if (p.yields() || p.off() && p.soul.mode != Mode.BACK && p.soul.mode != Mode.WORK) {
            return;
        }
        if (p.isLeader()) {
            p.talk = v;
            return;
        }
        if (p.off() || ashore(p) && !held(p.doing)) {
            if (p.off() && p.soul.mode == Mode.WORK) {
                p.talk = v;
                return;
            }
            leave(p, Mode.TALK, v, 120);
        }
        p.talk = v;
    }

    /** What nobody turns round from to talk: they do it over their shoulder, and stay as they are. */
    private static boolean held(Doing d) {
        return switch (d) {
            case SLEEP, DOZE, SHOW, PUSH, CRANK, SIT, SIT_EAT, SIT_FISH, PRAY, SAW_UNDER, WIND, UNWIND, PUMP, HAUL_IN -> true;
            default -> false;
        };
    }

    private void hush(Person p) {
        p.talk = null;
        if (p.off() && p.soul.mode == Mode.TALK) {
            p.soul.go(Mode.BACK, t, 120);
        }
    }

    /** They say something to whoever talks with them. */
    public void speaks(Person p, float seconds) {
        p.speaks = age + seconds;
    }

    /** They stop in the middle of what they say: nobody listens any more. */
    public void falls(Person p) {
        p.speaks = Math.min(p.speaks, age);
    }

    /** The leader is given something he bought. What the hall buys at the desk goes the same way, only nobody sees it. */
    public void feeds(Person p, Kind k) {
        p.fed = k;
        p.fedAt = age;
    }

    /** What is in somebody's pockets and on their hooks, worked out the first time anybody looks. */
    public Bag pockets(Person p) {
        if (p.dead() && p.mind != null) {
            goods(p).frees();
        }
        if (p.dead() && p.flesh != null) {
            for (Item i : p.flesh.pulls()) { // whoever goes through them takes it out of them
                if (!goods(p).add(i)) {
                    litter.drop(i, p.x(), p.y() + 0.4, p.z());
                }
            }
        }
        return goods(p);
    }

    private Bag goods(Person p) {
        if (p.pockets == null) {
            p.pockets = Pockets.of(p.role, p.look.rank, p.look.guard, p.id.hashCode() * 31 + p.before);
        }
        return p.pockets;
    }

    /** Takes what somebody has in their hands. Null if there is nothing, or it is gone. */
    public Item takeHeld(Person p) {
        Item i = p.off() ? p.soul.carried == null ? null : new Item(Things.kind(p.soul.carried), 1, p.role) : p.holds();
        if (i == null) {
            return null;
        }
        if (p.off()) {
            p.soul.carried = null;
        } else {
            piles.upset(t);
            p.lacks = p.holding;
        }
        return i;
    }

    /** What somebody has in their hands who may be on their day or off it. */
    public Item held(Person p) {
        return p.off() ? p.soul.carried == null ? null : new Item(Things.kind(p.soul.carried), 1, p.role) : p.holds();
    }

    // ------------------------------------------------------------------ what the town takes amiss

    /** Whether somebody sees a visitor: near enough, not behind their back, with nothing between, and no mist round them. */
    boolean sees(Person w, Visitor v) {
        if (w.asleep() || w.off() && w.soul.blind > t) {
            return false;
        }
        double dx = v.x() - w.x;
        double dz = v.z() - w.z;
        double d = Math.sqrt(dx * dx + dz * dz + (v.y() - w.y) * (v.y() - w.y));
        if (v.hidden() && d > 2 || v.disguised() && d > 1.2) {
            return false;
        }
        // By day as far as one sees; in the dark as far as there is light on them, or their own light shows.
        double far = (w.guard() >= 0 || w.mind != null ? WATCHES : SEES) * Senses.seen(v.lit(), 0);
        if (d > Math.max(far, w.guard() >= 0 || w.mind != null ? v.glare() : v.glare() * 0.6)) {
            return false;
        }
        double yaw = w.off() ? w.soul.yaw : w.yaw;
        if (d > 2.5 && Math.abs(Math.IEEEremainder(Math.atan2(dz, dx) - yaw, 2 * Math.PI)) > 1.75) {
            return false;
        }
        return clear(w.x, w.y + 1.6, w.z, v.x(), v.y() + 0.61 * v.height(), v.z());
    }

    /** Whether somebody could see from one place to the other: from eyes to eyes. */
    public boolean sees(double x, double y, double z, double toX, double toY, double toZ) {
        return clear(x, y, z, toX, toY, toZ);
    }

    /** Whether nothing one can't see through is between two points. */
    boolean clear(double x, double y, double z, double toX, double toY, double toZ) {
        double d = Math.sqrt((toX - x) * (toX - x) + (toY - y) * (toY - y) + (toZ - z) * (toZ - z));
        int n = (int) Math.ceil(d / 0.3);
        for (int k = 1; k < n; k++) {
            double f = (double) k / n;
            int id = cube(x + (toX - x) * f, y + (toY - y) * f, z + (toZ - z) * f);
            if (id > 0 && VoxelType.isSolid(id) && VoxelType.byId(id) != VoxelType.GLASS) {
                return false;
            }
        }
        return !doors.between(x, y, z, toX, toY, toZ);
    }

    private int cube(double x, double y, double z) {
        return cube(world, x, y, z);
    }

    int at(double x, double y, double z) {
        return cube(world, x, y, z);
    }

    static int cube(World world, double x, double y, double z) {
        int qx = (int) Math.floor(x * 4);
        int qy = (int) Math.floor(y * 4);
        int qz = (int) Math.floor(z * 4);
        return world.getCube(qx >> 2, qy >> 2, qz >> 2, FineBlocks.sub(qx & 3, qy & 3, qz & 3));
    }

    /**
     * Somebody has done something. What nobody has seen or heard hasn't happened, as far as the town knows.
     *
     * @param worth  what was taken or broken is worth, in coins
     * @param victim to whom, or null
     * @return whether anybody noticed
     */
    public boolean crime(Visitor v, Crime c, int worth, double x, double y, double z, Person victim) {
        if (v == null) {
            return false; // it was no visitor's doing
        }
        List<Person> witnesses = new ArrayList<>();
        if (victim != null && victim.off() && (victim.soul.practice || victim.mind != null)) {
            return false; // what is done to a stranger below is no business of the town's
        }
        boolean loud = !v.quiet() && c != Crime.THEFT && c != Crime.HOLD_UP;
        for (Person p : near) {
            if (p.dead() || p.mind != null || p.delver() > 0 && p != victim) {
                continue; // delvers have seen worse, and mind their own business
            }
            if (p == victim ? !p.dead() : sees(p, v) || loud && Math.abs(p.y - y) < 5 && Math.hypot(p.x - x, p.z - z) < HEARS) {
                witnesses.add(p);
            }
        }
        if (witnesses.isEmpty()) {
            return false;
        }
        float anger = c.anger + Math.min(14, worth / 12f);
        int fine = c.fine + (c == Crime.THEFT || c == Crime.BREAKING ? worth : 0);
        if (witnesses.size() == 1 && victim != null && witnesses.getFirst() == victim && victim.guard() < 0) {
            // Nobody else has seen it: it depends on whether they get to tell.
            victim.told = v;
            victim.anger += anger;
            victim.fine += fine;
            say(victim, Words.shout(c, victim.isChild(), yielding(v), victim.id.hashCode() + ticks));
            startle(victim, v, c, true);
            return true;
        }
        Standing s = standing(v);
        s.add(anger, fine);
        s.fought |= c == Crime.GUARD_BLOW || c == Crime.GUARD_KILLING;
        s.killed += c == Crime.KILLING || c == Crime.GUARD_KILLING ? 1 : 0;
        s.guards += c == Crime.GUARD_KILLING ? 1 : 0;
        witnesses.sort(Comparator.comparingDouble(p -> away(p, v)));
        boolean shouted = false;
        if (victim != null && c == Crime.BLOW) {
            wits.rally(victim, v);
        }
        for (Person p : witnesses) {
            if (!shouted && p.guard() < 0) {
                shouted = true;
                say(p, Words.shout(c, p.isChild(), yielding(v), p.id.hashCode() + ticks));
            }
            if (p == victim || !p.off() || p.soul.mode != Mode.FIGHT || p.soul.at != v) { // those stand by them
                startle(p, v, c, p == victim);
            }
        }
        call(v, c != Crime.THEFT || s.anger >= Numbers.WANTED);
        return true;
    }

    /** Whether somebody buys finds behind the hall's back. The guards don't care, and they don't care about anybody's standing with the town. */
    public static boolean shady(Person p) {
        return p.role.equals(SMUGGLER) || p.role.equals(CONTACT);
    }

    /** What the town takes the smuggler at the port for, and their contact at the ropeway. */
    public static final String SMUGGLER = "pedlar";
    public static final String CONTACT = "crate keeper";

    /** Whether they are too strong for the town to stand up to: the fewer guards are left, the less that takes. */
    public boolean yielding(Visitor v) {
        return v.might() > Numbers.YIELD * (0.3f + 0.7f * guardsLeft());
    }

    /** How many of the guards are still there, from 0 to 1. */
    private float guardsLeft() {
        int all = 0;
        int left = 0;
        for (Person p : people) {
            if (p.guard() >= 0) {
                all++;
                left += Double.isNaN(p.died) ? 1 : 0;
            }
        }
        return all == 0 ? 0 : (float) left / all;
    }

    /** What somebody does who sees such a thing, or has it done to them. */
    private void startle(Person p, Visitor v, Crime c, boolean victim) {
        if (p.dead() || p.guard() >= 0 || p.isLeader()) {
            return; // the guards are told what to do together, and he has them for that
        }
        if (victim && c == Crime.HOLD_UP) {
            return; // see holdUp
        }
        if (p.off() && p.soul.gave) {
            return; // see gaveUp
        }
        if (victim && p.off() && p.soul.mode == Mode.FIGHT && p.soul.at == v) {
            p.soul.until = t + 25; // until they have had enough
            return;
        }
        boolean violent = c != Crime.THEFT && c != Crime.BREAKING;
        if (!violent && !victim) {
            return; // they call out, and leave the rest to the guards
        }
        if (!ashore(p)) {
            return;
        }
        boolean brave = !p.isChild() && victim && c != Crime.HOLD_UP && !yielding(v) && v.might() < 45 && (p.delver() > 0 || Words.sturdy(p.role)) && p.health() > wits.nerve(p, v) && !p.tired(age) && !p.disarmed() && !p.lamed();
        if (brave) {
            Soul s = leave(p, Mode.FIGHT, v, 25);
            s.weapon = Words.weapon(p.role, p.delver());
        } else if (!p.isChild() && yielding(v) && away(p, v) < 9) {
            leave(p, Mode.YIELD, v, 25);
        } else {
            leave(p, Mode.FLEE, v, 14);
        }
    }

    /** How far word of it goes at once, in blocks. */
    private static final double SHOUT = 45;

    /** Sends for the guards, the nearest first, as many as it takes for that one. */
    private void call(Visitor v, boolean all) {
        Standing s = standing(v);
        if (s.mood() == Standing.Mood.FINE) {
            return;
        }
        boolean feared = yielding(v);
        double far = s.anger >= Numbers.HUNTED ? 260 : 130;
        int want = feared ? 99 : all ? Math.clamp((int) (1 + s.anger / 28 + v.might() / 16), 1, 12) : 1;
        List<Person> guards = new ArrayList<>();
        for (Person p : people) {
            if (p.guard() < 0 || p.dead() || p.disarmed() || p.lamed() || p.tired(age) || p.off() && p.soul.gave) {
                continue;
            }
            if (p.off() && (p.soul.mode == Mode.FIGHT || p.soul.mode == Mode.CATCH || p.soul.mode == Mode.SEARCH)) {
                want--;
                continue;
            }
            if (!near.contains(p) && !p.off()) {
                place(p);
            }
            // The hall's own don't come out for a stolen loaf.
            if (away(p, v) < far && ashore(p) && (p.guard() < 2 || v.might() > 35 || s.anger > 70)) {
                guards.add(p);
            }
        }
        guards.sort(Comparator.comparingDouble(p -> away(p, v)));
        for (int i = 0; i < Math.min(want, guards.size()); i++) {
            Person p = guards.get(i);
            if (feared) {
                if (away(p, v) < 14) {
                    leave(p, Mode.YIELD, v, 25);
                }
                continue;
            }
            Soul g = leave(p, s.mood() == Standing.Mood.HUNTED ? Mode.FIGHT : Mode.CATCH, v, 90);
            g.weapon = Wits.arms(p);
            g.carried = null;
            // As far as a shout goes they hear it; from there on somebody has to run for them.
            double off = away(p, v);
            g.sets = t + (i == 0 && off < 12 ? 0.3 : 0.8 + Math.min(off, SHOUT) / 25 + Math.max(0, off - SHOUT) / 7);
            g.seen = g.sets;
            if (i == 0) {
                say(p, Words.stop(s.mood(), p.id.hashCode() + ticks));
            }
        }
    }

    /** Looks round for visitors the town has something against: guards who see them come, and others keep out of the way. */
    private void watch() {
        for (Visitor v : visitors) {
            Standing s = standing(v);
            if (s.mood() == Standing.Mood.FINE || v.down()) {
                continue;
            }
            boolean feared = yielding(v);
            boolean seen = false;
            for (Person p : near) {
                double d = away(p, v);
                if (p.off() || p.delver() > 0 || d > (p.guard() >= 0 ? WATCHES : 9) || !sees(p, v)) {
                    continue;
                }
                if (p.guard() >= 0) {
                    seen = true;
                } else if (s.mood() == Standing.Mood.HUNTED && !p.isLeader() && !shady(p) && ashore(p) && p.talk == null) {
                    leave(p, feared && !p.isChild() ? Mode.YIELD : Mode.FLEE, v, 12);
                }
            }
            if (seen) {
                call(v, s.mood() != Standing.Mood.OWES);
            }
        }
    }

    /**
     * Somebody is told to hand over what they have.
     *
     * @return whether they do
     */
    public boolean holdUp(Visitor v, Person p) {
        if (p.dead() || p.isChild()) {
            return p.dead();
        }
        if (p.isLeader()) {
            say(p, "How brave. No.");
            crime(v, Crime.GUARD_BLOW, 0, p.x, p.y, p.z, null);
            return false;
        }
        boolean brave = !yielding(v) && (p.guard() >= 0 || p.delver() * 22 > v.might() || !v.armed() || Words.sturdy(p.role) && v.might() < 12 && (p.id.hashCode() & 3) == 0);
        crime(v, p.guard() >= 0 ? Crime.GUARD_BLOW : Crime.HOLD_UP, 0, p.x, p.y, p.z, p);
        if (p.guard() >= 0 && !yielding(v)) {
            return false;
        }
        if (brave) {
            say(p, "Make me.");
            leave(p, Mode.FIGHT, v, 25).weapon = Words.weapon(p.role, p.delver());
            return false;
        }
        if (!ashore(p)) {
            return false;
        }
        leave(p, Mode.YIELD, v, 40);
        return true;
    }

    /** Somebody won't come along with the guards. */
    public void refused(Visitor v) {
        Standing s = standing(v);
        s.anger = Math.max(s.anger, Numbers.WANTED + 10);
        s.fought = true;
        call(v, true);
    }

    /** It is settled between somebody and the town: the guards go back to their rounds. */
    public void settled(Visitor v) {
        standing(v).settle();
        for (Person p : List.copyOf(off)) {
            if (p.soul.at == v && !p.dead() && p.soul.mode != Mode.WORK) {
                p.soul.go(Mode.BACK, t, 120);
            }
        }
    }

    /** Somebody is dead for good, and who comes in their place is a stranger: nobody has anything against them, or for them. */
    public void forget(Visitor v) {
        settled(v);
        standings.remove(v.id());
        for (Person p : people) {
            if (p.told == v) {
                p.told = null;
                p.anger = 0;
                p.fine = 0;
            }
        }
    }

    /**
     * Nothing has happened: nobody has anything against somebody any more or remembers it, and there is somebody in the place of everyone who died.
     *
     * @return how many of those there were
     */
    public int peace(Visitor v) {
        forget(v);
        int n = 0;
        for (Person p : people) {
            if (p.dead()) {
                newcomer(p);
                n++;
            }
        }
        return n;
    }

    // ------------------------------------------------------------------ blows

    /**
     * Somebody hits somebody. A child can't be hurt: they are gone before it lands.
     *
     * @return whether it hit
     */
    public boolean strike(Visitor v, Person p, float harm, double dx, double dz) {
        if (p.dead()) {
            return false;
        }
        if (p.isChild()) {
            crime(v, Crime.BLOW, 0, p.x, p.y, p.z, p);
            return false;
        }
        if (p.isLeader()) {
            say(p, Words.struck(ticks)); // there is far too much of him
            crime(v, Crime.GUARD_BLOW, 0, p.x, p.y, p.z, null);
            return true;
        }
        p.health -= harm;
        boolean gave = p.off() && p.soul.gave;
        if (p.health <= 0) {
            boolean practice = p.off() && p.soul.practice;
            die(p, dx, dz);
            if (p.mind != null) {
                p.mind.struck(v, true);
                return true;
            }
            if (!practice && v != null && crime(v, p.guard() >= 0 ? Crime.GUARD_KILLING : Crime.KILLING, 0, p.x, p.y, p.z, null) && gave) {
                gaveUp(v, p);
            }
            return true;
        }
        if (p.mind != null) {
            p.soul.led = false;
            p.mind.struck(v, false);
        }
        boolean known = v != null && crime(v, p.guard() >= 0 ? Crime.GUARD_BLOW : Crime.BLOW, 0, p.x, p.y, p.z, p);
        if (gave && v != null) {
            if (known) {
                gaveUp(v, p);
            }
            if (!p.soul.practice) {
                say(p, Words.mercy(ticks));
                runs(p, v);
            }
        }
        wits.hurt(p, v);
        if (p.off()) {
            Soul s = p.soul;
            s.reels = 0.35f;
            s.strikes = Math.max(s.strikes, t + 0.4);
            double x = s.x + dx * 0.35;
            double z = s.z + dz * 0.35;
            double y = foot(x, s.y, z);
            if (!Double.isNaN(y) && s.pushX * s.pushX + s.pushZ * s.pushZ < 4) {
                s.pushX = (float) dx * 2.2f; // half a step back
                s.pushZ = (float) dz * 2.2f;
            }
        }
        return true;
    }

    /** Somebody went for one who had given up, and it was seen. That is worse than any fight, and if it killed them nobody gives up to them any more. */
    private void gaveUp(Visitor v, Person p) {
        if (p.told == v && !p.dead()) {
            p.anger += MERCILESS; // only they know
            return;
        }
        Standing s = standing(v);
        s.add(MERCILESS, 0);
        if (p.dead()) {
            s.slain++;
        }
        for (Person q : near) {
            if (q != p && !q.dead() && !q.asleep() && !q.isChild() && !q.isLeader() && sees(q, v)) {
                say(q, Words.shame(p.dead(), ticks));
                return;
            }
        }
    }

    /** How much angrier that makes the town. */
    private static final float MERCILESS = 18;

    /** They have had enough: what they hold falls, and their hands go up. It is up to whoever did it what happens then. */
    void givesUp(Person p, Visitor v) {
        letGo(p);
        say(p, Words.gives(p.guard() >= 0, ticks + p.id.hashCode()));
        Soul s = leave(p, Mode.YIELD, v, p.soul.practice ? 1e7 : 6);
        s.gave = true;
        s.weapon = null;
        s.stance.blow = s.stance.draws = -1;
        if (s.stance.swing != null) {
            s.stance.swing.drop();
        }
        s.landed = true;
        p.rests = age + TIRED;
    }

    /** They have had enough, and run while they can. */
    void runs(Person p, Visitor v) {
        Soul s = p.soul;
        if (p.mind == null) {
            letGo(p);
        } else {
            s.weapon = null; // back on its hook: nobody down there runs without it
        }
        s.stance.draws = -1;
        s.landed = true;
        if (s.stance.swing != null) {
            s.stance.swing.drop();
        }
        p.rests = age + TIRED;
        s.way = null;
        leave(p, Mode.FLEE, v, 20);
    }

    /** Seconds nobody gets somebody to fight again who has had enough. */
    private static final double TIRED = 0.4 * Clock.DAY;

    /** Somebody comes to stand by another who is being beaten. */
    void helps(Person p, Visitor v) {
        if (!ashore(p)) {
            return;
        }
        Soul s = leave(p, Mode.FIGHT, v, 25);
        s.weapon = Words.weapon(p.role, p.delver());
        s.sets = t + 0.4 + away(p, v) / 25;
        s.seen = s.sets;
        say(p, Words.stands(p.id.hashCode() + ticks));
    }

    /** The guards who hear it know now what was done to somebody. */
    void told(Person p, Visitor v) {
        if (p.told != null) {
            standing(p.told).add(p.anger, p.fine);
            p.told = null;
            p.anger = 0;
            p.fine = 0;
        }
        call(v, true);
    }

    /** What a blade does to each part, against the middle of them. */
    private static final float[] MATTERS = {1.5f, 1, 0.4f, 0.4f, 0.45f, 0.45f};
    /** Days until what was cut off somebody has grown again. */
    private static final double GROWS = 2;

    /** Where a head comes off, in the figure's units, and half how thick a neck is. */
    private static final float NECK_UP = 47.4f;
    private static final float NECK_WIDE = 1.9f;

    /** Which part of them a piece of their figure is, and whether it is the lower end of a limb, which a blade goes through. */
    static Injuries.Part part(Touch.Spot s) {
        return switch (s.joint()) {
            case Look.NECK -> Injuries.Part.HEAD;
            case Look.SHOULDER_L, Look.ELBOW_L -> Injuries.Part.LEFT_ARM;
            case Look.SHOULDER_R, Look.ELBOW_R -> Injuries.Part.RIGHT_ARM;
            case Look.HIP_L, Look.KNEE_L, Look.CALF_L, Look.FOOT_L, Look.LAP_L, Look.SHIN_L -> Injuries.Part.LEFT_LEG;
            case Look.HIP_R, Look.KNEE_R, Look.CALF_R, Look.FOOT_R, Look.LAP_R, Look.SHIN_R -> Injuries.Part.RIGHT_LEG;
            // A coat hangs down over the thighs.
            case Look.SKIRT, Look.HIPS, Look.SEAT -> s.y() > 25 ? Injuries.Part.BODY : s.x() > 0 ? Injuries.Part.LEFT_LEG : Injuries.Part.RIGHT_LEG;
            default -> Injuries.Part.BODY;
        };
    }

    private static boolean lower(int joint) {
        return switch (joint) {
            case Look.ELBOW_L, Look.ELBOW_R, Look.KNEE_L, Look.KNEE_R, Look.CALF_L, Look.CALF_R, Look.FOOT_L, Look.FOOT_R, Look.SHIN_L, Look.SHIN_R -> true;
            default -> false;
        };
    }

    /** Where a line from a place in the world meets somebody, as they were last seen to stand. */
    public Touch.Spot touch(Person p, double x, double y, double z, float dx, float dy, float dz, float far) {
        if (p.off() && p.soul.untouchable()) {
            return null; // they are just throwing themselves out of the way
        }
        stood(p);
        if (ticks - p.posedAt > 2) {
            // Nobody sees them just now, so how they were last drawn is a while ago; but they are where they are.
            p.posed(p.posed, p.x, p.y, p.z, p.posedAt);
        }
        return Touch.of(p.figure, p.posed, Look.JOINTS, (float) (x - p.posedX), (float) (y - p.posedY), (float) (z - p.posedZ), dx, dy, dz, far);
    }

    /** How what they are made of lies at a spot on them. */
    private static Affine lies(Person p, Touch.Spot s) {
        return Cloth.near(p.posed[s.joint()], s.x(), s.y(), s.z());
    }

    /** If nobody has drawn them lately they are taken to stand upright. */
    private void stood(Person p) {
        if (p.posed != null && ticks - p.posedAt < 20) {
            return;
        }
        Affine[] at = new Affine[Look.JOINTS];
        for (int j = 0; j < at.length; j++) {
            float[] o = p.figure.pivot(j);
            at[j] = new Affine().stand(0, 0, 0, (float) p.yaw, Look.UNIT * p.look.tall).move(o[0], o[1], o[2]);
        }
        harmed(p.flesh, at);
        p.posed(at, p.x, p.y, p.z, ticks);
    }

    /**
     * A blade meets somebody. It does to them what it would: a cut where it went, a limb that is no use any more, or one that is off.
     *
     * @return whether it hit
     */
    public boolean cut(Visitor v, Person p, Cut c) {
        float[] push = c.push();
        if (p.dead()) {
            hacks(p, c, push);
            return true;
        }
        if (p.isChild() || p.isLeader()) {
            c.stopped = true;
            return strike(v, p, 0, push[0], push[1]);
        }
        Injuries.Part part = part(c.spot);
        int joint = c.spot.joint();
        Hide hide = hide(p, c.spot);
        c.unseen = v != null && !notices(p, v);
        Hide.Answer answer = c.meets(hide);
        boolean pack = hide == Hide.CLOTH;
        float harm = Numbers.harm(c.with) * c.harder() * MATTERS[part.ordinal()] * (c.stab && part == Injuries.Part.BODY ? 1.2f : 1) * answer.felt();
        boolean limb = !part.vital();
        if (limb) {
            harm = Math.min(harm, Math.max(0, p.health - 1)); // nobody falls dead of an arm
        }
        boolean out = c.weapon.spares() && !limb && p.health <= harm;
        if (out) {
            harm = p.health - 1; // a stick and a fist only knock somebody out
        }
        if (p.flesh == null) {
            p.flesh = new Flesh();
        }
        p.cutAt = age;
        int had = p.flesh.level(part.ordinal());
        boolean off = !c.glanced && (hide == Hide.FLESH || c.way.through() && !pack) // what goes through anything takes the plate along
                // A head comes off with the blow that kills.
                && (limb ? c.severs(had, lower(joint), false) : part == Injuries.Part.HEAD && c.heavy && p.health <= harm && c.severs(1, true, false));
        if (off) {
            sever(p, part, c, 1);
        } else {
            if (c.chunk(hide) > 0) {
                p.flesh.bites(c, lies(p, c.spot), c.chunk(hide));
            } else {
                wounds(p, part, c, 1);
            }
            sticks(p, c, hide);
            if (!pack) {
                p.flesh.level(part.ordinal(), limb ? c.worsens(had) : answer.felt() > 0.35f ? 1 : 0);
                if (limb && c.broke) {
                    snaps(p, part);
                }
            }
        }
        if (c.opens()) {
            bleeds(c, 1);
            p.bledAt = age;
        }
        boolean hit = strike(v, p, harm, push[0], push[1]);
        c.killed = p.dead();
        Soul s = p.soul;
        if (s == null) {
            return hit; // aboard something: they stay at what they do
        }
        s.stance.jolted = part;
        s.stance.jolt = 0;
        s.holds = c.flew ? 0 : Swing.HOLDS;
        // Weight is felt through iron, and throws them further than an edge does.
        s.stance.joltBy = (c.heavy ? 1.25f : 0.8f) * (c.way == Cut.Way.WEIGHT ? 1.3f : hide == Hide.PLATE ? 0.7f : 1);
        double cos = Math.cos(s.yaw);
        double sin = Math.sin(s.yaw);
        s.stance.joltAhead = (float) (push[0] * cos + push[1] * sin);
        s.stance.joltLeft = (float) (push[0] * sin - push[1] * cos);
        if (p.dead()) {
            return hit;
        }
        if (s.mode == Mode.OUT) {
            s.until = Math.max(s.until, t + 12);
            return hit;
        }
        if (out) {
            falls(s, push);
            letGo(p);
            s.go(Mode.OUT, t, 35);
            s.falls = t;
            s.stance.limp = true;
            s.floored = 0;
            return hit;
        }
        maimed(p, v == null ? s.at : v);
        if (part == Injuries.Part.HEAD && c.heavy && c.way.breaks() && answer.felt() > 0.3f) {
            s.reels = 1.6f; // they see stars
        }
        if (s.floored <= 0 && !p.lamed() && (c.fells(part.leg(), iron(p) ? 1.15f : 1) || part.leg() && c.broke)) {
            c.felled = true;
            floors(s, push);
        }
        return hit;
    }

    /** Whether somebody has noticed a visitor who is about to hit them: who hasn't, gets far more of it. */
    private boolean notices(Person p, Visitor v) {
        if (p.asleep() || p.out()) {
            return false;
        }
        Soul s = p.soul;
        return p.talk == v || p.off() && s.at == v && s.mode != Mode.WORK && s.mode != Mode.BACK && s.mode != Mode.SEARCH || !v.quiet() && away(p, v) < v.steps() * 0.6 || sees(p, v);
    }

    /** Thrown off their feet, the way they were pushed. */
    private void floors(Soul s, float[] push) {
        falls(s, push);
        s.floored = Soul.FLOORED;
        s.stance.limp = false;
        s.landed = true;
        if (s.stance.swing != null) {
            s.stance.swing.drop();
        }
    }

    private static void falls(Soul s, float[] push) {
        double ahead = push[0] * Math.cos(s.yaw) + push[1] * Math.sin(s.yaw);
        double left = push[0] * Math.sin(s.yaw) - push[1] * Math.cos(s.yaw);
        s.stance.over = (float) Math.atan2(-left, -ahead);
        s.stance.blow = -1;
        s.stance.draws = -1;
    }

    /** What they are made of where a blow meets them. */
    static Hide hide(Person p, Touch.Spot s) {
        Hide on = s.joint() == Look.PACK ? Hide.CLOTH : plated(p, s) ? Hide.PLATE : worn(p, s) != null ? worn(p, s).of : Hide.FLESH;
        return (on == Hide.PLATE || on == Hide.BOILED) && p.flesh != null && p.flesh.open(s) ? Hide.FLESH : on;
    }

    /** A limb breaks: its lower end hangs the wrong way. */
    private static void snaps(Person p, Injuries.Part part) {
        switch (part) {
            case LEFT_ARM -> p.flesh.breaks(Look.ELBOW_L, -0.6f);
            case RIGHT_ARM -> p.flesh.breaks(Look.ELBOW_R, 0.6f);
            case LEFT_LEG -> p.flesh.breaks(Look.KNEE_L, 0.3f);
            case RIGHT_LEG -> p.flesh.breaks(Look.KNEE_R, -0.3f);
            default -> {
            }
        }
    }

    /** What goes along with the lower end of a limb. */
    static int[] along(int joint) {
        return joint == Look.KNEE_L ? new int[]{joint, Look.CALF_L, Look.FOOT_L} : joint == Look.KNEE_R ? new int[]{joint, Look.CALF_R, Look.FOOT_R} : new int[]{joint};
    }

    /** What was done to somebody, on their figure as it was just posed. */
    static void harmed(Flesh f, Affine[] at) {
        if (f != null) {
            f.bends(at, Folk::along);
            f.hide(at);
        }
    }

    /** The armor a blade meets on a delver who wears some, or null: over the body and the upper arms. */
    private static Armor worn(Person p, Touch.Spot s) {
        Armor a = p.look.outfit == null ? null : Armor.of(p.look.outfit.body);
        return a != null && switch (s.joint()) {
            case Look.WAIST -> s.y() < 45.5f;
            case Look.SHOULDER_L, Look.SHOULDER_R -> s.y() > 35;
            case Look.SKIRT, Look.HIPS -> s.y() > Clothes.low(a.kind);
            default -> false;
        } ? a : null;
    }

    /** Whether they stand heavier for the iron on them. */
    private static boolean iron(Person p) {
        return p.look.plate >= 0 || p.look.outfit != null && p.look.outfit.body == Kind.PLATES;
    }

    /** Whether there is iron where a blade meets them: a breastplate, what covers the shoulders and forearms, or a helmet. */
    private static boolean plated(Person p, Touch.Spot s) {
        boolean plate = p.look.plate >= 0;
        return switch (s.joint()) {
            case Look.NECK -> "iron".equals(p.look.hat) ? s.y() > 53 || s.y() > 49 && s.z() < 0.4f : p.look.outfit != null && s.y() > 51;
            case Look.WAIST -> plate && s.y() > 31.4f && s.y() < 44;
            case Look.SHOULDER_L, Look.SHOULDER_R -> plate && s.y() > 40.6f;
            case Look.ELBOW_L, Look.ELBOW_R -> plate && s.y() > 27.4f && s.y() < 32;
            default -> false;
        };
    }

    private static void wounds(Person p, Injuries.Part part, Cut c, float fresh) {
        int joint = c.spot.joint();
        if (c.answer.trace() == Hide.Trace.BRUISE && joint != Look.NECK && joint != Look.ELBOW_L && joint != Look.ELBOW_R) {
            return; // it is there, under their clothes
        }
        p.flesh.mark(c, lies(p, c.spot), fresh, c.spot.colour() < 0 ? 0x808080 : p.colours[c.spot.colour()], null);
    }

    private static void bleeds(Cut c, float fresh) {
        int many = c.opens() ? Math.round((c.heavy ? 12 : 6) * (c.stab ? 0.6f : 1) * fresh) : 0;
        c.strewn.drips(c.x, c.y, c.z, c.stab ? -c.lx : c.mx * 0.8f - c.lx * 0.4f, c.stab ? 0.2f : c.my * 0.8f + 0.1f, c.stab ? -c.lz : c.mz * 0.8f - c.lz * 0.4f, many, 2.6f);
    }

    /** How much somebody or something still bleeds that died so many seconds ago: as the living at first, and after a few minutes not at all. */
    public static float fresh(double since) {
        return (float) Math.clamp(1 - (since - 15) / 165, 0, 1);
    }

    /** Something hangs on to them with its teeth and shakes them, to the left or, below 0, to the right. */
    public void worried(Person p, float left) {
        if (p.soul != null) {
            p.soul.stance.jolted = Injuries.Part.BODY;
            p.soul.stance.jolt = 0;
            p.soul.stance.joltBy = p.dead() ? 0.6f : 0.95f;
            p.soul.stance.joltLeft = left;
            p.soul.stance.joltAhead = -0.25f;
        }
    }

    /** How many times something was bitten out of somebody. */
    public int bitten(Person p) {
        return p.flesh == null ? 0 : p.flesh.bitten();
    }

    /** A blow at somebody who is dead already. They feel nothing, and come apart where they are hacked at. */
    private void hacks(Person p, Cut c, float[] push) {
        Injuries.Part part = part(c.spot);
        int joint = c.spot.joint();
        Hide hide = hide(p, c.spot);
        Hide.Answer answer = c.meets(hide);
        if (p.flesh == null) {
            p.flesh = new Flesh();
        }
        float fresh = fresh(age - p.died);
        int had = p.flesh.level(part.ordinal());
        if (part != Injuries.Part.BODY && !c.glanced && (hide == Hide.FLESH || c.way.through()) && c.severs(had, lower(joint), true)) {
            sever(p, part, c, fresh);
        } else {
            if (c.chunk(hide) > 0) {
                p.flesh.bites(c, lies(p, c.spot), c.chunk(hide));
            } else {
                wounds(p, part, c, fresh);
            }
            sticks(p, c, hide);
            if (answer.felt() > 0.35f && hide != Hide.CLOTH) {
                p.flesh.level(part.ordinal(), c.worsens(had));
                if (c.broke) {
                    snaps(p, part);
                }
            }
        }
        if (c.opens()) {
            bleeds(c, fresh);
        }
        if (p.soul != null) {
            // What lies there gives a little.
            p.soul.stance.jolted = part;
            p.soul.stance.jolt = 0;
            p.soul.stance.joltBy = 0.35f;
            p.soul.stance.joltAhead = (float) (push[0] * Math.cos(p.soul.yaw) + push[1] * Math.sin(p.soul.yaw));
            p.soul.stance.joltLeft = (float) (push[0] * Math.sin(p.soul.yaw) - push[1] * Math.cos(p.soul.yaw));
        }
    }

    /** Takes off what is beyond where the blade went: from the elbow or the knee on, or all of an arm or a leg, or the head. */
    private void sever(Person p, Injuries.Part part, Cut c, float fresh) {
        if (part == Injuries.Part.HEAD) {
            if (!p.flesh.gone(Look.NECK)) {
                Affine a = p.posed[Look.NECK];
                float n = Math.max(1e-6f, (float) Math.sqrt(a.bx * a.bx + a.by * a.by + a.bz * a.bz));
                float up = NECK_UP - p.figure.pivot(Look.NECK)[1];
                if (c.weapon.swallows()) {
                    c.bitten = true;
                    c.chunk = 0.15f;
                } else {
                    c.strewn.falls(p.figure, p.colours, p.posed, new int[]{Look.NECK}, p.posedX, p.posedY, p.posedZ, new float[]{a.x + a.bx * up, a.y + a.by * up, a.z + a.bz * up},
                            new float[]{a.bx / n, a.by / n, a.bz / n}, NECK_WIDE, fresh, c.mx * 2.2f + c.lx * 0.7f, 1.8f, c.mz * 2.2f + c.lz * 0.7f);
                }
                p.flesh.sever(new int[]{Look.NECK}, Look.WAIST, new float[]{0, NECK_UP, 0.6f}, NECK_WIDE, new float[]{0, 1, 0}, false, fresh);
                p.flesh.level(part.ordinal(), 3);
                c.severed = true;
            }
            return;
        }
        boolean left = part == Injuries.Part.LEFT_ARM || part == Injuries.Part.LEFT_LEG;
        int s = left ? 1 : -1;
        int[] whole = part.arm() ? left ? new int[]{Look.SHOULDER_L, Look.ELBOW_L} : new int[]{Look.SHOULDER_R, Look.ELBOW_R}
                : left ? new int[]{Look.HIP_L, Look.LAP_L, Look.KNEE_L, Look.FOOT_L, Look.CALF_L, Look.SHIN_L}
                : new int[]{Look.HIP_R, Look.LAP_R, Look.KNEE_R, Look.FOOT_R, Look.CALF_R, Look.SHIN_R};
        boolean all = !lower(c.spot.joint());
        int[] pieces = all ? whole : java.util.Arrays.copyOfRange(whole, part.arm() ? 1 : 2, whole.length);
        if (p.flesh.gone(pieces[0])) {
            return;
        }
        Affine end = p.posed[pieces[0]];
        float[] out = {-end.bx, -end.by, -end.bz};
        float n = Math.max(1e-6f, (float) Math.sqrt(out[0] * out[0] + out[1] * out[1] + out[2] * out[2]));
        for (int k = 0; k < 3; k++) {
            out[k] /= n;
        }
        float wide = Touch.stump(p.figure, pieces[0], !all && part.arm());
        if (c.weapon.swallows()) {
            c.bitten = true;
            c.chunk = part.arm() ? 0.12f : 0.17f;
        } else {
            c.strewn.falls(p.figure, p.colours, p.posed, pieces, p.posedX, p.posedY, p.posedZ, new float[]{end.x, end.y, end.z}, out, wide, fresh,
                    c.mx * 2.4f + c.lx * 0.9f, 2.1f + Math.max(0, c.my) * 1.6f, c.mz * 2.4f + c.lz * 0.9f);
        }
        float[] at = p.figure.pivot(pieces[0]);
        int on = all ? part.arm() ? Look.WAIST : Look.HIPS : part.arm() ? left ? Look.SHOULDER_L : Look.SHOULDER_R : left ? Look.HIP_L : Look.HIP_R;
        p.flesh.sever(pieces, on, new float[]{at[0], at[1], at[2]}, wide,
                all && part.arm() ? new float[]{s * 0.92f, -0.39f, 0} : part.arm() ? new float[]{s * 0.07f, -0.99f, 0.12f} : new float[]{0, -1, 0}, part.leg(), fresh);
        p.flesh.level(part.ordinal(), 3);
        c.severed = true;
    }

    /** Whoever has lost the use of something does without it: what it held falls, and nobody goes on fighting with it. */
    private void maimed(Person p, Visitor v) {
        Soul s = p.soul;
        if (p.disarmed() || p.lamed()) {
            letGo(p);
            s.stance.blow = -1;
            if (s.stance.swing != null) {
                s.stance.swing.drop();
            }
        }
        boolean fights = s.mode == Mode.FIGHT || s.mode == Mode.CATCH || s.mode == Mode.SEARCH;
        if (fights && v != null && (p.disarmed() || p.lamed())) {
            wits.hurt(p, v);
        }
    }

    /** What they have in their hand falls beside them. */
    private void letGo(Person p) {
        Soul s = p.soul;
        Item held = s.weapon != null ? p.mind != null ? unhooks(p, s.weapon) : new Item(s.weapon, 1, p.guard() >= 0 ? "guard" : p.role) : s.carried != null && !s.carried.shown() ? new Item(Things.kind(s.carried), 1, p.role) : null;
        if (held != null && (s.mode == Mode.FIGHT || s.mode == Mode.CATCH || s.mode == Mode.SEARCH || s.mode == Mode.SPAR || s.weapon == null)) {
            litter.drop(held, s.x + Math.sin(s.yaw) * -0.35, s.y + 0.9, s.z + Math.cos(s.yaw) * 0.35);
        }
        s.weapon = null;
        s.carried = null;
        s.stance.draws = -1;
    }

    /** Whether they needn't hold their hands up any more: whoever it is for has gone, or has put away what they had in theirs. */
    private boolean ends(Person p, Soul s, double d) {
        if (s.gave && d < 7 && (s.at.armed() || d < 2.5) && !s.at.down()) {
            s.until = Math.max(s.until, t + 4);
        }
        return !s.practice && (s.until < t || d > (s.gave ? 9 : 16));
    }

    /** Down on the ground without a leg: away from whoever did it, a hand's breadth at a time. */
    private void crawls(Person p, Soul s, float dt) {
        s.stance.down = Math.min(1, s.stance.down + dt * 2.8f);
        s.way = null;
        Visitor v = s.at;
        double d = v == null ? 99 : away(p, v);
        s.stance.pace = 0;
        if (s.mode == Mode.YIELD) {
            face(s, v, dt * 0.3f);
            s.stance.way = Stance.Way.YIELD;
            if (ends(p, s, d)) {
                s.go(Mode.BACK, t, 120);
            }
            return; // they lie still
        }
        if (d > 7 || s.stance.down < 1) {
            return;
        }
        face(s, v, dt * 0.3f);
        double n = Math.max(0.1, Math.hypot(s.x - v.x(), s.z - v.z()));
        float pushes = Math.max(0, (float) Math.sin(s.stance.step));
        double x = s.x + (s.x - v.x()) / n * dt * 0.75 * pushes;
        double z = s.z + (s.z - v.z()) / n * dt * 0.75 * pushes;
        double y = foot(x, s.y, z);
        if (!Double.isNaN(y) && Math.abs(y - s.y) < 0.3) {
            s.x = x;
            s.y = y;
            s.z = z;
        }
        s.stance.pace = 0.4f;
        s.stance.step += dt * 5.5f;
    }

    /** What flew into somebody stays in them. */
    private void sticks(Person p, Cut c, Hide hide) {
        if (c.stays(hide)) {
            p.flesh.sticks(c.thrown, c.spot, lies(p, c.spot), c.lx, c.ly, c.lz);
            c.stuck = true;
        }
    }

    /** Lets fall what was in somebody. */
    private void sheds(Person p, List<Item> what) {
        for (Item i : what) {
            litter.drop(i, p.x(), p.y() + (p.dead() ? 0.4 : 0.9), p.z());
        }
    }

    /** What was cut heals, and what is gone grows again, given time. What they wear stays dented. */
    private void heals(Person p) {
        if (p.flesh != null) {
            sheds(p, p.flesh.sheds(Folk.TICK, !p.dead()));
        }
        if (p.flesh != null && age - p.cutAt > GROWS * Clock.DAY && !p.flesh.mends()) {
            p.flesh = null;
        }
    }

    /**
     * Somebody comes and stands up to a visitor, for practice: nobody minds what happens to them, they least of all.
     *
     * @param fights whether they hit back
     * @param plated whether it is to be a guard in plates
     * @param able   whether it is to be a delver who has been down a few times
     * @param joins  whether they come besides whoever is there already
     * @param with   what they have in their hand, or null for their fists
     * @return who it is, or null if there is nobody
     */
    public Person spar(Visitor v, double x, double y, double z, boolean fights, boolean plated, boolean able, boolean joins, Kind with) {
        Person p = joins ? null : sparring();
        if (!joins && (p != null && (p.look.plate >= 0 != plated || p.delver() >= 2 != able) || off.stream().filter(q -> q.soul.practice).count() > 1)) {
            rests();
            p = null;
        }
        if (p == null) {
            p = people.stream().filter(q -> !q.isChild() && !q.isLeader() && (plated ? q.look.plate >= 0 : q.guard() < 0 && q.look.plate < 0) && (able ? q.delver() >= 2 : q.delver() < 0) && !q.off() && !q.dead() && q.look.tall > 0.95f && !shady(q))
                    .peek(q -> { if (!near.contains(q)) { place(q); } }).filter(q -> plated || ashore(q) || !known(q)).min(Comparator.comparingDouble(q -> away(q, v))).orElse(null);
        }
        if (p == null) {
            return null;
        }
        if (p.flesh != null) {
            sheds(p, p.flesh.pulls());
        }
        if (p.dead()) {
            newcomer(p);
        }
        p.flesh = null;
        p.health = p.tough();
        if (p.soul != null && p.soul.mode != Mode.PLAN) {
            p.soul.go(Mode.SPAR, t, 1);
        }
        Soul s = leave(p, fights ? Mode.FIGHT : Mode.SPAR, v, 1e7);
        s.practice = true;
        s.gave = false;
        s.roll = -1;
        s.shoves = s.rolls = s.round = s.rounds = s.kept = 0;
        p.rests = -1;
        s.fresh = false;
        s.weapon = with;
        s.floored = 0;
        s.carried = null;
        s.sets = t + 1.2;
        s.stance.motion.forget();
        s.stance.down = s.stance.clutch = 0;
        s.stance.fallen = 0;
        s.stance.limp = false;
        s.reels = 0;
        s.put(x, y, z, Math.atan2(v.z() - z, v.x() - x));
        p.x = x;
        p.y = y;
        p.z = z;
        p.yaw = s.yaw;
        if (!near.contains(p)) {
            near.add(p);
        }
        return p;
    }

    /** Whoever stands up to a visitor for practice, or null. */
    public Person sparring() {
        return off.stream().filter(q -> q.soul.practice).findFirst().orElse(null);
    }

    /** Practice is over: whoever it was goes back to their day, whole. */
    public void rests() {
        for (Person p = sparring(); p != null; p = sparring()) {
            if (p.flesh != null) {
                sheds(p, p.flesh.pulls());
            }
            if (p.dead()) {
                newcomer(p);
                continue;
            }
            p.flesh = null;
            p.health = p.tough();
            p.soul.practice = false;
            p.soul.go(Mode.BACK, t, 200);
        }
    }

    private void die(Person p, double dx, double dz) {
        Soul s = leave(p, Mode.DEAD, null, LIES);
        s.stance.blow = -1;
        s.falls = t;
        // The way the blow went, whichever way they stood.
        double ahead = dx * Math.cos(s.yaw) + dz * Math.sin(s.yaw);
        double left = dx * Math.sin(s.yaw) - dz * Math.cos(s.yaw);
        s.stance.over = (float) Math.atan2(-left, -ahead);
        s.stance.limp = true;
        if (s.stance.swing != null) {
            s.stance.swing.drop();
        }
        p.died = age;
        goods(p);
        s.floored = 0;
        s.stance.draws = -1;
        if (s.weapon != null && (p.guard() <= 0 || s.practice)) {
            Item its = unhooks(p, s.weapon);
            if (its != null || p.mind == null) { // else it is on its way somewhere, and comes down there
                litter.drop(its != null ? its : new Item(s.weapon, 1, p.guard() == 0 ? "guard" : p.role), s.x, s.y + 0.8, s.z); // the others' are on them
            }
        }
    }

    /** What a stranger had in their hand came off one of their hooks, and hangs there no more: all of it, if there were more of them. Null if it isn't there. */
    private static Item unhooks(Person p, Kind k) {
        for (int i = 0; p.mind != null && i < p.hooks.size(); i++) {
            if (p.hooks.get(i).kind() == k) {
                return p.hooks.remove(i);
            }
        }
        return null;
    }

    /** A blast goes off somewhere: whoever is near is hurt by it, and it is no secret. */
    public void blast(Visitor v, double x, double y, double z, double radius) {
        doors.blast(x, y, z, radius);
        for (Person p : List.copyOf(near)) {
            double d = Math.sqrt((p.x - x) * (p.x - x) + (p.y + 0.9 - y) * (p.y + 0.9 - y) + (p.z - z) * (p.z - z));
            if (d < radius * 1.6) {
                double n = Math.max(0.1, Math.hypot(p.x - x, p.z - z));
                strike(v, p, (float) (130 * (1 - d / (radius * 1.6))), (p.x - x) / n, (p.z - z) / n);
            } else if (d < 40 && !p.off() && p.guard() < 0 && p.delver() < 1 && ashore(p)) {
                leave(p, Mode.FLEE, v, 10);
            }
        }
    }

    // ------------------------------------------------------------------ step by step

    private void step(Person p, float dt) {
        Soul s = p.soul;
        s.keep();
        if (s.holds > 0) {
            s.holds--; // what hit them is still on them
            return;
        }
        s.stance.t = (float) (t % 1000 + p.id.hashCode() % 7);
        s.stance.way = Stance.Way.FOOT;
        s.stance.doing = null;
        s.stance.head = 0;
        s.stance.nod = 0;
        s.stance.bent = 0;
        s.stance.reach = 0;
        s.stance.rolled = -1;
        aches(p, s, dt);
        if (s.stance.blow >= 0) {
            s.stance.blow += dt / 0.55f;
            if (s.stance.blow > 1) {
                s.stance.blow = -1;
            }
        }
        boolean far = true;
        for (Visitor v : visitors) {
            far &= away(p, v) > GONE;
        }
        if (p.mind != null && (s.mode == Mode.BACK || s.mode == Mode.SEARCH && far)) {
            free(p); // they have no day to go back to
        }
        if (far && p.mind == null && s.mode != Mode.DEAD && s.mode != Mode.WORK) {
            rejoin(p);
            return;
        }
        if (s.flung) {
            flies(p, s, dt);
            p.x = s.x;
            p.y = s.y;
            p.z = s.z;
            return;
        }
        if (s.leaps && s.mode == Mode.FIGHT && s.floored <= 0 && s.reels <= 0) {
            s.stance.pace = 0;
            p.x = s.x;
            p.y = s.y;
            p.z = s.z;
            p.yaw = s.yaw;
            return;
        }
        if (!s.led) {
            slides(p, s, dt);
        }
        if ((s.mode == Mode.DEAD || s.mode == Mode.OUT) && s.floored > 0) {
            s.floored = 0; // they don't get up from there
        }
        if (s.floored > 0) {
            s.floored -= dt;
            float k = 1 - s.floored / Soul.FLOORED;
            s.stance.fallen = s.floored <= 0 ? 0 : k < 0.2f ? Math.max(s.stance.fallen, (float) Math.pow(k / 0.2f, 1.7)) : k < 0.55f ? 1 : 1 - Pose.ease((k - 0.55f) / 0.45f);
            s.stance.pace = 0;
            drop(s, dt);
            p.x = s.x;
            p.y = s.y;
            p.z = s.z;
            return;
        }
        if (s.roll >= 0) {
            if (s.mode != Mode.DEAD && tumbles(p, s, dt)) {
                return;
            }
            s.roll = -1;
        }
        if (s.reels > 0) {
            s.reels -= dt;
            s.stance.pace = 0;
            if (s.stance.jolted == null) {
                s.stance.nod = 0.5f;
                s.stance.bent = 1;
            }
            p.x = s.x;
            p.y = s.y;
            p.z = s.z;
            return;
        }
        double dx = s.x;
        double dz = s.z;
        if (p.lamed() && s.mode != Mode.DEAD) {
            crawls(p, s, dt);
            if (s.mode != Mode.YIELD) {
                tell(p);
            }
            p.x = s.x;
            p.y = s.y;
            p.z = s.z;
            p.yaw = s.yaw;
            return;
        }
        switch (s.mode) {
            case SPAR -> {
                face(s, s.at, dt);
                s.stance.bent = 0.25f;
            }
            case TALK -> {
                face(s, s.at, dt);
                s.stance.doing = p.speaks > age ? Doing.TALK : Doing.LISTEN;
                if (s.until < t) {
                    hush(p);
                }
            }
            case BACK -> back(p, s, dt);
            case FLEE -> flee(p, s, dt);
            case HIDE -> {
                s.stance.way = Stance.Way.COWER;
                tell(p);
                if (s.at != null && away(p, s.at) < 6 && standing(s.at).mood().ordinal() > 1) {
                    s.go(Mode.FLEE, t, 14);
                } else if (s.until < t) {
                    s.go(Mode.BACK, t, 120);
                }
            }
            case YIELD -> {
                face(s, s.at, dt);
                s.stance.way = Stance.Way.YIELD;
                if (ends(p, s, away(p, s.at))) {
                    s.go(Mode.BACK, t, 120);
                }
            }
            case FIGHT, CATCH -> chase(p, s, dt);
            case SEARCH -> search(p, s, dt);
            case WORK -> {
                if (p.mind != null) {
                    p.mind.goes(dt); // also while they talk
                } else if (p.talk != null) {
                    face(s, p.talk, dt);
                    s.stance.doing = p.speaks > age ? Doing.TALK : Doing.LISTEN;
                } else if (s.errand == null || !s.errand.go(p, s, dt, t)) {
                    s.errand = null;
                    s.go(Mode.BACK, t, 200);
                }
            }
            case DEAD -> {
                // Slowly at first, and then all at once.
                s.stance.fallen = Math.max(s.stance.fallen, (float) Math.min(1, Math.pow((t - s.falls) / 0.58, 1.7)));
                s.stance.down = Math.max(0, s.stance.down - dt * 4);
                boolean falls = s.y > -90000 && Double.isNaN(foot(s.x, s.y, s.z)) && !drop(s, dt);
                if (falls && Double.isNaN(s.high)) {
                    plunges(s);
                    break;
                }
                if (p.mind != null) {
                    break; // they lie there for whoever comes by
                }
                if (s.y > -90000 && (age - p.died > LIES || falls)) {
                    s.y = -99999; // carried off
                    s.keep();
                }
                if (age - p.died > NEWCOMER) {
                    newcomer(p);
                    return;
                }
            }
            case OUT -> {
                double left = s.until - t;
                s.stance.fallen = (float) Math.min(Math.min(1, Math.pow((t - s.falls) / 0.58, 1.7)), Math.max(0, left / 1.6));
                if (!drop(s, dt)) {
                    plunges(s);
                }
                if (left <= 0) {
                    s.stance.fallen = 0;
                    s.stance.limp = false;
                    p.health = Math.max(p.health, p.tough() * 0.3f);
                    if (s.practice) {
                        s.go(Mode.SPAR, t, 1e7);
                    } else {
                        s.go(p.guard() < 0 && s.at != null && sees(p, s.at) ? Mode.FLEE : Mode.BACK, t, p.guard() < 0 ? 14 : 120);
                    }
                }
            }
            case PLAN -> {
            }
        }
        if (s.mode != Mode.DEAD && s.mode != Mode.OUT && s.mode != Mode.PLAN) {
            double moved = Math.hypot(s.x - dx, s.z - dz);
            float pace = (float) Math.min(1.25, moved / dt / 1.9);
            s.stance.pace += (pace - s.stance.pace) * Math.min(1, dt * 9);
            s.stance.cycle = (float) Timeline.stride(s.stance.pace * 1.9, p.look.tall, p.style);
            s.stance.step += (float) (moved / s.stance.cycle * 2 * Math.PI);
            if (!s.led && Double.isNaN(foot(s.x, s.y, s.z)) && !drop(s, dt)) {
                plunges(s); // over the edge
            }
        }
        p.x = s.x;
        p.y = s.y;
        p.z = s.z;
        p.yaw = s.yaw;
    }

    /** Goes on with a roll. False once it is over. */
    private boolean tumbles(Person p, Soul s, float dt) {
        float slow = iron(p) ? 0.8f : 1;
        s.roll += dt / ROLLS * slow;
        if (s.roll >= 1) {
            return false;
        }
        double speed = 6.6 * slow * (1 - 0.6 * Math.clamp(s.roll * 2 - 1, 0, 1)) * dt;
        double y = foot(s.x + s.rollX * speed, s.y, s.z + s.rollZ * speed);
        if (!Double.isNaN(y)) {
            s.x += s.rollX * speed;
            s.z += s.rollZ * speed;
            s.y += Math.clamp(y - s.y, -dt * 9, dt * 7);
        }
        s.turn(Math.atan2(s.rollZ, s.rollX), dt * 22);
        s.stance.way = Stance.Way.ROLL;
        s.stance.rolled = s.roll;
        s.stance.pace = 0;
        p.x = s.x;
        p.y = s.y;
        p.z = s.z;
        p.yaw = s.yaw;
        return true;
    }

    /** Seconds a roll takes. */
    private static final float ROLLS = 0.62f;

    /** Pushed, they go back a few steps, and over whatever is there; from a height they come down hard. */
    private void slides(Person p, Soul s, float dt) {
        if (s.pushX != 0 || s.pushZ != 0) {
            double x = s.x + s.pushX * dt;
            double z = s.z + s.pushZ * dt;
            int qy = (int) Math.floor(s.y * 4 + 0.5);
            int qx = (int) Math.floor((x + Math.signum(s.pushX) * 0.25) * 4);
            int qz = (int) Math.floor((z + Math.signum(s.pushZ) * 0.25) * 4);
            if (solid(qx, qy + 5, qz) || solid(qx, qy + 3, qz)) {
                s.pushX = s.pushZ = 0;
            } else {
                double y = foot(x, s.y, z);
                s.x = x;
                s.z = z;
                s.y = Double.isNaN(y) ? s.y : y;
                float k = (float) Math.exp(-5.5 * dt);
                s.pushX *= k;
                s.pushZ *= k;
                if (Math.abs(s.pushX) + Math.abs(s.pushZ) < 0.3) {
                    s.pushX = s.pushZ = 0;
                }
            }
        }
        if (s.mode == Mode.DEAD || s.mode == Mode.PLAN) {
            return;
        }
        if (Double.isNaN(foot(s.x, s.y, s.z))) {
            s.high = Double.isNaN(s.high) ? s.y : s.high;
        } else if (!Double.isNaN(s.high)) {
            double fell = s.high - s.y;
            s.high = Double.NaN;
            if (fell > 14) {
                strike(s.at, p, 1e4f, 0, 0);
            } else if (fell > 4.5) {
                if (p.flesh == null) {
                    p.flesh = new Flesh();
                }
                p.cutAt = age;
                Injuries.Part leg = (ticks & 1) == 0 ? Injuries.Part.LEFT_LEG : Injuries.Part.RIGHT_LEG;
                p.flesh.level(leg.ordinal(), fell > 7 ? 2 : 1);
                if (fell > 7) {
                    snaps(p, leg);
                }
                strike(s.at, p, (float) Math.min(p.health - 1, fell * 4), 0, 0);
                floors(s, new float[]{0.7f, 0.7f});
            }
        }
    }

    /** How what was done to them shows as they go on. */
    private void aches(Person p, Soul s, float dt) {
        heals(p);
        s.stance.jolt += dt;
        if (s.stance.jolt > 1.2f) {
            s.stance.jolted = null;
        }
        if (s.stance.swing != null) {
            s.stance.swing.tick(dt);
        }
        s.stance.limpLeft = p.wound(Injuries.Part.LEFT_LEG) * 0.5f;
        s.stance.limpRight = p.wound(Injuries.Part.RIGHT_LEG) * 0.5f;
        Injuries.Part holds = p.wound(Injuries.Part.LEFT_LEG) > 2 ? Injuries.Part.LEFT_LEG : p.wound(Injuries.Part.RIGHT_LEG) > 2 ? Injuries.Part.RIGHT_LEG
                : p.wound(Injuries.Part.RIGHT_ARM) > 1 ? Injuries.Part.RIGHT_ARM : p.wound(Injuries.Part.LEFT_ARM) > 1 ? Injuries.Part.LEFT_ARM
                : p.flesh != null && age - p.cutAt < 5 && p.wound(Injuries.Part.BODY) > 0 && s.mode != Mode.FIGHT && s.mode != Mode.SPAR ? Injuries.Part.BODY : null;
        if (holds != null && s.stance.clutches != holds && s.stance.clutch <= 0) {
            s.stance.clutches = holds;
        }
        s.stance.clutch = Math.clamp(s.stance.clutch + (holds != null && holds == s.stance.clutches && s.stance.jolt > 0.2f ? dt * 4 : -dt * 4), 0, 1);
        if (holds != null && holds.leg()) {
            s.stance.clutches = holds;
        }
        if (p.flesh != null && age - p.bledAt < 60 && s.mode != Mode.DEAD && worst(p) > 1 && ticks % 40 == p.id.hashCode() % 40) {
            strewn.drips(s.x, s.y + (s.stance.down > 0.5f ? 0.3 : 0.8), s.z, 0, 0, 0, 1, 0.6f);
        }
    }

    private static int worst(Person p) {
        int most = 0;
        for (Injuries.Part q : Injuries.Part.values()) {
            most = Math.max(most, p.wound(q));
        }
        return most;
    }

    /** What drips from them, and lies about. */
    private Strewn strewn = new Strewn();

    public void strews(Strewn on) {
        strewn = on;
    }

    int ticks() {
        return ticks;
    }

    void faces(Soul s, Visitor v, float dt) {
        face(s, v, dt);
    }

    private static void face(Soul s, Visitor v, float dt) {
        if (v != null) {
            s.turn(Math.atan2(v.z() - s.z, v.x() - s.x), dt * 7);
        }
    }

    /** What one stands on at a place, coming from about that height, in blocks; NaN if there is no room or no floor. */
    double foot(double x, double y, double z) {
        int qx = (int) Math.floor(x * 4);
        int qz = (int) Math.floor(z * 4);
        int h = (int) Math.round(y * 4);
        for (int f = h + 4; f >= h - 5; f--) {
            if (solid(qx, f - 1, qz) && !solid(qx, f, qz)) {
                boolean room = true;
                for (int k = 1; k < 7 && room; k++) {
                    room = !solid(qx, f + k, qz);
                }
                if (room) {
                    return f / 4.0;
                }
            }
        }
        return Double.NaN;
    }

    private boolean solid(int qx, int qy, int qz) {
        int id = world.getCube(qx >> 2, qy >> 2, qz >> 2, FineBlocks.sub(qx & 3, qy & 3, qz & 3));
        return id == World.UNLOADED || doors.bars(qx, qy, qz) || VoxelType.isSolid(id) && (gates == null || !gates.gives(qx, qy, qz, false));
    }

    /** Down a step or two where nothing holds them up. False if it is further than that: it is a fall then. */
    private boolean drop(Soul s, float dt) {
        int qx = (int) Math.floor(s.x * 4);
        int qz = (int) Math.floor(s.z * 4);
        int h = (int) Math.floor(s.y * 4 + 0.01);
        if (solid(qx, h, qz)) {
            // In something that was put there: out on top of it.
            for (int up = 1; up < 12; up++) {
                if (!solid(qx, h + up, qz)) {
                    s.y = (h + up) / 4.0;
                    return true;
                }
            }
            return true;
        }
        for (int d = 1; d < 14; d++) {
            if (solid(qx, h - d, qz)) {
                s.y = Math.max((h - d + 1) / 4.0, s.y - dt * 14);
                return true;
            }
        }
        return false;
    }

    /** Goes straight on if there is nothing in the way. False if there is. */
    private boolean straight(Soul s, double toX, double toZ, double speed, float dt) {
        double dx = toX - s.x;
        double dz = toZ - s.z;
        double d = Math.hypot(dx, dz);
        if (d < 0.05) {
            return true;
        }
        for (double on = 0.1; on < Math.min(d, Gates.REACH) && gates != null && gates.near(s.x, s.z); on += 0.1) {
            if (gates.ahead(s.x, s.y, s.z, s.x + dx / d * on, s.y, s.z + dz / d * on, on)) {
                s.turn(Math.atan2(dz, dx), dt * 10);
                return true; // until it is open
            }
        }
        double go = Math.min(d, speed * dt);
        double ux = dx / d;
        double uz = dz / d;
        double y = foot(s.x + ux * go, s.y, s.z + uz * go);
        double ahead = foot(s.x + ux * (go + 0.25), Double.isNaN(y) ? s.y : y, s.z + uz * (go + 0.25));
        if (Double.isNaN(y) || Double.isNaN(ahead)) {
            return false;
        }
        s.x += ux * go;
        s.z += uz * go;
        s.y += Math.clamp(y - s.y, -dt * 9, dt * 7);
        s.turn(Math.atan2(uz, ux), dt * 10);
        return true;
    }

    /** Along the way they have. True once it is at its end, or there is none, or it is blocked. */
    boolean along(Soul s, double speed, float dt) {
        if (s.way == null) {
            return true;
        }
        double[] a = new double[4];
        for (double on = 0.1; on < Gates.REACH && gates != null && gates.near(s.x, s.z); on += 0.1) {
            s.way.point(s.along + on, a);
            if (gates.ahead(s.x, s.y, s.z, a[0], a[1], a[2], on)) {
                s.turn(a[3], dt * 9);
                return false;
            }
        }
        s.along += speed * dt;
        s.way.point(s.along, a);
        double y = foot(a[0], a[1], a[2]);
        if (Double.isNaN(y)) {
            y = foot(a[0], s.y, a[2]);
        }
        if (Double.isNaN(y) && world.getChunk((int) Math.floor(a[0]) >> 5, (int) Math.floor(a[1]) >> 5, (int) Math.floor(a[2]) >> 5) == null) {
            y = a[1]; // nobody is there to see the ground they go on
        }
        for (double on = 0.3; on < 1 && Double.isNaN(y); on += 0.3) {
            // Only a corner that the way cuts, if there is ground again right after.
            double[] next = new double[4];
            s.way.point(s.along + on, next);
            y = Double.isNaN(foot(next[0], next[1], next[2])) ? y : s.y;
        }
        if (Double.isNaN(y)) {
            s.way = null;
            s.found = -9;
            return true;
        }
        s.x = a[0];
        s.z = a[2];
        s.y += Math.clamp(y - s.y, -dt * 9, dt * 7);
        s.turn(a[3], dt * 9);
        return s.along >= s.way.length();
    }

    /** Goes to a place that may move: straight if it is near, else by a way that is found again every so often. */
    private void to(Soul s, double x, double y, double z, double speed, float dt) {
        double d = Math.hypot(x - s.x, z - s.z);
        if (d < 5 && Math.abs(y - s.y) < 1.3 && straight(s, x, z, speed, dt)) {
            s.way = null;
            return;
        }
        double moved = Math.hypot(x - s.goalX, z - s.goalZ);
        double old = t - s.found;
        if (searches > 0 && (s.way == null && old > 0.6 || moved > 1.5 && old > 0.8 || moved > 0.3 * d && old > 0.4)) {
            searches--;
            Route r = now.toward(s.x, s.y, s.z, x, y, z, 3000);
            s.found = t;
            s.goalX = x;
            s.goalZ = z;
            if (r != null) {
                s.way = r;
                s.along = 0;
            }
        }
        along(s, speed, dt);
    }

    /** Along the streets to somewhere that may be far. True when they are there. */
    boolean travel(Soul s, double x, double y, double z, double speed, float dt) {
        s.nowhere = false;
        if (Math.hypot(x - s.x, z - s.z) < 0.7 && Math.abs(y - s.y) < 1.6) {
            s.way = null;
            return true;
        }
        if (s.way != null && t - s.found > 3 && Math.hypot(x - s.goalX, z - s.goalZ) > 14) {
            s.way = null; // it has gone somewhere else
        }
        if (s.way == null && t - s.found > 0.4) {
            Route r = ways.find(new double[]{s.x, s.y, s.z}, new double[]{x, y, z}, patient);
            if (r == null) {
                return false; // being looked for
            }
            s.found = t;
            s.nowhere = r.length() < 0.5;
            if (s.nowhere) {
                return false;
            }
            s.way = r;
            s.along = 0;
            s.goalX = x;
            s.goalZ = z;
        }
        boolean ended = along(s, speed, dt);
        s.nowhere = s.way == null; // the ground is gone
        if (ended && s.found < t - 0.5) {
            // As far as that way goes: on straight if it isn't far, and by another after a while.
            s.along = s.way == null ? 0 : s.way.length();
            s.nowhere |= Math.hypot(x - s.x, z - s.z) > 3;
            if (t - s.found > 5 && Math.hypot(x - s.x, z - s.z) > 5) {
                s.way = null;
                s.found = t;
            } else {
                to(s, x, y, z, speed, dt);
            }
        }
        return false;
    }

    /** What was done to them where nobody saw it gets about. */
    private void tell(Person p) {
        if (p.told != null) {
            standing(p.told).add(p.anger, p.fine);
            say(p, "Guards! Over here!");
            call(p.told, true);
            p.told = null;
            p.anger = 0;
            p.fine = 0;
        }
    }

    private void back(Person p, Soul s, float dt) {
        tell(p);
        p.doings.at(t - p.late, moment);
        double d = Math.hypot(moment.x - s.x, moment.z - s.z);
        boolean seen = false;
        for (Visitor v : visitors) {
            seen |= away(p, v) < 40 || Math.hypot(v.x() - moment.x, v.z() - moment.z) < 40;
        }
        if (d < 1.2 && Math.abs(moment.y - s.y) < 1.6 || !seen || s.until < t) {
            rejoin(p);
            return;
        }
        double speed = d > 25 ? 3.4 : 2.3;
        if (d > 30) {
            // Where they will be is as good as where they are.
            if (!travel(s, moment.x, moment.y, moment.z, speed, dt) && s.way != null && s.along >= s.way.length()) {
                s.way = null;
            }
        } else {
            to(s, moment.x, moment.y, moment.z, speed, dt);
        }
    }

    /** How fast somebody still gets on, of how fast they would. */
    static double lame(Person p) {
        int legs = Math.max(p.wound(Injuries.Part.LEFT_LEG), p.wound(Injuries.Part.RIGHT_LEG));
        return legs == 0 ? 1 : legs == 1 ? 0.75 : 0.45;
    }

    private void flee(Person p, Soul s, float dt) {
        double speed = (p.isChild() ? 5.6 : 4.7 + (p.id.hashCode() & 3) * 0.25) * lame(p);
        if (s.way == null && t - s.found > 0.5 && searches > 0) {
            searches--;
            s.found = t;
            // Away from them, and a little to one side.
            double a = Math.atan2(s.z - s.at.z(), s.x - s.at.x()) + ((p.id.hashCode() >> 3 & 7) - 3.5) * 0.17;
            for (int k = 0; k < 3; k++) {
                double b = a + (k == 0 ? 0 : k == 1 ? 0.9 : -0.9);
                Route r = now.toward(s.x, s.y, s.z, s.x + Math.cos(b) * 26, s.y, s.z + Math.sin(b) * 26, 1200);
                if (r != null && r.length() > 5) {
                    s.way = r;
                    s.along = 0;
                    break;
                }
            }
        }
        if (s.way != null ? along(s, speed, dt) : t - s.since > 2) {
            s.go(Mode.HIDE, t, 12 + (p.id.hashCode() & 7));
        }
    }

    /** They go for what stands there in somebody's stead, and strike it as they would strike them. */
    private void fooled(Person p, Soul s, Visitor v, double[] at, float dt) {
        Weapon with = Weapon.of(s.weapon);
        if (s.stance.swing == null) {
            s.stance.swing = new Swing();
        }
        Swing swing = s.stance.swing;
        swing.with(with, false);
        s.stance.draws = -1;
        s.shoots = 0;
        s.lastX = at[0];
        s.lastY = at[1];
        s.lastZ = at[2];
        double d = Math.hypot(at[0] - s.x, at[2] - s.z);
        if (d > Math.max(1.1, with.reach - 1) && !swing.coming()) {
            to(s, at[0], at[1], at[2], (p.guard() < 0 ? 4.8 : 5.6) * lame(p), dt);
            return;
        }
        s.way = null;
        s.turn(Math.atan2(at[2] - s.z, at[0] - s.x), dt * 7);
        if (swing.coming()) {
            s.stance.aims += (0 - s.stance.aims) * Math.min(1, dt * 12);
        }
        if (t >= s.strikes && swing.ready() && !swing.wards()) {
            s.strikes = t + 1.4;
            s.landed = false;
            swing.strike(with.ways()[Math.floorMod(dice(p) / 7, with.ways().length)], false);
        }
        if (!s.landed && swing.cuts() && swing.to() > -0.05f) {
            s.landed = true; // it goes through as if there were nothing in it, and there isn't
            v.unmasked(p);
        }
    }

    // ------------------------------------------------------------------ guards

    private void chase(Person p, Soul s, float dt) {
        Visitor v = s.at;
        if (t < s.sets) {
            face(s, v, dt);
            return;
        }
        Standing st = standing(v);
        boolean guard = p.guard() >= 0;
        if (!s.practice && (v.down() || guard && st.mood() == Standing.Mood.FINE || s.until < t && !guard)) {
            s.go(Mode.BACK, t, 120);
            return;
        }
        if (guard && !s.practice) {
            if (yielding(v)) {
                s.go(Mode.YIELD, t, 25);
                return;
            }
            if (s.mode == Mode.CATCH && st.mood() == Standing.Mood.HUNTED) {
                s.go(Mode.FIGHT, t, 90);
            }
        }
        double[] stead = v.stead();
        if (stead != null) {
            fooled(p, s, v, stead, dt);
            return;
        }
        double d = away(p, v);
        if ((ticks + p.id.hashCode()) % 6 == 0 && (sees(p, v) || d < Math.max(2.5, v.steps()) && !v.quiet() && !v.disguised())) { // whoever hears steps looks round, and sees one of their own
            s.seen = t;
        }
        if (t - s.seen < (v.disguised() ? 0.15 : 1.5)) { // for a moment they know where somebody went; not which of their own it was
            s.lastX = v.x();
            s.lastY = v.y();
            s.lastZ = v.z();
        } else if (t - s.seen > 7) {
            s.go(Mode.SEARCH, t, 16);
            return;
        }
        double fast = (p.mind != null ? 5.4 + 0.4 * p.delver() : !guard ? 4.8 + 0.3 * Math.max(0, p.skill()) : new double[]{5.3, 5.9, 7.6}[p.guard()]) * lame(p);
        boolean level = Math.abs(v.y() - s.y) < 1.7;
        Weapon with = Weapon.of(s.weapon);
        double reach = Math.max(1.3, with.reach - 0.95);
        boolean open = d < reach + 0.5 && clear(s.x, s.y + 1.1, s.z, v.x(), v.y() + 0.6 * v.height(), v.z()); // nobody is caught or hit through a door
        if (s.stance.swing == null) {
            s.stance.swing = new Swing();
        }
        Swing swing = s.stance.swing;
        swing.with(with, false);
        // It goes for a part of them, as high as that is.
        if (swing.coming()) {
            double up = v.y() + v.height() * high(s.aims) - s.y - 1.36 * p.look.tall;
            s.stance.aims += (float) ((Math.atan2(up, Math.max(0.7, d)) - s.stance.aims) * Math.min(1, dt * 12));
            goesFor(s, v, d);
        }
        wards(p, s, v, d < reach + 1.2, dt);
        if (s.roll >= 0) {
            heard.at(Heard.What.ROLLS, s.x, s.y, s.z);
            return;
        }
        s.kept = v.wards() && d < 4 ? s.kept + dt : Math.max(0, s.kept - dt * 2);
        if (s.mode == Mode.FIGHT && t - s.seen < 1) {
            if (d < 9 && (p.health() < 0.95f || v.strikes() && d < 3)) {
                wits.cries(p, s, v);
            }
            if (with != Weapon.BOW && wits.moves(p, s, v, d, reach, level, dt)) {
                s.way = null;
                s.stance.draws = -1;
                s.shoots = 0;
                lands(p, s, v, away(p, v), reach, level, open);
                return;
            }
        }
        if (s.keeps > 0 && d >= reach && d < s.keeps + 1.5 && t - s.seen < 1 && !swing.wards()) {
            // What they have reaches further than an arm: they stay out of the other's, and on the move.
            face(s, v, dt);
            s.way = null;
            s.stance.draws = -1;
            s.shoots = 0;
            if (d < s.keeps - 1.5) {
                backs(p, s, v, d, 2.9, dt);
            } else {
                wits.aside(p, s, v, dt);
            }
            lands(p, s, v, d, reach, level, open);
            return;
        }
        if (d < reach && level && open && t - s.seen < 1) {
            face(s, v, dt);
            s.way = null;
            s.stance.draws = -1;
            s.shoots = 0;
            if (with.reach > 3 && d < with.reach - 1.4 && !swing.coming() && s.mode != Mode.CATCH) {
                backs(p, s, v, d, 1.3, dt); // what is long is no use so near
            }
            if (s.mode == Mode.CATCH) {
                v.caught(p);
                s.until = Math.min(s.until, t + 60);
                return;
            }
            if (t >= s.strikes && swing.ready() && !swing.wards()) {
                int dice = dice(p);
                boolean heavy = dice % 4 == 0;
                float[][] ways = with.ways();
                s.strikes = t + ((guard && p.guard() == 2 ? 0.95 : 1.25 - 0.08 * Math.max(0, p.skill())) + (p.id.hashCode() & 3) * 0.1) * (0.4 + 0.6 * (heavy ? with.heavy : with.quick) / 0.5);
                s.landed = false;
                wits.aims(p, s, v, dice);
                // From one side or the other, or from above: whatever goes with what they have.
                swing.strike(ways[Math.floorMod(dice / 7, ways.length)], heavy);
            }
        } else {
            // From all sides, not in a row.
            double a = (p.id.hashCode() & 15) * 0.39;
            double off = d > 6 ? 0 : 0.9;
            if (p.mind == null && Math.hypot(s.lastX - s.x, s.lastZ - s.z) > 40) {
                s.seen = Math.max(s.seen, t - 5); // they were told where
                travel(s, s.lastX, s.lastY, s.lastZ, fast, dt);
                return;
            }
            boolean archer = with == Weapon.BOW && t - s.seen < 0.5 && p.wound(Injuries.Part.LEFT_ARM) < 2 && p.wound(Injuries.Part.RIGHT_ARM) < 2;
            if (archer && d < 5) {
                backs(p, s, v, d, 1.7, dt); // a bow wants room
            } else if ((!archer || d > 20) && (!swing.coming() || d > reach + 0.3)) {
                to(s, s.lastX + Math.cos(a) * off, s.lastY, s.lastZ + Math.sin(a) * off, fast, dt);
            }
            if (archer && d < 24) {
                shoot(p, s, v, dt);
            } else if (s.mode == Mode.FIGHT && p.guard() >= 1 && !s.practice && t - s.seen < 0.5 && (d > 7 || !level) && d < 34 && p.wound(Injuries.Part.LEFT_ARM) < 2) {
                shoot(p, s, v, dt);
            } else {
                s.stance.draws = -1;
                s.shoots = 0;
            }
        }
        lands(p, s, v, d, reach, level, open);
    }

    /** What a blow of theirs does once it is there. */
    private void lands(Person p, Soul s, Visitor v, double d, double reach, boolean level, boolean open) {
        Swing swing = s.stance.swing;
        Weapon with = swing.with();
        boolean guard = p.guard() >= 0;
        if (!s.landed && (!swing.coming() || swing.cuts() && swing.to() > (swing.stabs() ? -0.25f : -0.05f))) {
            s.landed = true;
            if (swing.shoves()) {
                if (d < Wits.HANDS + 0.25 && level && open && !v.untouchable()) {
                    double n = Math.max(0.1, Math.hypot(v.x() - s.x, v.z() - s.z));
                    double[] g = goesFor(s, v, d);
                    swing.arrives(g[0], g[1], g[2], 0);
                    swing.met(0.6f);
                    v.shoved((v.x() - s.x) / n, (v.z() - s.z) / n, (float) (0.6 + 0.4 * p.look.wide * p.look.tall) * (guard ? 1.1f : 1), p);
                }
                return;
            }
            if (p.mind != null) {
                p.mind.swung(swing);
            }
            boolean there = d < reach + 0.5 && level && open && !v.untouchable();
            double[] at = there && !with.roundabout() ? stops(p, s, v) : null;
            if (at != null && with.through() && v.parted(at[0], at[1], at[2], p)) {
                at = null; // it goes on through that, and into them
            }
            if (at != null) {
                // Their weapon was in the way.
                swing.arrives(at[0], at[1], at[2], 0);
                swing.bounces();
                s.strikes = Math.max(s.strikes, t + 0.75);
                v.stopped(at[0], at[1], at[2], swing.heavy(), p);
            } else if (there) {
                float much = (guard ? Numbers.GUARD_HARM[p.guard()] : Numbers.harm(s.weapon) * (0.5f + 0.06f * Math.max(0, p.skill()))) * (swing.heavy() ? 1.8f : 1) * (s.lamp ? 0.4f : 1);
                double[] g = goesFor(s, v, d);
                swing.arrives(g[0], g[1], g[2], 0);
                swing.met(0.5f);
                if (v.hurt(new Hit(s.weapon, with.way(swing.stabs()), swing.heavy(), much, s.aims, s.x, s.z, p))) {
                    // Off their iron, as off anybody's.
                    swing.bounces();
                    s.strikes = Math.max(s.strikes, t + 0.7);
                }
                if (s.lamp) {
                    v.unlit(p);
                }
            } else {
                Person q = wits.beyond(p, s, reach + 0.6);
                if (q != null) {
                    strays(p, s, q, swing, reach + 1.2);
                }
            }
            s.lamp = false;
        }
    }

    /** A blow that found nobody goes on into somebody it wasn't meant for. */
    private void strays(Person p, Soul s, Person q, Swing swing, double reach) {
        double y = s.y + 1.36 * p.look.tall;
        float[] to = {(float) (q.x - s.x), (float) (q.y + 1.1 - y), (float) (q.z - s.z)};
        float n = (float) Math.sqrt(to[0] * to[0] + to[1] * to[1] + to[2] * to[2]);
        for (int k = 0; k < 3; k++) {
            to[k] /= Math.max(1e-3f, n);
        }
        Touch.Spot at = touch(q, s.x, y, s.z, to[0], to[1], to[2], (float) reach);
        if (at == null) {
            return;
        }
        swing.met(0.5f);
        Cut c = new Cut(s.weapon, swing.heavy(), swing.stabs(), 0.8f, swing.stabs() ? to : new float[]{-to[2], 0, to[0]}, to,
                s.x + to[0] * at.far(), y + to[1] * at.far(), s.z + to[2] * at.far(), at, strewn);
        astray(q, c, s.at);
    }

    /** Somebody is hit by what was meant for a visitor. Nobody holds that against anybody, but they don't stay to see more of it. */
    public void astray(Person q, Cut c, Visitor v) {
        cut(null, q, c);
        if (!q.dead() && !q.off() && ashore(q) && v != null) {
            leave(q, Mode.FLEE, v, 12);
        }
    }

    /** What they hold is meant for that side of somebody that is towards them, as high as the part is they go for. */
    private static double[] goesFor(Soul s, Visitor v, double d) {
        double in = 0.2 / Math.max(0.2, d);
        double[] g = {v.x() + (s.x - v.x()) * in, v.y() + v.height() * high(s.aims), v.z() + (s.z - v.z()) * in};
        s.stance.swing.goesFor(g[0], g[1], g[2], 0);
        return g;
    }

    /** Any number, another one every time. */
    int dice(Person p) {
        int h = ticks * 0x9E3779B1 + p.id.hashCode() * 31;
        return (h ^ h >>> 15) & 0xFFFFFF;
    }

    /** Which part of somebody a blow is meant for: mostly the middle, and what pulls or sweeps goes for the legs. */
    static Injuries.Part aims(Weapon with, int dice) {
        int d = Math.floorMod(dice, 20);
        if ((with == Weapon.SICKLE || with == Weapon.STAFF) && d < 8) {
            return d % 2 == 0 ? Injuries.Part.LEFT_LEG : Injuries.Part.RIGHT_LEG;
        }
        if (with == Weapon.THIN_EDGE && d < 11) { // whoever has one knows what it is for
            return d < 3 ? Injuries.Part.BODY : d < 4 ? Injuries.Part.HEAD : d < 6 ? Injuries.Part.LEFT_ARM : d < 8 ? Injuries.Part.RIGHT_ARM : d % 2 == 0 ? Injuries.Part.LEFT_LEG : Injuries.Part.RIGHT_LEG;
        }
        return d < 9 ? Injuries.Part.BODY : d < 12 ? Injuries.Part.HEAD : d < 15 ? Injuries.Part.LEFT_ARM : d < 17 ? Injuries.Part.RIGHT_ARM : d < 19 ? Injuries.Part.LEFT_LEG : Injuries.Part.RIGHT_LEG;
    }

    /** How high up somebody a part is, of how tall they are. */
    private static double high(Injuries.Part at) {
        return at == Injuries.Part.HEAD ? 0.9 : at.leg() ? 0.3 : 0.68;
    }

    /** Which part something hits that comes so high up, of how tall they are, and so far to their left, in blocks. */
    public static Injuries.Part part(double high, double left) {
        return high > 0.84 ? Injuries.Part.HEAD : high < 0.47 ? left > 0 ? Injuries.Part.LEFT_LEG : Injuries.Part.RIGHT_LEG
                : left > 0.2 ? Injuries.Part.LEFT_ARM : left < -0.2 ? Injuries.Part.RIGHT_ARM : Injuries.Part.BODY;
    }

    /** They step back from somebody who is too near for what they fight with, unless there is no ground there. */
    private void backs(Person p, Soul s, Visitor v, double d, double fast, float dt) {
        double x = s.x + (s.x - v.x()) / Math.max(0.1, d) * fast * lame(p) * dt;
        double z = s.z + (s.z - v.z()) / Math.max(0.1, d) * fast * lame(p) * dt;
        double y = foot(x, s.y, z);
        if (!Double.isNaN(y) && Math.abs(y - s.y) < 0.3) {
            s.x = x;
            s.y = y;
            s.z = z;
        }
    }

    /** Who sees a blow coming may hold up what they have: guards do it more often than others, the better they are. */
    private void wards(Person p, Soul s, Visitor v, boolean near, float dt) {
        Swing swing = s.stance.swing;
        boolean comes = near && v.strikes() && s.mode == Mode.FIGHT;
        if (comes && !s.minded) {
            s.minded = true;
            if (wits.rolls(p, s, v)) {
                return;
            }
            int often = p.guard() >= 0 ? 30 + 15 * p.guard() : s.practice ? 30 : 12 + 11 * Math.max(0, p.skill());
            if (Weapon.of(s.weapon).guards() && dice(p) % 100 < often && swing.ready()) {
                s.wards = t + 0.7;
            }
        } else if (!comes && t > s.wards) {
            s.minded = false;
        }
        swing.ward(t < s.wards);
        if (swing.wards()) {
            face(s, v, dt);
        }
    }

    /** Where a blow of somebody meets what a visitor holds, or null. */
    private static double[] stops(Person p, Soul s, Visitor v) {
        return Steel.stops(v.steel(), new double[]{s.x, s.y + 1.36 * p.look.tall, s.z}, new double[]{v.x(), v.y() + 0.7 * v.height(), v.z()}, s.stance.swing);
    }

    /** What somebody has in their hand to stop a blow with, as {@link Steel} has it, or null. */
    public double[] steel(Person p) {
        Soul s = p.soul;
        if (s == null || p.dead() || s.weapon == null || s.mode != Mode.FIGHT && s.mode != Mode.SPAR && s.mode != Mode.CATCH && s.mode != Mode.SEARCH) {
            return null;
        }
        return p.steel != null && ticks - p.posedAt < 20 ? p.steel : Steel.held(s.x, s.y, s.z, s.yaw, 0, s.stance.swing, s.weapon, p.look.tall);
    }

    /**
     * Somebody pushes somebody with both hands. It hurts nobody by itself: they go back, whatever they held up is out of the way, and who can't get their feet under them
     * falls, or goes over what is behind them.
     *
     * @return how much of it comes back, in blocks a second
     */
    public float shoves(Visitor v, Person p, float dx, float dz, float how) {
        if (p.dead()) {
            return 0;
        }
        if (p.isLeader()) {
            strike(v, p, 0, dx, dz);
            return 4;
        }
        boolean unseen = !notices(p, v);
        strike(v, p, 0, dx, dz);
        Soul s = p.soul;
        if (s == null || p.isChild() || s.mode == Mode.OUT) {
            return 0;
        }
        float weighs = (iron(p) ? 1.3f : 1) * (0.6f + 0.4f * p.look.wide * p.look.tall);
        float k = how / weighs;
        s.pushX = dx * 5.5f * k;
        s.pushZ = dz * 5.5f * k;
        Swing swing = s.stance.swing;
        boolean open = swing != null && swing.coming() && swing.heavy();
        if (swing != null) {
            if (swing.wards()) {
                swing.knocked(true);
                s.wards = 0;
            } else if (swing.coming()) {
                swing.bounces();
                s.landed = true;
            }
        }
        s.stance.draws = -1;
        s.reels = Math.max(s.reels, 0.55f);
        s.stance.jolted = Injuries.Part.BODY;
        s.stance.jolt = 0;
        s.holds = Swing.HOLDS;
        s.stance.joltBy = 1.1f * k;
        s.stance.joltAhead = (float) (dx * Math.cos(s.yaw) + dz * Math.sin(s.yaw));
        s.stance.joltLeft = (float) (dx * Math.sin(s.yaw) - dz * Math.cos(s.yaw));
        // Over they go who were on one leg already, were pushed at a run, or didn't see it coming.
        if (s.floored <= 0 && !p.lamed() && k * (open || unseen ? 1.35f : 1) * (lame(p) < 0.7 ? 1.4f : 1) > 1.5f) {
            floors(s, new float[]{dx, dz});
        }
        return 0.6f * weighs;
    }

    // ------------------------------------------------------------------ what artifacts do to them

    private Pace pace = Pace.EVEN;

    /** Told how fast time goes for them where they are. */
    public void paces(Pace by) {
        pace = by;
    }

    /** Everybody near a place, dead or not. */
    public List<Person> around(double x, double y, double z, double within) {
        List<Person> out = new ArrayList<>(0);
        for (Person p : near) {
            if (Math.abs(p.x - x) < within && Math.abs(p.y + 0.9 - y) < within + 0.9 && Math.abs(p.z - z) < within && (!p.dead() || p.soul != null && p.soul.y > -90000)) {
                out.add(p);
            }
        }
        return out;
    }

    /** Whether they keep to the ground whatever is done to them: a child, the leader, whoever is aboard something. */
    private boolean firm(Person p) {
        return p.isChild() || p.isLeader() || !p.off() && !ashore(p); // who was thrown already has no ground under them either
    }

    /** What they weigh against somebody of ordinary size. */
    public float weighs(Person p) {
        return (iron(p) ? 1.3f : 1) * (0.6f + 0.4f * p.look.wide * p.look.tall);
    }

    /** Throws somebody through the air, in blocks a second. They come down where they come down. */
    public void flings(Visitor v, Person p, float vx, float vy, float vz) {
        if (firm(p)) {
            return;
        }
        Soul s = p.off() ? p.soul : leave(p, p.dead() ? Mode.DEAD : Mode.FLEE, v != null ? v : visitors.isEmpty() ? null : visitors.getFirst(), 10);
        float k = 1 / Math.max(0.8f, weighs(p));
        s.vx = s.flung ? Math.max(Math.abs(s.vx), Math.abs(vx * k)) * Math.signum(vx) : vx * k;
        s.vz = s.flung ? Math.max(Math.abs(s.vz), Math.abs(vz * k)) * Math.signum(vz) : vz * k;
        s.vy = Math.max(s.flung ? s.vy : 0, vy * k);
        s.pushX = s.pushZ = 0;
        s.roll = -1;
        s.reels = 0;
        s.floored = 0;
        s.hurled &= s.flung;
        if (!s.flung && !p.dead()) {
            falls(s, new float[]{vx, vz});
            if (s.stance.swing != null) {
                s.stance.swing.drop();
            }
            s.landed = true;
        }
        s.flung = true;
        s.high = Double.isNaN(s.high) ? s.y : Math.max(s.high, s.y);
    }

    /** Pulls somebody along the ground, so fast. */
    public void drags(Visitor v, Person p, float vx, float vz) {
        if (firm(p)) {
            return;
        }
        if (!p.off()) {
            leave(p, p.dead() ? Mode.DEAD : Mode.FLEE, v, 10);
        }
        p.soul.pushX = vx;
        p.soul.pushZ = vz;
    }

    /** Something holds them where they are, by whatever it went through; null lets them go. */
    public void nails(Person p, double[] at) {
        if (at != null && !p.off() && !firm(p)) {
            leave(p, Mode.FLEE, visitors.isEmpty() ? null : visitors.getFirst(), 20);
        }
        if (p.soul != null) {
            p.soul.nailed = firm(p) ? null : at;
        }
    }

    /** They see nothing but light for so long, and feel for whoever is there. */
    public void blinds(Person p, double seconds) {
        if (p.dead() || p.asleep()) {
            return;
        }
        if (p.off()) {
            p.soul.blind = Math.max(p.soul.blind, t + seconds);
            p.soul.reels = Math.max(p.soul.reels, 0.8f);
        } else {
            p.stopped = Math.max(p.stopped, 1);
        }
    }

    /** They stop in whatever they are at for so many seconds, and only sway. */
    public void reels(Person p, float seconds) {
        if (p.dead() || p.asleep()) {
            return;
        }
        if (p.off()) {
            p.soul.reels = Math.max(p.soul.reels, seconds);
        } else {
            p.stopped = Math.max(p.stopped, seconds);
        }
    }

    /** Whether they see nothing but light just now. */
    public boolean blinded(Person p) {
        return p.off() ? p.soul.blind > t : p.stopped > 0;
    }

    /** What they fight with is in two. What it was, or null if they held nothing. */
    public Kind parts(Person p) {
        Soul s = p.soul;
        if (s == null || s.weapon == null) {
            return null;
        }
        Kind k = s.weapon;
        s.weapon = null;
        s.stance.draws = -1;
        s.wards = 0;
        if (s.stance.swing != null) {
            s.stance.swing.drop();
        }
        s.landed = true;
        return k;
    }

    /** Whether they are out to hurt whoever they are at. */
    public boolean means(Person p) {
        return p.off() && !p.dead() && !p.out() && p.soul.mode == Mode.FIGHT;
    }

    /** How far up they look at whoever they are at, in radians. */
    public double looksUp(Person p) {
        Visitor v = p.off() ? p.soul.at : null;
        return v == null ? 0 : Math.atan2(v.y() + v.height() * 0.6 - p.y - p.tall() * 0.92, Math.max(0.3, Math.hypot(v.x() - p.x, v.z() - p.z)));
    }

    /** Something of theirs comes back into their hand. False if that is full, or not theirs to hold any more. */
    public boolean gets(Person p, Item i) {
        if (!p.off() || p.dead() || p.out() || p.soul.weapon != null) {
            return false;
        }
        p.soul.weapon = i.kind();
        return true;
    }

    /** There is nothing left of somebody: they die of it, and no body lies anywhere. What was on them lies there, if {@code leaves}. */
    public void gone(Visitor v, Person p, boolean leaves) {
        if (p.isLeader() || p.isChild()) {
            strike(v, p, 1, 0, 0);
            return;
        }
        double x = p.x;
        double y = p.y;
        double z = p.z;
        if (!p.dead()) {
            boolean practice = p.off() && p.soul.practice;
            Kind armed = p.soul == null ? null : p.soul.weapon;
            if (!leaves && p.soul != null) {
                p.soul.weapon = null; // that is gone as well
            }
            die(p, 0, 0);
            if (!practice && v != null) {
                crime(v, p.guard() >= 0 ? Crime.GUARD_KILLING : Crime.KILLING, 0, x, y, z, null);
            }
        }
        if (leaves) {
            for (Item i : pockets(p).items()) {
                litter.drop(i, x, y + 0.6, z);
            }
        }
        p.pockets = new Bag(6, 5, true); // and whoever comes after them has their own
        if (p.soul != null) {
            p.soul.nailed = null;
            p.soul.y = -99999;
        }
        p.y = -99999;
    }

    /** Something went off that nobody within so many blocks can have missed: whoever isn't there to fight runs. */
    public void alarmed(Visitor v, double x, double y, double z, double within) {
        for (Person p : List.copyOf(near)) {
            if (Math.hypot(p.x - x, p.z - z) < within && !p.off() && p.guard() < 0 && p.delver() < 1 && ashore(p) && !p.asleep()) {
                leave(p, Mode.FLEE, v, 14);
            }
        }
    }

    /**
     * Something sounds there as if somebody were at it: whoever hunts somebody they don't see any more goes to look, until they stand over it.
     *
     * @param what   what makes the sound: nobody goes twice
     * @param within how far it draws them, in blocks
     */
    public void lured(Object what, double x, double y, double z, double within) {
        for (Person p : near) {
            Soul s = p.soul;
            if (s == null || p.dead() || p.asleep() || s.fooled == what || s.mode != Mode.FIGHT && s.mode != Mode.CATCH && s.mode != Mode.SEARCH || t - s.seen < 1.5) {
                continue;
            }
            double d = Math.hypot(Math.hypot(s.x - x, s.z - z), s.y - y);
            if (d < 2.2) {
                s.fooled = what;
            } else if (d < within) {
                s.lastX = x;
                s.lastY = y;
                s.lastZ = z;
                s.until = Math.max(s.until, t + 8);
                if (s.mode == Mode.SEARCH) {
                    s.since = t;
                } else {
                    s.seen = Math.max(s.seen, t - 5); // they think they know where they are
                }
            }
        }
    }

    /** What they are at stops them, whatever it is: they stare, for so long. */
    public void stares(Person p, Visitor v, double seconds) {
        if (!p.dead() && !p.asleep() && !p.off() && ashore(p) && p.guard() < 0) {
            Soul s = leave(p, Mode.FLEE, v, seconds);
            s.reels = Math.max(s.reels, 0.7f);
        }
    }

    /** As fast as this, blocks a second, the ground is the end of anybody, and leaves them flat on it. */
    static final float SPLATS = 28;
    /** So far they fall until they are nobody's concern any more. */
    private static final double GONE_DOWN = 700;

    /** Whoever sees to what it looks and sounds like when somebody comes down like that. */
    public interface Splat {
        void at(double x, double y, double z, float speed);
    }

    public Splat splat = (x, y, z, speed) -> { };

    /** They hit the ground that fast. */
    void splats(Person p, float speed) {
        if (!p.dead()) {
            die(p, 1, 0);
        }
        Soul s = p.soul;
        s.splat = t;
        s.led = false;
        s.pushX = s.pushZ = 0;
        s.stance.fallen = 1;
        splat.at(s.x, s.y, s.z, speed);
    }

    /** The ground under them is gone, or they went over it: down they go, however far that is. */
    private void plunges(Soul s) {
        if (!s.flung) {
            s.flung = true;
            s.hurled = false;
            s.vx = (float) (1.6 * Math.cos(s.yaw));
            s.vz = (float) (1.6 * Math.sin(s.yaw));
            s.vy = 0;
            s.high = s.y;
        }
    }

    /** Thrown up as fast as that somebody goes higher than they are tall by far; more slowly they are only knocked over. */
    private static final float HURLED = 14;

    /** Whether there is nothing under them for a good way down. */
    private boolean deep(Soul s) {
        int qx = (int) Math.floor(s.x * 4);
        int qz = (int) Math.floor(s.z * 4);
        int h = (int) Math.floor(s.y * 4 + 0.01);
        for (int d = 1; d < 48; d++) {
            if (solid(qx, h - d, qz)) {
                return false;
            }
        }
        return true;
    }

    /** Through the air, and down on the ground: hard, from high up. */
    private void flies(Person p, Soul s, float dt) {
        s.vy = Math.max(-70, s.vy - 22 * dt);
        double x = s.x + s.vx * dt;
        double z = s.z + s.vz * dt;
        int qx = (int) Math.floor((x + Math.signum(s.vx) * 0.25) * 4);
        int qz = (int) Math.floor((z + Math.signum(s.vz) * 0.25) * 4);
        int qy = (int) Math.floor(s.y * 4);
        if (solid(qx, qy + 2, qz) || solid(qx, qy + 5, qz)) {
            double hard = Math.hypot(s.vx, s.vz);
            if (hard > 9 && !p.dead()) {
                strike(s.at, p, (float) (hard - 9) * 3, 0, 0); // against a wall
            }
            s.vx *= -0.15f;
            s.vz *= -0.15f;
        } else {
            s.x = x;
            s.z = z;
        }
        double y = s.y + s.vy * dt;
        qx = (int) Math.floor(s.x * 4);
        qz = (int) Math.floor(s.z * 4);
        if (s.vy > 0 && solid(qx, (int) Math.floor((y + 1.75) * 4), qz)) {
            s.vy = 0;
            y = s.y;
        }
        s.high = Double.isNaN(s.high) ? s.y : Math.max(s.high, s.y);
        s.stance.pace = 0;
        s.stance.leaps = false;
        s.hurled |= s.vy > HURLED;
        if (!p.dead() && (s.hurled || s.vy < -3 && (s.high - s.y > 5 || deep(s)))) {
            // Hurled up high, or a long way down: they are in it as anybody is.
            s.stance.fallen = Math.max(0, s.stance.fallen - dt * 3);
            s.stance.way = Stance.Way.AIR;
        } else {
            s.stance.fallen = Math.min(1, s.stance.fallen + dt * 2.5f);
        }
        if (s.vy <= 0) {
            for (int q = (int) Math.floor(s.y * 4 - 0.01); q >= Math.floor(y * 4); q--) {
                if (solid(qx, q, qz)) {
                    s.y = (q + 1) / 4.0;
                    s.flung = false;
                    if (-s.vy > SPLATS) {
                        s.high = Double.NaN;
                        splats(p, -s.vy);
                        return;
                    }
                    s.pushX = s.vx * 0.4f;
                    s.pushZ = s.vz * 0.4f;
                    double fell = s.high - s.y;
                    if (!p.dead() && fell <= 4.5) {
                        s.high = Double.NaN;
                        floors(s, new float[]{s.vx + 1e-3f, s.vz});
                    }
                    slides(p, s, 1e-4f);
                    return;
                }
            }
            if (world.getBlock((int) Math.floor(s.x), (int) Math.floor(y), (int) Math.floor(s.z)) == World.UNLOADED || s.high - y > GONE_DOWN) {
                s.flung = false;
                if (!p.dead()) {
                    die(p, 1, 0);
                }
                return;
            }
        }
        s.y = y;
    }

    /** Whether they hold it up to be hit. */
    public boolean wards(Person p) {
        return p.soul != null && p.soul.stance.swing != null && p.soul.stance.swing.wards();
    }

    /** A blow met what somebody holds. It does nothing to them, but their arm feels it, and what they were at is over. */
    public void parried(Visitor v, Person p, float px, float pz, boolean heavy) {
        strike(v, p, 0, px, pz);
        Soul s = p.soul;
        if (s == null) {
            return;
        }
        Swing swing = s.stance.swing;
        if (swing != null && swing.wards()) {
            swing.knocked(heavy);
            s.wards = heavy ? 0 : t + 0.45;
            s.reels = heavy ? 0.35f : 0; // it was held up for that
            if (heavy && Weapon.of(s.weapon).brittle()) {
                s.weapon = null; // that was a broom
            }
        } else if (swing != null && swing.coming()) {
            swing.bounces();
            s.landed = true;
        }
        s.stance.jolted = Injuries.Part.RIGHT_ARM;
        s.stance.jolt = 0;
        s.stance.joltBy = heavy ? 1 : 0.55f;
        s.stance.joltAhead = (float) (px * Math.cos(s.yaw) + pz * Math.sin(s.yaw));
        s.stance.joltLeft = (float) (px * Math.sin(s.yaw) - pz * Math.cos(s.yaw));
        s.strikes = Math.max(s.strikes, t + (heavy ? 0.9 : 0.55));
    }

    /** Draws a bow, and lets go. */
    private void shoot(Person p, Soul s, Visitor v, float dt) {
        double every = 2.6 - 0.5 * p.guard();
        if (s.shoots == 0) {
            s.shoots = t + 1.6;
        }
        face(s, v, dt);
        double ax = s.x;
        double ay = s.y + 1.45 * p.look.tall;
        double az = s.z;
        double dx = v.x() - ax;
        double dy = v.y() + 1 - ay;
        double dz = v.z() - az;
        double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
        s.stance.draws = (float) Math.clamp(1 - (s.shoots - t) / DRAWS, 0, 1);
        s.stance.aims = (float) Math.atan2(dy, Math.hypot(dx, dz));
        if (t < s.shoots) {
            return;
        }
        for (Person q : near) {
            if (q != p && !q.dead() && Math.abs(q.y - s.y) < 2 && Wits.between(q.x, q.z, s.x, s.z, v.x(), v.z(), 0.7)) {
                s.shoots = t + 0.25; // not through one of their own
                wits.aside(p, s, v, dt * 15);
                return;
            }
        }
        s.shoots = t + every;
        double speed = 34;
        double miss = (0.02 + 0.03 * (2 - Math.max(0, p.guard()))) * d;
        dx += Math.sin(t * 7.1) * miss;
        dz += Math.cos(t * 9.7) * miss;
        // From before the bow, and not out of their own chest.
        double k = 0.75 / d;
        Shots.Shot a = shots.shoot(new Item(Kind.ARROW, 1, p.guard() >= 0 ? "guard" : p.role), p, ax + dx * k, ay + dy * k, az + dz * k, dx / d * speed, dy / d * speed + d / speed * 4.9, dz / d * speed);
        a.harm = p.guard() == 2 ? 20 : 12;
        heard.at(Heard.What.LOOSE, ax, ay, az);
    }

    /** From how fast on an arrow goes through hard leather, in blocks a second: from far off it is only turned. */
    private static final double DRIVES = 27;
    /** Seconds it takes to draw a bow. */
    public static final double DRAWS = 1.3;

    /** What the town does that is to be heard and that nobody would guess from how it looks. */
    public interface Heard {
        enum What {LOOSE, STICKS, CLATTERS, ROLLS}

        void at(What what, double x, double y, double z);
    }

    private Heard heard = (what, x, y, z) -> { };

    public void heard(Heard by) {
        heard = by;
    }

    /** What is in the way of what guards shot. */
    private final Shots.Way flies = new Shots.Way() {
        @Override
        public double free(double x, double y, double z, double dx, double dy, double dz, double far) {
            for (double k = 0; k < far; k += 0.06) {
                double to = Math.min(far, k + 0.06);
                int id = doors.between(x + dx * k, y + dy * k, z + dz * k, x + dx * to, y + dy * to, z + dz * to) ? VoxelType.TIMBER.id() : cube(x + dx * to, y + dy * to, z + dz * to);
                if (id != World.UNLOADED && VoxelType.isSolid(id)) {
                    return k;
                }
            }
            return far;
        }

        @Override
        public boolean meets(Shots.Shot a, float dx, float dy, float dz, double far) {
            for (Visitor v : visitors) {
                if (v.untouchable()) {
                    continue;
                }
                double over = v.lid(a.x, a.y, a.z, dx, dy, dz, far);
                if (over >= 0) {
                    a.y += 0.1;
                    a.glances(0.12);
                    return false;
                }
                double stops = Steel.meets(v.steel(), a.x, a.y, a.z, dx, dy, dz, far, 0.05);
                if (stops >= 0) {
                    v.stopped(a.x + dx * stops, a.y + dy * stops, a.z + dz * stops, false, a.by);
                    a.glances(0.12);
                    return false;
                }
                for (double k = 0; k <= far; k += 0.1) {
                    double x = a.x + dx * k;
                    double y = a.y + dy * k;
                    double z = a.z + dz * k;
                    if (Math.hypot(x - v.x(), z - v.z()) < 0.34 && y > v.y() && y < v.y() + v.height() + 0.05) {
                        // How far off their middle it goes by says which side of them it is.
                        double level = Math.max(1e-3, Math.hypot(dx, dz));
                        double off = ((v.x() - a.x) * dz - (v.z() - a.z) * dx) / level;
                        double facing = Math.cos(v.yaw()) * dx + Math.sin(v.yaw()) * dz;
                        if (v.hurt(new Hit(Kind.ARROW, Cut.Way.POINT, a.vx * a.vx + a.vy * a.vy + a.vz * a.vz > DRIVES * DRIVES, a.harm, part((y - v.y()) / v.height(), facing > 0 ? -off : off), a.x - a.vx, a.z - a.vz, a.by))) {
                            a.glances(0.12);
                            return false;
                        }
                        return true;
                    }
                }
            }
            for (Person q : near) {
                // Whoever has walked into it meanwhile.
                if (q == a.by || q.dead() || q.isChild() || q.isLeader() || Math.hypot(q.x - a.x, q.z - a.z) > far + 1.5 || Math.abs(q.y + 0.9 - a.y) > far + 1.5) {
                    continue;
                }
                Touch.Spot at = touch(q, a.x, a.y, a.z, dx, dy, dz, (float) far);
                if (at != null) {
                    float[] on = {dx, dy, dz};
                    Cut c = new Cut(Kind.ARROW, false, true, 1, on, on, a.x + dx * at.far(), a.y + dy * at.far(), a.z + dz * at.far(), at, strewn);
                    c.flew = true;
                    c.thrown = new Item(Kind.ARROW, 1, "guard");
                    astray(q, c, a.by == null || a.by.soul == null ? null : a.by.soul.at);
                    return true;
                }
            }
            return false;
        }

        @Override
        public void lands(Shots.Shot a, double x, double y, double z) {
            litter.sticks(a, x, y, z);
            heard.at(Heard.What.STICKS, x, y, z);
        }
    };

    private void fly(float dt) {
        shots.tick(dt, flies);
    }

    /** Goes to where they were last seen, and looks about from there. */
    private void search(Person p, Soul s, float dt) {
        if (sees(p, s.at) && standing(s.at).mood() != Standing.Mood.FINE) {
            s.seen = t;
            s.go(standing(s.at).mood() == Standing.Mood.HUNTED ? Mode.FIGHT : Mode.CATCH, t, 90);
            return;
        }
        if (Math.hypot(s.lastX - s.x, s.lastZ - s.z) > 1.5 && t - s.since < 12) {
            to(s, s.lastX, s.lastY, s.lastZ, 4, dt);
        } else {
            s.stance.doing = Doing.LOOK_OUT;
            s.turn(s.yaw + Math.sin(t * 0.9 + p.id.hashCode()) * 0.5, dt * 1.2);
        }
        if (s.until < t) {
            s.go(Mode.BACK, t, 120);
        }
    }

    // ------------------------------------------------------------------ errands

    /** Finds somebody who does one of some trades, isn't busy, and is the nearest to a place; null if there is nobody. */
    Person hire(double x, double y, double z, List<String> roles, double within) {
        Person best = null;
        double least = within;
        for (Person p : people) {
            if (!roles.contains(p.role) || p.off() || p.talk != null || !Double.isNaN(p.died)) {
                continue;
            }
            place(p);
            double d = Math.hypot(p.x - x, p.z - z);
            if (d < least && ashore(p)) {
                least = d;
                best = p;
            }
        }
        return best;
    }

    void send(Person p, Soul.Errand e) {
        leave(p, Mode.WORK, null, 1e9).errand = e;
    }

    // ------------------------------------------------------------------ keeping

    /** What has happened, for a save. Whoever is only on their way back is as good as there. */
    public void write(DataOutput out) throws IOException {
        out.writeInt(-SAVED); // older worlds begin with how many standings there are
        out.writeInt(standings.size());
        for (Map.Entry<String, Standing> e : standings.entrySet()) {
            out.writeUTF(e.getKey());
            e.getValue().write(out);
        }
        List<Person> changed = people.stream().filter(p -> !Double.isNaN(p.died) || p.before > 0 || p.pockets != null || p.flesh != null || p.health < p.tough() || p.lacks != null || p.hooks.size() != p.look.hooks.size()).toList();
        out.writeInt(changed.size());
        for (Person p : changed) {
            out.writeUTF(p.id);
            out.writeInt(p.before);
            out.writeFloat(p.health);
            out.writeUTF(p.lacks == null ? "" : p.lacks.name());
            out.writeBoolean(p.pockets != null);
            if (p.pockets != null) {
                p.pockets.write(out);
            }
            out.writeInt(p.hooks.size());
            for (Item i : p.hooks) {
                i.write(out);
            }
            out.writeDouble(p.died);
            if (!Double.isNaN(p.died)) {
                out.writeDouble(p.soul == null ? 0 : p.soul.x);
                out.writeDouble(p.soul == null ? -99999 : p.soul.y);
                out.writeDouble(p.soul == null ? 0 : p.soul.z);
                out.writeDouble(p.soul == null ? 0 : p.soul.yaw);
            }
            out.writeBoolean(p.flesh != null);
            if (p.flesh != null) {
                out.writeDouble(p.cutAt);
                out.writeDouble(p.bledAt);
                p.flesh.write(out);
            }
        }
        piles.write(out);
        List<Map.Entry<String, Standing>> grim = standings.entrySet().stream().filter(e -> e.getValue().slain > 0).toList();
        out.writeInt(grim.size());
        for (Map.Entry<String, Standing> e : grim) {
            out.writeUTF(e.getKey());
            out.writeInt(e.getValue().slain);
        }
    }

    /** How it is written: 2 has what was done to people's bodies as well. */
    private static final int SAVED = 3;

    public void read(DataInput in) throws IOException {
        int first = in.readInt();
        int saved = first < 0 ? -first : 1;
        if (saved > SAVED) {
            throw new IOException("People of a newer kind");
        }
        for (int n = first < 0 ? in.readInt() : first; n > 0; n--) {
            standings.put(in.readUTF(), Standing.read(in));
        }
        Map<String, Person> by = new HashMap<>();
        people.forEach(p -> by.put(p.id, p));
        for (int n = in.readInt(); n > 0; n--) {
            Person p = by.get(in.readUTF());
            int before = in.readInt();
            float health = in.readFloat();
            String lacks = in.readUTF();
            Bag pockets = in.readBoolean() ? Pockets.empty(p == null ? -1 : p.delver()) : null;
            if (pockets != null) {
                pockets.read(in);
            }
            List<Item> hooks = new ArrayList<>();
            for (int k = in.readInt(); k > 0; k--) {
                Item i = Item.read(in);
                if (i != null) {
                    hooks.add(i);
                }
            }
            double died = in.readDouble();
            double[] at = Double.isNaN(died) ? null : new double[]{in.readDouble(), in.readDouble(), in.readDouble(), in.readDouble()};
            boolean cut = saved > 1 && in.readBoolean();
            double cutAt = cut ? in.readDouble() : -999;
            double bledAt = cut ? in.readDouble() : -999;
            Flesh flesh = cut ? Flesh.read(in) : null;
            if (p == null) {
                continue; // nobody like that any more
            }
            p.before = before;
            if (before > 0) {
                p.colours = Looks.another(p.look, p.figure, p.id.hashCode() + before * 7);
            }
            p.health = health;
            p.pockets = pockets;
            p.flesh = flesh;
            p.cutAt = cutAt;
            p.bledAt = bledAt;
            p.hooks = hooks;
            for (Held h : Held.values()) {
                p.lacks = h.name().equals(lacks) ? h : p.lacks;
            }
            if (at != null) {
                p.died = died;
                p.soul = new Soul();
                p.soul.put(at[0], at[1], at[2], at[3]);
                p.soul.mode = Mode.DEAD;
                p.soul.falls = -9;
                p.soul.until = Double.POSITIVE_INFINITY;
                off.add(p);
            }
        }
        piles.read(in);
        for (int n = saved > 2 ? in.readInt() : 0; n > 0; n--) {
            Standing s = standings.get(in.readUTF());
            int slain = in.readInt();
            if (s != null) {
                s.slain = slain;
            }
        }
    }

    /** All that lies piled up in the town. */
    public List<Heap> heaps() {
        List<Heap> out = new ArrayList<>();
        for (Stock s : piles.all()) {
            out.add(new Heap(this, s));
        }
        return Collections.unmodifiableList(out);
    }
}
