package com.example.abyss.life;

import com.example.abyss.item.Bag;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.life.Actor.Doing;
import com.example.abyss.life.Look.Held;

import java.util.ArrayList;
import java.util.List;

/**
 * Someone of the island: how they look, and what they do when. As long as nothing happens to them that is all there is, and
 * nothing is spent on them; what does happen is in their {@link Soul} and in what is kept here ({@link Folk}).
 */
public final class Person {

    /** Says where someone is, for those who don't follow a {@link Timeline} but a machine. */
    interface Doings {
        void at(double seconds, Timeline.Moment out);
    }

    /** What they are, for whoever asks: "smith". */
    final String role;
    /** The same with a number, for one alone among those of their trade: "smith 0". */
    String id = "";
    final Look look;
    Figure figure;
    int[] colours;
    final Doings doings;
    /** Whether they wait for someone who stands in their way; those who keep time with a machine can't. */
    final boolean waits;
    /** Seconds they have been held up so far. */
    double late;
    /** Seconds they have waited where they are now, and how much of standing they are in, 0 to 1. */
    float held;
    float stopped;
    /** Whether they have a lantern for when it is dark outside, and what hangs on them then. */
    boolean lantern;
    private List<Item> lit;
    /** Whether they sleep on straw, and not in a bed. */
    boolean straw;
    /** How they move, as nobody else does. */
    Gait.Style style = Gait.Style.PLAIN;
    float head;
    float open = 1;
    int seen;
    /** They are too far off to be drawn until {@link Life} has counted this far. */
    double far;
    /** What was last heard of them, and how many times ({@link Din}). */
    long beat;
    /** The last bit of their way back into their day: how far off they still are, from 1 down. */
    float strayed;
    double strayX;
    double strayY;
    double strayZ;

    // ------------------------------------------------------------------ what happened to them

    /** What they do by themselves; null for whoever has never been disturbed. */
    Soul soul;
    /** What decides for them, if they aren't of the island ({@link Stranger}); null for everybody else. */
    Stranger.Mind mind;
    /** Whether a stranger's lamp is open, and whether they show what they have in their hand. */
    boolean lamp;
    boolean drawn;
    /** What their day says they have in their hands and they haven't: there was none to be had. */
    Held lacks;
    /** They work with nothing under their tools. */
    boolean idle;
    /** Who they are talking with, standing where they are in their day. */
    Visitor talk;
    double speaks;
    /** What they were last given to eat, and when, by the world's age: only the leader eats what he buys. */
    Kind fed;
    double fedAt;
    /** What somebody did to them that nobody else has seen: the town hears of it once they are safe. */
    Visitor told;
    float anger;
    int fine;
    /** What is on them, and hangs from them, once it was looked at; else null. */
    Bag pockets;
    List<Item> hooks;
    float health;
    /** What blades have done to them, or null; and when they last did, by the world's age. */
    Flesh flesh;
    double cutAt = -999;
    /** When something last opened them, by the world's age: they drip for a while. */
    double bledAt = -999;
    /** How their joints were when they were last drawn close by, from where, and at which of the town's ticks. */
    Affine[] posed;
    /** Where what hangs from their hips was when they were last drawn. */
    final Cloth.Was hung = new Cloth.Was();
    double posedX;
    double posedY;
    double posedZ;
    int posedAt = -999;
    /** What they had in their hand then, as {@link Steel} has it, or null. */
    double[] steel;
    /** Until when, by the world's age, nobody gets them to fight: they have had enough. */
    double rests = -1;
    /** When they died, by the world's age, and how many had their place before them. */
    double died = Double.NaN;
    int before;

    // Where they were at the last tick, for those who are near.
    double x;
    double y;
    double z;
    double yaw;
    Held holding;
    Doing doing = Doing.STAND;
    boolean walking;

    Person(String role, Look look, Figure figure, int[] colours, Doings doings, boolean waits) {
        this.role = role;
        this.look = look;
        this.figure = figure;
        this.colours = colours;
        this.doings = doings;
        this.waits = waits;
        hooks = new ArrayList<>(look.hooks);
        health = tough();
    }

    private static final java.util.Set<String> NIGHTLY = java.util.Set.of("porter", "carter", "log carter", "way warden", "lift porter", "lift keeper", "lift hand", "ledge hand", "docker", "light keeper", "hunter",
            "market porter", "rope porter", "strong-room man", "water carrier", "baker", "innkeeper", "hoist keeper");

    /** What hangs on them while their lantern burns. */
    List<Item> lit() {
        if (lit == null) {
            lit = new ArrayList<>();
            lit.add(new Item(Kind.LAMP));
            hooks.stream().filter(i -> i.kind() != Kind.LAMP).forEach(lit::add);
        }
        return lit;
    }

    /** Has them move in a way of their own, which goes by what they are called and how they are built. */
    void moves() {
        boolean old = List.of(look.holds).contains(Held.STAFF) && look.rank < 0 && look.guard < 0;
        // One of a few who go together has one; of those who only go home, one in three.
        lantern = !isLeader() && !isChild() && !role.equals("lamplighter") && !role.equals(Folk.SMUGGLER) && (look.guard >= 0 || look.rank >= 0 || NIGHTLY.contains(role) || Math.floorMod(id.hashCode() * 31 >> 4, 3) == 0);
        style = Gait.Style.of(id.hashCode(), old, look.belly || look.wide > 1.09f, look.tall < 0.8f);
    }

    /** How much they stand before they fall. */
    float tough() {
        return look.guard >= 0 ? new float[]{90, 140, 260}[look.guard] : look.rank >= 0 ? 80 + 35 * look.rank : 60;
    }

    /** Remembers how they were just drawn: a blow meets them as they were seen. */
    void posed(Affine[] at, double x, double y, double z, int tick) {
        if (posed == null) {
            posed = new Affine[Look.JOINTS];
            for (int j = 0; j < posed.length; j++) {
                posed[j] = j == Look.SKIRT ? new Cloth() : new Affine();
            }
        }
        for (int j = 0; j < posed.length; j++) {
            posed[j].set(at[j]);
        }
        posedX = x;
        posedY = y;
        posedZ = z;
        posedAt = tick;
    }

    /** Where their right elbow was seen last, or null. */
    public double[] elbow() {
        Affine a = posed == null ? null : posed[Look.ELBOW_R];
        return a == null ? null : new double[]{posedX + a.x, posedY + a.y, posedZ + a.z};
    }

    /** How bad a part of them is: 0 for fine, 1 hurt, 2 useless, 3 gone. */
    public int wound(com.example.abyss.item.Injuries.Part p) {
        return flesh == null ? 0 : flesh.level(p.ordinal());
    }

    /** Whether they can't stand any more, for want of a leg. */
    boolean lamed() {
        return wound(com.example.abyss.item.Injuries.Part.LEFT_LEG) > 2 || wound(com.example.abyss.item.Injuries.Part.RIGHT_LEG) > 2;
    }

    boolean tired(double age) {
        return age < rests;
    }

    /** Whether there is a hand to hold a weapon with. */
    boolean disarmed() {
        return wound(com.example.abyss.item.Injuries.Part.RIGHT_ARM) > 1;
    }

    /** Whether they go their own ways, and not those of their day. */
    boolean off() {
        return soul != null && soul.mode != Soul.Mode.PLAN;
    }

    // ------------------------------------------------------------------ for whoever meets them

    public String role() {
        return role;
    }

    /** Whoever has the place now, among all who have had it: somebody else once they have died. */
    public String who() {
        return id + "#" + before;
    }

    public String id() {
        return id;
    }

    /** Which way they look, in radians. */
    public double yaw() {
        return yaw;
    }

    /** Which way the feet of somebody point who fell over: they needn't have fallen straight back. */
    public double fell() {
        return soul == null ? yaw : yaw + soul.stance.over;
    }

    public double x() {
        return x;
    }

    public double y() {
        return y;
    }

    public double z() {
        return z;
    }

    public boolean dead() {
        return soul != null && soul.mode == Soul.Mode.DEAD;
    }

    /** Whether they see and say nothing, being asleep. */
    public boolean asleep() {
        return !off() && (doing == Doing.SLEEP || doing == Doing.DOZE) || mind != null && soul.sleeps && soul.mode == Soul.Mode.WORK;
    }

    /** How many had their place before them, one after the other. */
    public int before() {
        return before;
    }

    public boolean talking() {
        return talk != null;
    }

    /** What they have in their hand to fight with, or null. */
    public com.example.abyss.item.Kind weapon() {
        return soul == null ? null : soul.weapon;
    }

    /** Whether they lie there knocked out. */
    public boolean out() {
        return soul != null && soul.mode == Soul.Mode.OUT;
    }

    /** Whether they lie on the ground, for whatever reason. */
    public boolean floored() {
        return out() || dead() || soul != null && (soul.floored > 0 || soul.stance.down > 0.5f);
    }

    /** Whether they have their hands up. */
    public boolean yields() {
        return soul != null && soul.mode == Soul.Mode.YIELD;
    }

    /** Whether they are in no state to talk: running, hiding or fighting. */
    public boolean busy() {
        return off() && soul.mode != Soul.Mode.TALK && soul.mode != Soul.Mode.BACK && soul.mode != Soul.Mode.WORK && !yields();
    }

    /** Whether they are just putting something broken back. */
    public boolean mends() {
        return off() && soul.mode == Soul.Mode.WORK && soul.stance.doing == Doing.HAMMER;
    }

    /** Whether they are the town's leader, who never stirs from his seat: nothing takes him out of his day, and nothing hurts him that anybody has. */
    public boolean isLeader() {
        return look.throned;
    }

    /** How much room they take up for whoever looks at them: how far to each side of their middle, and how high, in blocks. */
    public double wide() {
        return look.throned ? 1.4 : 0.36;
    }

    /** How far off, in blocks from the middle of them, one can still talk with them: as far as one can speak to them from, however wide they are. */
    public double hears() {
        return look.throned ? 6.5 : 4.5;
    }

    public double tall() {
        return look.throned ? 3.2 : isChild() ? 1.3 : 1.9;
    }

    public boolean isChild() {
        return role.equals("child");
    }

    /** From 0 for the watch to 2 for the hall's own; -1 for whoever is no guard. */
    public int guard() {
        return look.guard;
    }

    /** How far a delver has come, from 0; -1 for whoever is none. */
    public int delver() {
        return look.rank;
    }

    /** How well a delver met below fights, from 0 to 4; -1 for whoever is of the town, whatever they are there. */
    int skill() {
        return mind == null ? -1 : look.rank;
    }

    /** Whether they are of the island, and not somebody met below. */
    public boolean islander() {
        return mind == null;
    }

    /** What they wear over the rest, on their head or on their body; null for nothing, and for whoever isn't a delver. */
    public Item worn(Kind.Part at) {
        if (look.outfit == null) {
            return null;
        }
        Kind k = at == Kind.Part.HEAD ? look.outfit.head : look.outfit.body;
        return k == null ? null : new Item(k);
    }

    /** It comes off them, and they are seen without it. */
    public Item strips(Kind.Part at) {
        Item i = worn(at);
        if (i != null) {
            if (at == Kind.Part.HEAD) {
                look.outfit.head = null;
            } else {
                look.outfit.body = null;
            }
            look.outfit.fit(look);
            figure = look.finish();
            colours = figure.colours();
        }
        return i;
    }

    /** What is in their hands, or null. */
    public Item holds() {
        return holding == null || holding == lacks || holding.shown() ? null : new Item(Things.kind(holding), 1, role);
    }

    public List<Item> hooks() {
        return hooks;
    }

    public float health() {
        return health / tough();
    }

    public static final String[] NAMES = {"Tove", "Bram", "Ines", "Osk", "Marl", "Sanna", "Pell", "Rook", "Edda", "Joss", "Wick", "Hale", "Orla", "Fenn", "Greta", "Ivo", "Lark", "Mads", "Nell",
            "Ansel", "Birk", "Cato", "Dagny", "Elke", "Floris", "Gunn", "Hedda", "Jory", "Kester", "Liv", "Moss", "Nils", "Odile", "Piet", "Quill", "Runa", "Sten", "Tilda", "Ulla", "Vesper", "Wren",
            "Yorick", "Alma", "Bodil", "Corin", "Dov", "Ebba", "Gale", "Hob", "Isolde", "Jens", "Kaia", "Lowen", "Merrin", "Noor", "Petra", "Rasmus", "Signe", "Torvald", "Una", "Viggo"};

    private String named;

    /** They have a name already. */
    public void named(String name) {
        named = name;
    }

    /** What they are called. Whoever takes a dead one's place has a name of their own. */
    public String name() {
        if (look.throned) {
            return "The leader";
        }
        if (named != null) {
            return named;
        }
        return NAMES[Math.floorMod(id.hashCode() * 31 + before * 17, NAMES.length)];
    }

    /** Name and trade, as whoever looks at them is told. */
    public String called() {
        return look.throned ? name() : name() + ", " + role;
    }

    /** One of those who walk round a post pushing its bars: along with it while it turns, at rest while it stands. */
    static Doings pushing(double x, double y, double z, double radius, int bar, Machines.Turning turning) {
        return (t, out) -> {
            double a = turning.at(t) + bar * Math.PI / 2;
            double speed = (turning.at(t + 0.1) - turning.at(t - 0.1)) / 0.2;
            double before = (turning.at(t - 0.5) - turning.at(t - 0.7)) / 0.2;
            double way = Math.abs(speed) > 0.01 ? Math.signum(speed) : Math.abs(before) > 0.01 ? Math.signum(before) : 1;
            // Behind the bar, whichever way it goes.
            double b = a - way * 0.42 / radius;
            out.x = x + Math.cos(b) * radius;
            out.y = y;
            out.z = z + Math.sin(b) * radius;
            out.yaw = b + way * Math.PI / 2;
            boolean moving = Math.abs(speed) > 0.01;
            out.doing = moving ? Doing.PUSH : Doing.STAND;
            out.held = null;
            out.since = (float) (t % 600 + bar * 3.7);
            out.cycle = 1.1;
            out.speed = (float) Math.max(0.2, Math.abs(speed) * radius);
            out.step = (float) (Math.abs(turning.at(t)) * radius / out.cycle * 2 * Math.PI % (2 * Math.PI) + bar);
            out.pace = (float) Math.clamp(Math.abs(speed) * radius, 0, 0.8);
            out.into = 1;
        };
    }
}
