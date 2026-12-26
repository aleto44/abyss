package com.example.abyss.play;

import com.example.abyss.entity.Body;
import com.example.abyss.item.Bag;
import com.example.abyss.item.Belongings;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Loose;
import com.example.abyss.item.Numbers;
import com.example.abyss.life.Doors;
import com.example.abyss.life.Folk;
import com.example.abyss.life.Folk.Crime;
import com.example.abyss.life.Heap;
import com.example.abyss.life.Life;
import com.example.abyss.life.Person;
import com.example.abyss.life.Senses;
import com.example.abyss.life.Standing;
import com.example.abyss.life.Things;
import com.example.abyss.life.Visitor;
import com.example.abyss.world.edit.Habit;
import com.example.abyss.world.gen.island.Buildings;
import com.example.abyss.world.gen.island.Buildings.Store;
import com.example.abyss.world.gen.island.TownMap;
import com.example.abyss.world.gen.island.TownMap.Building;
import com.example.abyss.world.gen.island.TownMap.Fixture;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A player and the town: its chests and piles, what lies on its tables, its people to talk to, trade with, rob and fight, and what
 * they make of that. What the people themselves do is {@link Folk}'s. What was opened, taken and sold is saved with the world; all
 * else is worked out of where it stands. Main thread only.
 */
public final class Town implements Visitor {

    /** Seconds until somebody has filled up what was taken out of a chest, and until a table is laid again. */
    private static final double FILLED = 3 * Habit.DAY;
    private static final double LAID = Habit.DAY;
    private static final int CELL = 16;
    /** How far what lies on tables is seen. */
    private static final double SHOWN = 34;
    /** Seconds on the ground. */
    private static final float DOWN = 3.5f;

    /** Something on a table. */
    record Laid(Fixture on, int nr, Item item, double x, double y, double z, float yaw) {
    }

    /** A thing with something in it that somebody has been at. */
    private static final class Touched {
        /** What is in it now, or null while it is as it was. */
        Bag bag;
        /** Which of the things on it are gone. */
        int gone;
        double since;
        /** How often it has been filled again. */
        int again;
    }

    /** What is being said, and what one can say to it. */
    static final class Talk {
        final Person who;
        final boolean arrest;
        String says = "";
        final List<Choice> choices = new ArrayList<>();
        double since;

        Talk(Person who, boolean arrest) {
            this.who = who;
            this.arrest = arrest;
        }
    }

    record Choice(String label, Runnable act) {
    }

    final Play play;
    public final Folk folk;
    final TownMap map;
    private final long seed;
    private final Dealers dealers;
    private final Map<Long, List<Fixture>> cells = new HashMap<>();
    private final Map<Long, Touched> touched = new HashMap<>();
    /** What of their shelves people have sold today: by who, the day and one bit each. */
    private final Map<String, long[]> sold = new HashMap<>();
    private final List<Heap> heaps;
    private List<Fixture> near = List.of();
    private final List<Laid> laid = new ArrayList<>();
    Talk talk;
    /** What they are doing in a row, for the dice. */
    private int turn;
    private int ticks = 6; // the first look round comes a little after the people
    private float down;
    private float unhurt = 99;
    /** How far they are from being knocked out: at {@link Numbers#HEALTH}. */
    private float beaten;
    /** For how long they lie there, and whether it was somebody from below: then they wake where they fell, with what that one has left them. */
    private float lies = DOWN;
    private boolean below;
    /** When the guard who has them asked. */
    private double asked;

    Town(Play play, Folk folk, long seed) {
        this.play = play;
        this.folk = folk;
        this.seed = seed;
        dealers = new Dealers(this);
        map = folk.map();
        heaps = folk.heaps();
        for (Fixture f : map.fixtures) {
            cells.computeIfAbsent(cell(f.x(), f.z()), k -> new ArrayList<>()).add(f);
        }
        folk.welcome(this);
        folk.doors.ear = (s, x, y, z, loud) -> play.heard(s, x, y, z, loud, 0.94f + 0.12f * (float) Math.random());
        play.powers.keepOff(folk::keeps);
        folk.mending(new Folk.Mending() {
            @Override
            public void mended(int x, int y, int z) {
                play.powers.changed(x, y, z);
            }

            @Override
            public boolean occupied(int x, int y, int z) {
                return play.player.intersectsBlock(x, y, z) || play.fills(x, y, z);
            }
        });
        folk.splat = (x, y, z, speed) -> Condition.splat(play, x, y, z, speed);
        folk.litter = new Folk.Litter() {
            @Override
            public void drop(Item i, double x, double y, double z) {
                play.lying.drop(i, x, y, z, (float) (x * 7 % 6), 0, 0.5f, 0, play.air.age());
            }

            @Override
            public void sticks(com.example.abyss.life.Shots.Shot s, double x, double y, double z) {
                play.aiming.lands(s, x, y, z);
            }
        };
        folk.heard((what, x, y, z) -> play.aiming.heard(what, x, y, z));
    }

    private static long cell(double x, double z) {
        return (long) Math.floor(x / CELL) << 32 ^ (long) Math.floor(z / CELL) & 0xFFFFFFFFL;
    }

    List<Heap> heaps() {
        return heaps;
    }

    long seed() {
        return seed;
    }

    /** For what somebody says next. */
    int dice() {
        return turn++;
    }

    long day() {
        return com.example.abyss.world.air.Day.dayOf(play.air.now() - com.example.abyss.world.air.Day.SUNRISE * com.example.abyss.world.air.Day.HOUR); // shelves are filled at sunrise
    }

    boolean sold(String whose, int nr) {
        long[] s = sold.get(whose);
        return s != null && s[0] == day() && (s[1] >> nr & 1) != 0;
    }

    void sells(String whose, int nr) {
        long[] s = sold.get(whose);
        if (s == null || s[0] != day()) {
            sold.put(whose, s = new long[]{day(), 0});
        }
        s[1] |= 1L << nr;
    }

    // ------------------------------------------------------------------ who they are to the town

    @Override
    public String id() {
        return "player";
    }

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
    public double yaw() {
        return Math.toRadians(play.player.yaw);
    }

    @Override
    public float might() {
        Belongings own = play.own;
        float m = 0;
        for (Kind k : own.worn()) {
            m += own.growth(k, play.air.age()) * (Numbers.MIGHT_GROWN + (k.rarity.ordinal() > 1 ? Numbers.MIGHT_RARE : 0));
        }
        for (Item i : own.hooks) {
            m += might(i);
        }
        Standing s = standing();
        return m + (own.hand == null ? 0 : might(own.hand)) + s.guards() * Numbers.MIGHT_GUARD + s.killed() * 2;
    }

    private static float might(Item i) {
        return i.kind().sort == Kind.Sort.UTILITY ? Numbers.MIGHT_UTILITY : Math.max(0, Numbers.harm(i.kind()) - 20) * 0.4f;
    }

    @Override
    public double lid(double x, double y, double z, double dx, double dy, double dz, double far) {
        return play.arts.handy.lid(x, y, z, dx, dy, dz, far);
    }

    @Override
    public boolean disguised() {
        return play.arts.handy.disguised();
    }

    @Override
    public boolean hidden() {
        return play.hidden();
    }

    @Override
    public double[] stead() {
        return play.grown.stead();
    }

    @Override
    public void unmasked(Person by) {
        play.grown.unmasked();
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
    public float steps() {
        com.example.abyss.life.Armor worn = com.example.abyss.life.Armor.of(play.own.clothed(Kind.Part.BODY));
        return quiet() ? 0 : Senses.steps(Math.hypot(play.player.vx, play.player.vz), play.player.soft) * (worn == null ? 1 : worn.heard(play.player.running, play.player.soft));
    }

    @Override
    public double height() {
        return play.player.height;
    }

    @Override
    public boolean untouchable() {
        return play.player.untouchable();
    }

    @Override
    public boolean armed() {
        Item i = play.own.hand;
        return i != null && Numbers.harm(i.kind()) >= 17;
    }

    @Override
    public boolean down() {
        return down > 0 || play.body.away();
    }

    /** Whether they lie knocked out. */
    boolean knockedOut() {
        return down > 0;
    }

    private Condition.Place relic;

    /** The town's blood relic. */
    Condition.Place relic() {
        if (relic == null) {
            double[] at = map.relic();
            relic = new Condition.Place("The town", at[0], at[1], at[2], (float) at[3]);
        }
        return relic;
    }

    /** For checks: how high the ground is that somebody could stand on there; the island; who fits the helmets; and what is being called out. */
    public double ground(double x, double y, double z) {
        return folk.ground(x, y, z);
    }

    public TownMap map() {
        return map;
    }

    public Person fitter() {
        return com.example.abyss.life.Fitter.who(folk);
    }

    public List<String> spoken() {
        return folk.said().stream().map(s -> s.who().role() + ": " + s.what()).toList();
    }

    /** Somebody else is there now, whom nobody knows. They come to in the delvers' house. */
    void another() {
        leave();
        folk.forget(this);
        down = 0;
        beaten = 0;
        double[] at = map.start();
        if (at != null) {
            play.player.teleport(at[0], at[1] + 0.05, at[2]);
            play.player.yaw = (float) Math.toDegrees(at[3]);
            play.player.pitch = -4;
            play.player.flying = false;
            play.player.noclip = false;
        }
    }

    /** The town has nothing against them and isn't afraid of them ({@code /calm}). How many came for those who are dead. */
    public int calm() {
        leave();
        return folk.peace(this);
    }

    /** They give the town's relic a drop of blood: from now on it makes them again. */
    void bleeds() {
        play.fate.bleeds();
        play.drop.falls();
    }

    /** Whether they are among the houses of the town or the port, and nobody there is after them. */
    boolean restful() {
        if (standing().mood().ordinal() > Standing.Mood.OWES.ordinal()) {
            return false;
        }
        for (Building b : map.buildings) {
            if (!b.kind().rough() && x() > b.x() - 9 && x() < b.x() + b.width() + 9 && z() > b.z() - 9 && z() < b.z() + b.depth() + 9 && Math.abs(y() - b.y()) < 26) {
                return true;
            }
        }
        return false;
    }

    /** The house they are in, or right by, or null. */
    Building inside() {
        for (Building b : map.buildings) {
            if (!b.kind().rough() && x() > b.x() && x() < b.x() + b.width() && z() > b.z() && z() < b.z() + b.depth() && y() > b.y() - 3 && y() < b.y() + 24) {
                return b;
            }
        }
        return null;
    }

    /** Whether something is between the houses, or near them: only the town builds there. */
    boolean kept(com.example.abyss.build.Work w) {
        var c = w.cubes();
        for (int i = 0; i < c.size(); i += 7) {
            double x = com.example.abyss.build.Cubes.x(c.at.get(i)) / 4.0;
            double y = com.example.abyss.build.Cubes.y(c.at.get(i)) / 4.0;
            double z = com.example.abyss.build.Cubes.z(c.at.get(i)) / 4.0;
            for (Building b : map.buildings) {
                if (x > b.x() - 9 && x < b.x() + b.width() + 9 && z > b.z() - 9 && z < b.z() + b.depth() + 9 && Math.abs(y - b.y()) < 26) {
                    return true;
                }
            }
        }
        return false;
    }

    public Standing standing() {
        return folk.standing(this);
    }

    /** Whether people give them what they ask for, only for them to go. */
    boolean free() {
        return folk.yielding(this) && standing().mood() != Standing.Mood.FINE;
    }

    // ------------------------------------------------------------------ time

    void tick(float dt) {
        folk.tick(dt, folk.days(play.air), play.air.age());
        if (ticks++ % 12 == 0) {
            around();
        }
        if (talk != null) {
            Person p = talk.who;
            double away = Math.hypot(p.x() - x(), p.z() - z());
            if (p.dead() || away > p.hears() || p.busy() && !talk.arrest) {
                if (talk.arrest && !p.dead()) {
                    refuse(); // walking off is an answer too
                }
                leave();
            } else if (talk.arrest && play.air.age() - asked > 14) {
                taken();
            }
        }
        unhurt += dt;
        if (unhurt > 10) {
            beaten = Math.max(0, beaten - dt * 0.4f);
        }
        if (down > 0) {
            down -= dt;
            play.player.vx = 0;
            play.player.vz = 0;
            if (down <= 0) {
                wake();
            }
        }
        if (play.spread != null && play.spread.whose instanceof Person p && play.spread.of == Spread.Of.PERSON && !p.dead() && !p.yields()) {
            play.close(); // they have thought better of it
        }
    }

    /** Looks what stands near, and lays the tables. */
    private void around() {
        List<Fixture> found = new ArrayList<>();
        int cx = (int) Math.floor(x() / CELL);
        int cz = (int) Math.floor(z() / CELL);
        int r = (int) Math.ceil(SHOWN / CELL);
        for (int i = -r; i <= r; i++) {
            for (int j = -r; j <= r; j++) {
                for (Fixture f : cells.getOrDefault(cell((cx + i) * CELL + 1, (cz + j) * CELL + 1), List.of())) {
                    if (Math.abs(f.y0() - y()) < 14 && Math.hypot(f.x() - x(), f.z() - z()) < SHOWN) {
                        found.add(f);
                    }
                }
            }
        }
        near = found;
        laid.clear();
        for (Fixture f : near) {
            if (f.what() == Store.TABLE) {
                lay(f);
            }
        }
        touched.values().removeIf(t -> {
            if (t.bag != null || t.gone != 0) {
                if (play.air.age() - t.since > (t.bag != null ? FILLED : LAID)) {
                    t.bag = null;
                    t.gone = 0;
                    t.again++;
                }
            }
            return false;
        });
    }

    /** Puts what lies on a table where there is room on it. */
    private void lay(Fixture f) {
        Touched t = touched.get(f.key());
        List<Item> items = Fill.on(seed, f, t == null ? 0 : t.again);
        boolean along = f.x1() - f.x0() >= f.z1() - f.z0();
        double from = along ? f.x0() : f.z0();
        double to = along ? f.x1() : f.z1();
        double mid = along ? f.z() : f.x();
        for (int i = 0; i < items.size(); i++) {
            if (t != null && (t.gone >> i & 1) != 0) {
                continue;
            }
            int salt = (int) (f.key() >>> 7) * 31 + i * 17;
            for (int k = 0; k < 4; k++) {
                double u = from + (to - from) * ((i + 0.5 + k * 0.3 + (salt & 7) * 0.02) / items.size() % 0.92 + 0.04);
                double v = mid + ((salt >> 3 & 7) - 3.5) * 0.035;
                double x = along ? u : v;
                double z = along ? v : u;
                double y = f.y1();
                if (!Body.overlapsSolid(play.world, x - 0.1, y + 0.03, z - 0.1, x + 0.1, y + 0.2, z + 0.1) && Body.overlapsSolid(play.world, x - 0.03, y - 0.1, z - 0.03, x + 0.03, y - 0.02, z + 0.03)) {
                    laid.add(new Laid(f, i, items.get(i), x, y, z, (salt >> 6 & 31) * 0.2f));
                    break;
                }
            }
        }
    }

    List<Laid> laid() {
        return laid;
    }

    // ------------------------------------------------------------------ looking

    /** What of the town they look at, if no small thing is nearer; null for nothing. */
    Aim look(double x, double y, double z, float dx, float dy, float dz, double free) {
        Aim best = null;
        double least = Math.min(Play.REACH, free) + 0.4;
        for (Laid l : laid) {
            double[] s = Things.size(l.item.kind());
            if (Play.sees(x, y, z, dx, dy, dz, l.x, l.y + s[1] / 2, l.z, Math.max(s[0], s[1]) / 2, free) > 0) {
                return new Aim(Aim.What.LAID, l, play.title(l.item), "take it (" + Fill.owner(l.on.in()) + "'s)");
            }
        }
        for (Person p : folk.near()) {
            if (p.y() < -90000) {
                continue;
            }
            boolean dead = p.dead();
            double r = dead ? 0.75 : p.wide();
            double t = box(x - p.x(), y - p.y(), z - p.z(), dx, dy, dz, -r, 0, -r, r, dead ? 0.6 : p.tall(), r);
            if (t < least) {
                least = t;
                best = new Aim(Aim.What.PERSON, p, dead ? "What is left of " + p.called() : p.called(),
                        dead ? play.shrouds.holds(play.shrouds.of(p)) ? Play.TEAR : "search them" : p.yields() ? "go through their pockets" : p.busy() ? null : "talk");
            }
        }
        for (Fixture f : near) {
            if (f.what() == Store.TABLE || Math.abs(f.x() - x) > 6 || Math.abs(f.z() - z) > 6) {
                continue;
            }
            double t = box(x, y, z, dx, dy, dz, f.x0(), f.y0(), f.z0(), f.x1(), f.y1(), f.z1());
            if (t < least && stands(f)) {
                least = t;
                best = new Aim(Aim.What.HOLDER, f, Fill.name(f) + " (" + Fill.owner(f.in()) + ")", "look inside");
            }
        }
        Doors.Door door = folk.doors.seen(x, y, z, dx, dy, dz, least, false);
        if (door != null) {
            least = door.meets(x, y, z, dx, dy, dz);
            best = aim(door, x, z);
        }
        if (!play.fate.hard() && !play.fate.linked()) {
            Condition.Place r = relic();
            double t = box(x - r.x(), y - r.y(), z - r.z(), dx, dy, dz, -0.55, 0, -0.55, 0.55, 1.9, 0.55);
            if (t < least) {
                least = t;
                best = new Aim(Aim.What.RELIC, r, "The blood relic", "give it a drop of your blood");
            }
        }
        double bag = play.opening.looks(x, y, z, dx, dy, dz);
        if (bag < least) {
            least = bag;
            best = new Aim(Aim.What.BAG, play.opening, "Your bag", "take it");
        }
        Building home = home();
        if (home != null) {
            double[] at = home.at(Buildings.LEDGER[0], Buildings.LEDGER[1]);
            double y0 = home.y() + Buildings.LEDGER[2] / 4;
            double t = box(x, y, z, dx, dy, dz, at[0] - 0.7, y0 - 0.1, at[1] - 0.7, at[0] + 0.7, y0 + 0.35, at[1] + 0.7);
            if (t < least) {
                least = t;
                best = new Aim(Aim.What.LEDGER, home, "The delvers' ledger", "write in it, and copy from it");
            }
        }
        for (Heap h : heaps) {
            if (!h.near(x, z, 7) || Math.abs(h.y() - y) > 5 || h.left() == 0) {
                continue;
            }
            float[] s = h.size();
            double cos = Math.cos(h.yaw());
            double sin = Math.sin(h.yaw());
            double ox = x - h.x();
            double oz = z - h.z();
            double t = box(ox * cos + oz * sin, y - h.y(), -ox * sin + oz * cos, (float) (dx * cos + dz * sin), dy, (float) (-dx * sin + dz * cos), -s[0] / 2, 0, -s[1] / 2, s[0] / 2, s[2], s[1] / 2);
            if (t < least) {
                least = t;
                best = new Aim(Aim.What.HEAP, h, h.name(), "take one (the town's)");
            }
        }
        if (best == null) {
            // Through an open one, at nothing else.
            door = folk.doors.seen(x, y, z, dx, dy, dz, least, true);
            best = door == null ? null : aim(door, x, z);
        }
        return best;
    }

    /** Whether a door is locked to them where they stand: from within it opens like any other. */
    private boolean locked(Doors.Door d, double x, double z) {
        return d.where().locked() && !d.open() && d.outside(x, z);
    }

    private boolean hasKey() {
        return play.own.all().stream().anyMatch(i -> i.kind() == Kind.KEY);
    }

    /** They open a door or shut it, if it isn't locked or they have the key. */
    void door(Doors.Door d) {
        if (locked(d, x(), z()) && !hasKey()) {
            double[] l = d.leaf();
            if (l != null) {
                play.heard(com.example.abyss.sound.Sound.DOOR_SHUTS, l[0], l[1] + 1.2, l[2], 0.5f, 1.5f);
            }
            play.say("Locked. The leader's servants have the key.");
            return;
        }
        d.push();
    }

    private Aim aim(Doors.Door d, double x, double z) {
        if (locked(d, x, z)) {
            return new Aim(Aim.What.DOOR, d, "Iron-bound door", hasKey() ? "unlock it" : "try it");
        }
        return new Aim(Aim.What.DOOR, d, "Door", d.open() ? "close it" : "open it");
    }

    /** How far along a look a door is that is in the way, or {@code free} if none is nearer. */
    double free(double x, double y, double z, double dx, double dy, double dz, double free) {
        Doors.Door d = folk.doors.seen(x, y, z, dx, dy, dz, free, false);
        return d == null ? free : d.meets(x, y, z, dx, dy, dz);
    }

    /** How far along a look a box begins, or far away if it isn't hit. */
    static double box(double x, double y, double z, float dx, float dy, float dz, double x0, double y0, double z0, double x1, double y1, double z1) {
        double from = 0;
        double to = 99;
        double[] o = {x, y, z};
        float[] d = {dx, dy, dz};
        double[] a = {x0, y0, z0};
        double[] b = {x1, y1, z1};
        for (int k = 0; k < 3; k++) {
            if (Math.abs(d[k]) < 1e-6) {
                if (o[k] < a[k] || o[k] > b[k]) {
                    return 99;
                }
                continue;
            }
            double p = (a[k] - o[k]) / d[k];
            double q = (b[k] - o[k]) / d[k];
            from = Math.max(from, Math.min(p, q));
            to = Math.min(to, Math.max(p, q));
        }
        return from <= to ? from : 99;
    }

    private boolean stands(Fixture f) {
        return Body.overlapsSolid(play.world, f.x0() + 0.02, f.y0() + 0.02, f.z0() + 0.02, f.x1() - 0.02, f.y1() - 0.02, f.z1() - 0.02);
    }

    // ------------------------------------------------------------------ taking

    /** They took something that wasn't theirs. */
    private void theft(Item i, double x, double y, double z, Person victim) {
        folk.crime(this, Crime.THEFT, Numbers.worth(i.kind()) * i.count(), x, y, z, victim);
    }

    void take(Laid l) {
        if (!play.room(l.item)) {
            return;
        }
        Touched t = touched.computeIfAbsent(l.on.key(), k -> new Touched());
        t.gone |= 1 << l.nr;
        t.since = play.air.age();
        laid.remove(l);
        play.own.take(l.item);
        theft(l.item, l.x, l.y, l.z, null);
    }

    /** They picked something up that somebody let fall. */
    void took(Loose l) {
        theft(l.item, l.x, l.y, l.z, null);
    }

    /** Somebody comes to be practised on, right before them; false if nobody can. */
    boolean spars(double x, double y, double z, boolean fights, boolean plated, boolean able, boolean joins, Kind with) {
        return folk.spar(this, x, y, z, fights, plated, able, joins, with) != null;
    }

    Person sparring() {
        return folk.sparring();
    }

    void rests() {
        folk.rests();
    }

    /** Whom a blade's line meets, and where. */
    record Met(Person who, com.example.abyss.life.Touch.Spot spot) {
    }

    Met touch(double x, double y, double z, float dx, float dy, float dz, float free, java.util.Collection<Object> met) {
        Met best = null;
        for (Person p : folk.near()) {
            double r = free + 1.2;
            if (met.contains(p) || Math.abs(p.x() - x) > r || Math.abs(p.z() - z) > r || Math.abs(p.y() + 0.9 - y) > r + 0.6) {
                continue;
            }
            com.example.abyss.life.Touch.Spot s = folk.touch(p, x, y, z, dx, dy, dz, free);
            if (s != null) {
                free = s.far();
                best = new Met(p, s);
            }
        }
        // Doors and what stands about are in the way.
        return best == null || free(x, y, z, dx, dy, dz, free) < best.spot.far() - 0.05 ? null : best;
    }

    /** What a blow meets that somebody holds: whose it is, and how far along the line. */
    record Clash(Person who, double far) {
    }

    /** The first weapon in somebody's hand along a line, or null. */
    Clash clash(double x, double y, double z, float dx, float dy, float dz, double free, double wide) {
        return clash(x, y, z, dx, dy, dz, free, wide, 0.4);
    }

    /** @param from how near it doesn't count */
    Clash clash(double x, double y, double z, float dx, float dy, float dz, double free, double wide, double from) {
        Clash best = null;
        for (Person p : folk.near()) {
            if (Math.abs(p.x() - x) > free + 1.5 || Math.abs(p.z() - z) > free + 1.5) {
                continue;
            }
            double t = com.example.abyss.life.Steel.meets(folk.steel(p), x, y, z, dx, dy, dz, free, wide * (folk.wards(p) ? 2.4 : 1));
            if (t > from && t < free) {
                free = t;
                best = new Clash(p, t);
            }
        }
        return best;
    }

    /** They push somebody, that way and so hard; how much of it comes back to them, in blocks a second. */
    float shoves(Person p, float dx, float dz, float how) {
        if (talk != null && talk.who == p) {
            leave();
        }
        play.opening.hits(p);
        return folk.shoves(this, p, dx, dz, how);
    }

    /** A blow met what somebody holds. */
    void parried(Person p, float px, float pz, boolean heavy) {
        if (talk != null && talk.who == p) {
            leave();
        }
        play.opening.hits(p);
        folk.parried(this, p, px, pz, heavy);
    }

    @Override
    public double[] steel() {
        return play.steel();
    }

    @Override
    public void stopped(double x, double y, double z, boolean heavy, Person by) {
        play.blade.stopped(x, y, z, heavy);
    }

    @Override
    public boolean parted(double x, double y, double z, Person by) {
        return play.arts.parted(x, y, z);
    }

    @Override
    public boolean wards() {
        return play.blade.swing().wards();
    }

    @Override
    public void shoved(double dx, double dz, float how, Person by) {
        if (down() || untouchable()) {
            return;
        }
        play.grown.touched(by == null ? x() - dx : by.x(), by == null ? z() - dz : by.z());
        if (play.grown.stone()) {
            return;
        }
        com.example.abyss.life.Armor worn = com.example.abyss.life.Armor.of(play.own.clothed(Kind.Part.BODY));
        how *= worn == null ? 1 : worn.pushed();
        if (play.player.soft) {
            how *= 0.7f; // low down one isn't so easily moved
        }
        // Off their feet for a moment: on them they would stand after half a step.
        play.player.vx += (float) dx * 7 * how;
        play.player.vz += (float) dz * 7 * how;
        play.player.vy = Math.max(play.player.vy, 2.8f * how);
        play.blade.pushed();
        play.heard(com.example.abyss.sound.Sound.HIT_FLESH, x(), y() + 1.2, z(), 0.7f, 0.8f);
    }

    @Override
    public void unlit(Person by) {
        play.glow.struck(x() - by.x(), z() - by.z());
    }

    @Override
    public boolean strikes() {
        return play.blade.swing().coming() && play.blade.swing().aimed();
    }

    /** A blade meets somebody. */
    void cut(Met m, com.example.abyss.life.Cut c) {
        if (talk != null && talk.who == m.who) {
            leave();
        }
        if (!m.who.dead()) {
            play.opening.hits(m.who);
        }
        folk.cut(this, m.who, c);
    }

    void take(Heap h) {
        Item i = new Item(h.kind(), 1, "the town");
        if (play.room(i) && h.take(false) != null) {
            play.own.take(i);
            theft(i, h.x(), h.y(), h.z(), null);
        }
    }

    /** What is in something; from the first time anything is taken out or put in it is remembered. */
    Bag in(Fixture f) {
        Touched t = touched.get(f.key());
        if (t != null && t.bag != null) {
            return t.bag;
        }
        Bag b = Fill.bag(f);
        for (Item i : Fill.of(seed, f, t == null ? 0 : t.again)) {
            if (t == null || !i.kind().artifact()) {
                b.put(i); // an artifact doesn't come again
            }
        }
        return b;
    }

    void open(Fixture f) {
        play.lay(play.open(Spread.Of.HOLDER, "", f));
    }

    /** Lays out what is in what they have open, and their own bag beside it. */
    void relay(Spread s) {
        switch (s.of) {
            case HOLDER -> beside(s, in((Fixture) s.whose), Fill.name((Fixture) s.whose));
            case PERSON -> {
                Person p = (Person) s.whose;
                double v = beside(s, folk.pockets(p), p.delver() >= 0 ? "Bag" : "Pockets");
                double u = s.panels.getFirst().u() - 3.2;
                s.spot(new Spread.Spot(Spread.Beside.HANDS, 0, false, u, v, 2.6, 3.4), folk.held(p));
                for (int k = 0; k < p.hooks().size(); k++) {
                    s.spot(new Spread.Spot(Spread.Beside.HOOK, k, false, u + k % 2 * 1.4, v + 3.8 + k / 2 * 4, 1.2, 3.8), p.hooks().get(k));
                }
                double down = v;
                for (Kind.Part at : Kind.Part.values()) {
                    if (p.worn(at) != null) {
                        s.spot(new Spread.Spot(at == Kind.Part.HEAD ? Spread.Beside.HEAD : Spread.Beside.BODY, 0, false, u - 3.4, down, 2.6, 2.8), p.worn(at));
                        down += 3.6;
                    }
                }
            }
            case SHOP -> ((Shop) s.whose).lay(s);
            default -> {
            }
        }
    }

    /** @return how far up the grids begin */
    private double beside(Spread s, Bag theirs, String title) {
        double v = -Math.max(theirs.high, play.own.bag.high) / 2.0;
        s.grid(theirs, false, title, -Spread.BESIDE - theirs.wide, v);
        if (theirs.purse() != null) {
            s.spot(new Spread.Spot(Spread.Beside.PURSE, 0, false, -Spread.BESIDE - theirs.wide, v + theirs.rows() + 0.35, 2.4, 0.9), theirs.purse());
        }
        play.mine(Spread.BESIDE, v);
        play.gear(Spread.BESIDE + play.own.bag.wide + 0.8, v);
        return v;
    }

    /** Takes so many of something out of what they have open, or off somebody. Null if it is gone. */
    Item takes(Spread s, Item i, int n) {
        if (s.whose instanceof Fixture f) {
            Bag b = in(f);
            Item out = b.split(i, n);
            if (out != null) {
                keeps(s, b);
            }
            return out;
        }
        Person p = (Person) s.whose;
        Item held = folk.held(p);
        Item out = p.hooks().remove(i) ? i : folk.pockets(p).split(i, n);
        if (out == null && held != null && held.equals(i) && folk.takeHeld(p) != null) {
            out = i;
        }
        for (Kind.Part at : Kind.Part.values()) {
            if (out == null && i.equals(p.worn(at))) {
                out = p.strips(at);
            }
        }
        // What a dead delver had is nobody's, down there; what somebody was made to hand over is still theirs.
        return out == null ? null : p.dead() && p.delver() >= 0 && !p.islander() ? out.of("") : out.of(p.role());
    }

    /** Puts something back that was only lifted out of what they have open, at best where it was. False if it can't go back. */
    boolean returns(Spread s, Item i, Bag.Place place) {
        if (!(s.whose instanceof Fixture f)) {
            return false;
        }
        Bag b = in(f);
        boolean done = place != null && b.add(i, place.x(), place.y(), place.turned()) || b.add(i);
        if (done) {
            keeps(s, b);
        }
        return done;
    }

    /** Something that was somebody else's stays with them now. */
    void theft(Spread s, Item i) {
        if (s.whose instanceof Fixture f) {
            if (i.stolen()) {
                theft(i, f.x(), f.y0(), f.z(), null);
            }
        } else if (s.whose instanceof Person p && (p.islander() || !p.dead())) {
            theft(i, p.x(), p.y(), p.z(), null);
        }
    }

    /** From now on it is remembered what is in what they have open. */
    void keeps(Spread s, Bag b) {
        Touched t = touched.computeIfAbsent(((Fixture) s.whose).key(), k -> new Touched());
        t.bag = b;
        t.since = play.air.age();
    }

    /** Something of the town may have been broken at a block: what was in it falls out. */
    void changed(int x, int y, int z) {
        folk.changed(x, y, z);
        for (Fixture f : near) {
            if (f.x1() <= x || f.x0() >= x + 1 || f.y1() <= y || f.y0() >= y + 1 || f.z1() <= z || f.z0() >= z + 1 || stands(f)) {
                continue;
            }
            Touched t = touched.computeIfAbsent(f.key(), k -> new Touched());
            if (f.what() == Store.TABLE) {
                for (Laid l : List.copyOf(laid)) {
                    if (l.on == f) {
                        play.lying.drop(l.item, l.x, l.y, l.z, l.yaw, 0, 0, 0, play.air.age());
                        t.gone |= 1 << l.nr;
                        t.since = play.air.age();
                        laid.remove(l);
                    }
                }
            } else if (t.bag == null || !t.bag.isEmpty()) {
                List<Item> all = in(f).empty();
                t.bag = Fill.bag(f);
                t.since = play.air.age();
                for (int i = 0; i < all.size(); i++) {
                    double a = i * 2.4;
                    play.lying.drop(all.get(i), f.x() + Math.cos(a) * 0.3, f.y0() + 0.3 + i * 0.12, f.z() + Math.sin(a) * 0.3, (float) a, (float) Math.cos(a), 1.5f, (float) Math.sin(a), play.air.age());
                }
            }
        }
    }

    /** The building a block belongs to, or null. */
    Building building(int x, int y, int z) {
        for (Building b : map.buildings) {
            if (x >= b.x() && x < b.x() + b.width() && z >= b.z() && z < b.z() + b.depth() && y >= b.y() - 2 && y < b.y() + 45 && !b.kind().open) {
                return b;
            }
        }
        return null;
    }

    /** They broke something at a block. */
    void broke(int x, int y, int z) {
        Building b = building(x, y, z);
        if (b != null) {
            folk.crime(this, Crime.BREAKING, 0, x + 0.5, y, z + 0.5, null);
        }
    }

    void blast(double x, double y, double z, double radius) {
        folk.blast(this, x, y, z, radius);
        int r = (int) radius;
        for (int i = -r; i <= r; i += Math.max(1, r)) {
            for (int j = -r; j <= r; j += Math.max(1, r)) {
                if (building((int) x + i, (int) y, (int) z + j) != null) {
                    folk.crime(this, Crime.BREAKING, 60, x, y, z, null);
                    return;
                }
            }
        }
    }

    // ------------------------------------------------------------------ talking

    void meet(Person p) {
        if (p.dead() && play.torn(play.shrouds.of(p))) {
            return;
        }
        if (p.dead() || p.yields()) {
            play.lay(play.open(Spread.Of.PERSON, p.dead() ? "What " + p.name() + " had" : p.name() + " holds still", p));
            return;
        }
        if (p.busy()) {
            return;
        }
        if (p.asleep()) {
            play.say("\"" + folk.mumbles(p, turn++) + "\"");
            folk.speaks(p, 2);
            return;
        }
        play.close();
        folk.talk(p, this, true);
        Talk t = new Talk(p, false);
        t.since = play.air.age();
        talk = t;
        String own = dealers.greets(p, turn);
        if (own == null) {
            own = play.opening.greets(p);
        }
        if (own == null) {
            own = play.others.greets(p);
        }
        if (own == null) {
            own = play.keepers.greets(p);
        }
        if (own == null && !p.isChild() && p.guard() < 0 && p.y() > -60) {
            own = play.keepers.marvels(p);
        }
        says(own != null ? own : folk.greets(p, this, turn++));
        menu();
    }

    void says(String what) {
        talk.says = what;
        folk.speaks(talk.who, Math.min(6, 1.2f + what.length() * 0.045f));
    }

    void menu() {
        Talk t = talk;
        Person p = t.who;
        t.choices.clear();
        Standing s = standing();
        if (p.guard() >= 0 && s.owed() > 0) {
            settling();
            t.choices.add(new Choice("Later.", this::leave));
            return;
        }
        if (p.isChild()) {
            t.choices.add(new Choice("Go and play.", this::leave));
            return;
        }
        if (dealers.menu(t) || play.opening.menu(t) || play.others.menu(t) || play.keepers.menu(t)) {
            return;
        }
        if (Shop.trades(p)) {
            if (!free() && s.mood().ordinal() > 1 || s.killed() > 0 && !free()) {
                t.choices.add(new Choice("What have you got?", () -> says("Not for you.")));
            } else {
                boolean hall = p.role().equals("scribe");
                if (hall) {
                    t.choices.addFirst(new Choice("I've something from below. What does he pay?", () -> shop(p, true)));
                }
                t.choices.add(hall ? 1 : t.choices.size(), new Choice(hall ? "What's in the store?" : "What have you got?", () -> shop(p, false)));
            }
        }
        Item hand = play.own.hand;
        if (p.role().equals("assayer") && hand != null && !play.own.knows(hand.kind())) {
            t.choices.add(new Choice("What is this? (" + Numbers.LOOK + " coins)", () -> assay(hand)));
        }
        t.choices.add(new Choice(p.delver() >= 0 ? "What's it like, further down?" : "What do you do here?", () -> says(p.delver() >= 0 ? folk.tells(p, turn++) : folk.works(p))));
        t.choices.add(new Choice("What's new in town?", () -> says(folk.news(p, this, turn++))));
        if (p.delver() < 0) {
            t.choices.add(new Choice("What do you know about the abyss?", () -> says(folk.tells(p, turn++))));
        }
        if (armed() || folk.yielding(this)) {
            t.choices.add(new Choice("Hand over what you've got.", () -> rob(p)));
        }
        t.choices.add(new Choice("That's all.", this::leave));
    }

    /** The answers to a fine. */
    private void settling() {
        Standing s = standing();
        int worth = 0;
        for (Item i : play.own.everything()) {
            worth += i.stolen() ? Numbers.worth(i.kind()) * i.count() : 0;
        }
        int after = Math.max(0, s.owed() - worth);
        if (worth > 0) {
            talk.choices.add(new Choice("Give back what isn't yours" + (after > 0 ? " and pay " + after + " coins" : ""), () -> pay(after, true)));
        }
        talk.choices.add(new Choice("Pay the fine (" + s.owed() + " coins)", () -> pay(s.owed(), false)));
    }

    private void pay(int coins, boolean back) {
        if (play.own.bag.coins() < coins) {
            says("That isn't enough. You have " + play.own.bag.coins() + ".");
            return;
        }
        if (back) {
            giveBack();
        }
        play.own.bag.pay(coins);
        folk.settled(this);
        play.say("Settled.");
        leave();
    }

    private void giveBack() {
        for (Item i : play.own.everything()) {
            if (i.stolen()) {
                play.own.lose(i);
            }
        }
    }

    void shop(Person p, boolean selling) {
        Shop s = new Shop(p, this);
        s.selling = selling;
        play.lay(play.open(Spread.Of.SHOP, s.title(), s));
    }

    /** The leader has been given something, and eats it before their eyes. */
    void ate(Person p, Item i) {
        folk.feeds(p, i.kind());
        folk.talk(p, this, true);
        talk = new Talk(p, false);
        int had = play.dealings.eaten(i.kind());
        says(had <= 1 ? "Oh. Oh, that's new." : had < 4 ? "Mm. Again. Good." : had < 9 ? "Yes, yes. This one." : "I could eat these all day. I do.");
        menu();
    }

    /** The delvers' house; null where a town has none. */
    Building home() {
        return map.headquarters();
    }

    private double written = -1e9;

    /** Seconds since somebody last wrote in the ledger. */
    double sinceWritten() {
        return folk.time() - written;
    }

    /** They write what they know in the ledger, copy out of it what they didn't, and know that now. */
    void writes() {
        boolean gave = play.master.copy(play.book);
        boolean got = play.book.copy(play.master);
        play.book.artifacts().forEach(play.own::learn);
        written = folk.time();
        play.say(gave && got ? "You wrote down what you know, and copied what you didn't." : gave ? "You wrote down what you know. There was nothing new for you." : got ? "You copied what you didn't know."
                : "You both know the same.");
    }

    private void assay(Item i) {
        if (!play.own.bag.pay(Numbers.LOOK)) {
            says("It's " + Numbers.LOOK + " coins. I have to eat too.");
            return;
        }
        play.own.learn(i.kind());
        says("That's " + article(i.kind().label) + ". " + i.kind().does + (i.kind().works ? "" : " So they say. I've not seen one do it."));
        menu();
    }

    private static String article(String s) {
        return s.startsWith("The ") || s.endsWith("s") || s.startsWith("Half") ? s : ("AEIOU".indexOf(s.charAt(0)) >= 0 ? "an " : "a ") + s;
    }

    private void rob(Person p) {
        leave();
        if (folk.holdUp(this, p)) {
            play.lay(play.open(Spread.Of.PERSON, p.name() + " holds still", p));
        }
    }

    void leave() {
        if (talk != null) {
            folk.talk(talk.who, this, false);
            folk.falls(talk.who);
            talk = null;
        }
        if (play.spread != null && play.spread.of == Spread.Of.SHOP) {
            play.spread = null;
        }
    }

    /** They say one of the things they can. */
    void choose(int nr) {
        if (talk != null && play.spread == null && nr >= 0 && nr < talk.choices.size()) {
            talk.choices.get(nr).act.run();
        }
    }

    // ------------------------------------------------------------------ guards

    @Override
    public void caught(Person by) {
        if (down() || talk != null && talk.arrest) {
            return;
        }
        leave();
        play.close();
        talk = new Talk(by, true);
        asked = play.air.age();
        Standing s = standing();
        says(s.mood() == Standing.Mood.OWES ? "That's " + s.owed() + " coins for what you did. Or give it back." : "You're done running. " + s.owed() + " coins, or you go out of town with what you stand in.");
        settling();
        talk.choices.add(new Choice("Go with them.", this::taken));
        talk.choices.add(new Choice("Not today.", () -> {
            refuse();
            leave();
        }));
    }

    private void refuse() {
        folk.refused(this);
    }

    /** They let themselves be taken: what isn't theirs goes back, what they owe is taken off them, and out they go. */
    private void taken() {
        leave();
        strip();
        folk.settled(this);
        out();
        play.say("They walked you out of town.");
    }

    private void strip() {
        giveBack();
        Belongings own = play.own;
        int owed = standing().owed();
        int coins = Math.min(owed, own.bag.coins());
        own.bag.pay(coins);
        owed -= coins;
        // What the purse doesn't cover is taken out of the bag, the cheapest first: they'd rather not carry off an artifact and answer to the hall for it.
        List<Item> all = new ArrayList<>(own.all());
        all.removeIf(i -> i.kind() == Kind.COINS);
        all.sort(Comparator.comparingInt(i -> Numbers.worth(i.kind())));
        for (Item i : all) {
            if (owed <= 0) {
                break;
            }
            own.lose(i);
            owed -= Numbers.traderPays(i);
        }
    }

    /** To the end of the town, on the way that leads over to the port, whichever end is nearer. */
    private void out() {
        TownMap.Way w = map.portRoad;
        int n = w.x().length;
        boolean port = Math.hypot(w.x()[n - 1] - x(), w.z()[n - 1] - z()) < Math.hypot(w.x()[0] - x(), w.z()[0] - z());
        int at = Math.clamp(port ? n - 1 - 45 : 45, 0, n - 1);
        play.player.teleport(w.x()[at], w.y()[at] + 0.3, w.z()[at]);
    }

    @Override
    public boolean hurt(com.example.abyss.life.Hit h) {
        play.arts.hurtBy(h.by());
        double fromX = h.fromX();
        double fromZ = h.fromZ();
        if (down() || untouchable()) {
            return false;
        }
        if (h.with() != Kind.ARROW) {
            play.grown.touched(fromX, fromZ);
        }
        if (play.grown.stone()) {
            play.grown.rings(fromX, fromZ, h.heavy());
            return true;
        }
        com.example.abyss.life.Armor.Met met = play.body.blow(h);
        float much = h.much() * (met == null ? 1 : met.felt());
        float push = 3.2f * (met == null ? 1 : met.armor().pushed());
        double n = Math.max(0.1, Math.hypot(x() - fromX, z() - fromZ));
        play.player.vx += (float) ((x() - fromX) / n * push);
        play.player.vz += (float) ((z() - fromZ) / n * push);
        unhurt = 0;
        beaten += much;
        play.heard(com.example.abyss.sound.Sound.STRIKE, x(), y() + 1.2, z(), Math.min(1, 0.4f + much / 40), h.way().opens() ? 1.1f : 0.8f);
        if (beaten >= Numbers.HEALTH) {
            below = h.by() != null && h.by().delver() >= 0 && !h.by().islander();
            lies = below ? DOWN * 2 : DOWN;
            down = lies;
            leave();
            play.close();
            if (play.own.hand != null) {
                play.toss(play.own.hand, 0.5f);
                play.own.hand = null;
            }
        }
        return met != null && met.bounces();
    }

    /** As if nobody had touched them. For clips. */
    void unbeaten() {
        beaten = 0;
    }

    /** How badly beaten they are, against what they can take. For checks. */
    float beaten() {
        return beaten;
    }

    /** How dark it is before their eyes, from 0 to 1. */
    float dark() {
        return down <= 0 ? 0 : Math.min(1, (lies - down) * 1.6f);
    }

    private void wake() {
        down = 0;
        if (below) {
            beaten = Numbers.HEALTH * 0.5f;
            play.say("You come to where you fell.");
            return;
        }
        beaten = 0;
        strip();
        folk.settled(this);
        play.say("You wake at the edge of town. They have taken what you owed.");
        out();
    }

    /** What the town wants of them, in a line; "" for nothing. */
    String status() {
        Standing s = standing();
        if (free()) {
            return "The town is afraid of you";
        }
        return switch (s.mood()) {
            case FINE -> "";
            case OWES -> "The town wants " + s.owed() + " coins of you";
            case WANTED -> "Wanted by the town: " + s.owed() + " coins";
            case HUNTED -> "Hunted by the town";
        };
    }

    // ------------------------------------------------------------------ keeping

    void write(DataOutput out) throws IOException {
        folk.write(out);
        out.writeInt(touched.size());
        for (Map.Entry<Long, Touched> e : touched.entrySet()) {
            Touched t = e.getValue();
            out.writeLong(e.getKey());
            out.writeBoolean(t.bag != null);
            if (t.bag != null) {
                t.bag.write(out);
            }
            out.writeInt(t.gone);
            out.writeDouble(t.since);
            out.writeInt(t.again);
        }
        out.writeInt(sold.size());
        for (Map.Entry<String, long[]> e : sold.entrySet()) {
            out.writeUTF(e.getKey());
            out.writeLong(e.getValue()[0]);
            out.writeLong(e.getValue()[1]);
        }
    }

    void read(DataInput in) throws IOException {
        folk.read(in);
        Map<Long, Fixture> by = new HashMap<>();
        map.fixtures.forEach(f -> by.put(f.key(), f));
        for (int n = in.readInt(); n > 0; n--) {
            long key = in.readLong();
            Touched t = new Touched();
            if (in.readBoolean()) {
                t.bag = by.containsKey(key) ? Fill.bag(by.get(key)) : new Bag(10, 8, false);
                t.bag.read(in);
            }
            t.gone = in.readInt();
            t.since = in.readDouble();
            t.again = in.readInt();
            touched.put(key, t);
        }
        for (int n = in.readInt(); n > 0; n--) {
            sold.put(in.readUTF(), new long[]{in.readLong(), in.readLong()});
        }
    }
}
