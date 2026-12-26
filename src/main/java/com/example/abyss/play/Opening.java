package com.example.abyss.play;

import com.example.abyss.entity.Player;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Numbers;
import com.example.abyss.life.Fitter;
import com.example.abyss.life.Fitter.Hands;
import com.example.abyss.life.Helmet;
import com.example.abyss.life.Person;
import com.example.abyss.life.Puppet;
import com.example.abyss.play.FitterWords.Act;
import com.example.abyss.play.FitterWords.Line;
import com.example.abyss.play.FitterWords.Temper;
import com.example.abyss.play.FitterWords.Topic;
import com.example.abyss.play.Town.Choice;
import com.example.abyss.play.Town.Talk;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.gen.island.Buildings;
import com.example.abyss.world.gen.island.Lift;
import com.example.abyss.world.gen.island.TownMap;
import com.example.abyss.world.gen.island.TownMap.Building;
import com.example.abyss.world.gen.island.TownPlan;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * How a delver begins: on a bench in the delvers' house, with somebody putting a helmet on them who then tells them what it is
 * ({@code docs/game/first_minutes.md}). Nothing of it holds them: they can look round from the first moment, any step gets them up, and from then on
 * it is a town like any other day, in which somebody happens to be talking to them. How that somebody took it stays with them for good, and is kept
 * here too. Main thread only.
 */
public final class Opening {

    /** Where the bag stands beside where they sit ({@link Fitter#SEAT}), in the house's quarter blocks. */
    private static final double[] BAG = {71.4, 41.8};
    /** Where whoever fits the helmets stands to show the relic, a little beside the arch; and inside the door. */
    private static final double[] ARCH = {49.5, 66.5}, DOOR = {55.5, 11.5};
    /** Where they stand at the end of the long table to clean the next helmet; and where that one stands on it, and how it is turned. */
    private static final double[] CLEANS = {81, 47.6}, SPARE = {80.8, 44.6, 0.4};
    /** Seconds from reaching for that helmet until they have it before them, and the share of it that goes by before it leaves the table. */
    private static final float PICKS = 1.1f, REACHES = 0.35f;

    /** Seconds into the fitting: the helmet is lifted over them, comes down, is down, and all is done. */
    private static final float LIFTS = 2.1f, LOWERS = 3.1f, DOWN = 4.5f, SITS = 6.9f;
    /** How much faster it goes on if they get up before. */
    private static final float HURRIES = 3.2f;
    /** Seconds to get up, and until the view is behind them. */
    private static final float RISES = 0.55f, BACKS_OFF = 1.0f;
    /** So far off they are still talked to, in blocks; and so near they are talked to again. */
    private static final double HEARS = 7.5, NEAR = 4.6;
    /** Seconds they are waited for, and how many times they are told to go on where they were. */
    private static final float WAITS = 24;
    private static final int TIMES = 4;
    /** What they are given now and then: how long until the next, in seconds of the world's age. */
    private static final double GIVES_AGAIN = 3 * 1200;

    /** What they are about, who fits the helmets. */
    private enum Does {NOTHING, TELLS, LEFT}

    private final Play play;
    private Fitter fitter;
    private Building house;

    // ---- the player
    /** They have yet to be sat down: nobody is there to be seen. */
    private boolean waits;
    private float waited;
    /** Whether the house and what is round it can be seen yet: until then it stays dark, for a while at most. */
    public java.util.function.BooleanSupplier built = () -> true;
    private float unseen;
    private static final float GIVES_UP = 8;
    private boolean seated;
    private float seat;
    /** How far the view is behind them: 0 through their own eyes, 1 all the way. */
    private float view = 1;
    /** How far into the fitting they are, in seconds; below 0 for no helmet to be put on. */
    private float fit = -1;
    private boolean hurries;
    private float dark;
    private float jolt;
    private boolean rose;
    private boolean sat;
    /** Whether they were last seen from outside: a world is gone on with as it was left. */
    public boolean third;
    /** The seat and where they stand up to: x, y, z of their hips' place, x and z of where they stand, and which way they look. */
    private double[] bench;

    // ---- the telling
    private Does does = Does.NOTHING;
    private final Set<Topic> told = EnumSet.noneOf(Topic.class);
    private Topic topic;
    private int line;
    private float rest;
    private float quiet;
    private boolean paused;
    private int resumed;
    /** They have come away from the arch: nobody went with them. */
    private boolean here;
    private Act act = Act.TALK;
    /** How far they have the next helmet up from the table; where it was in their hands: x, y, z, and its yaw; and whether they have set out for it. */
    private float picked;
    private final double[] inHand = new double[4];
    private boolean sent;
    /** Whether whoever it is sits there for somebody who is dead, and what that one was called. */
    private boolean next;
    private String before = "";
    private int dice;

    // ---- walking out
    private float outside;
    private int left;
    private double leftAt;
    private boolean back;
    private float after;
    private int step;

    // ---- the bag
    /** Whether it is about, not with anybody; whether the first things are in it; and where it is. */
    private boolean bag;
    private boolean filled;
    private double bagX;
    private double bagY;
    private double bagZ;
    private float bagYaw;
    private float lifted;
    /** Seconds since they swung it back to throw it, or below 0; it goes back, comes round and is let go of, and their arms go on a little. */
    private float swing = -1;
    private static final float BACK = 0.32f, LETS_GO = 0.5f, FOLLOWS = 0.85f;
    /** Seconds it has been in the air, and how long it will be; where from and where to. */
    private float flies = -1;
    private float flight;
    private final double[] from = new double[3];
    private final double[] to = new double[3];

    // ---- what stays
    private Temper temper = Temper.NONE;
    /** Whose temper that is: how many had their place before them. */
    private int whose;
    private boolean hit;
    private boolean sorry;
    private boolean begun;
    private final Set<Topic> asked = EnumSet.noneOf(Topic.class);
    private double gave = -1e9;
    private double greeted = -1e9;
    private boolean paid;

    Opening(Play play) {
        this.play = play;
    }

    // ------------------------------------------------------------------ how it begins

    /** A new world, or somebody new in an old one: they are sat down. {@code gone} is who was there before, or null. */
    void begins(TownMap map, String gone) {
        Building b = map.headquarters();
        if (b == null) {
            return;
        }
        house(b);
        next = gone != null;
        before = next ? gone : "";
        told.clear();
        asked.clear();
        topic = null;
        line = 0;
        left = resumed = 0;
        hit = sorry = paused = here = hurries = rose = back = false;
        dice = play.fate.name().hashCode() ^ (int) (play.air.age() * 7);
        does = Does.TELLS;
        begun = true;
        fitter = null;
        waits = true;
        waited = unseen = 0;
        dark = 1;
        fit = 0;
        sits();
        stands(BAG);
        filled = !next;
        lifted = 0;
        flies = swing = -1;
        play.own.bag.empty();
        play.own.bagless(true);
        Player p = play.player;
        p.teleport(bench[3], bench[1] + 0.02, bench[4]);
        p.yaw = (float) Math.toDegrees(bench[5]);
        p.pitch = 3;
        p.flying = p.noclip = false;
    }

    private void sits() {
        seated = sat = true;
        seat = 1;
        view = 0;
    }

    /** Works out where things are in a house. */
    private void house(Building b) {
        house = b;

        double[] edge = b.at(Fitter.SEAT, Fitter.ALONG);
        double yaw = b.facing(-1, 0);
        double c = Math.cos(yaw);
        double s = Math.sin(yaw);
        bench = new double[]{edge[0] - c * 0.09, b.y(), edge[1] - s * 0.09, edge[0] + c * 0.34, edge[1] + s * 0.34, yaw};
    }

    private void stands(double[] at) {
        double[] p = house.at(at[0], at[1]);
        bag = true;
        bagX = p[0];
        bagY = house.y();
        bagZ = p[1];
        bagYaw = (float) house.facing(-0.9, -0.4);
    }

    // ------------------------------------------------------------------ for who draws, and reads the keys

    Building house() {
        return house;
    }

    /** Which way whoever sits on the bench looks out into the room. */
    double facing() {
        return bench[5];
    }

    /** Whether anybody would rather be left alone with it for a moment than be told whom they look at. */
    boolean fitted() {
        return fit < 0;
    }

    boolean raised() {
        return fit < LIFTS;
    }

    /** Whether they sit: a step, a jump or a blow gets them up. */
    public boolean seated() {
        return seated;
    }

    /** How far they sit still, to the eye. */
    public float seat() {
        return ease(seat);
    }

    /** From where they stand to where they sit: x, y of their eyes, and z. */
    public double seatX() {
        return bench == null ? 0 : (bench[0] - bench[3]) * seat();
    }

    public double seatY() {
        return -0.215 * seat();
    }

    public double seatZ() {
        return bench == null ? 0 : (bench[2] - bench[4]) * seat();
    }

    /** How far the view has got behind them since they stood up. */
    public float view() {
        return ease(view);
    }

    /** True once, when they have been sat down: they look out of their own eyes. */
    public boolean sat() {
        boolean s = sat;
        sat = false;
        return s;
    }

    /** True once, when they have got up: from here on they are seen from outside. */
    public boolean rose() {
        boolean r = rose;
        rose = false;
        return r;
    }

    public float dark() {
        return waits ? 1 : dark;
    }

    /** How far a knock on the helmet nods their view, degrees. */
    public float jolt() {
        return seated ? jolt : 0;
    }

    /** Whether a helmet is on its way onto them or is held out to them; and whether they look out of one now, sitting. */
    boolean fits() {
        return !waits && fit >= 0 && fit < DOWN && seat > 0;
    }

    boolean within() {
        return !waits && seated && (fit < 0 || fit >= LIFTS);
    }

    /**
     * Where the helmet's underside is from their eyes: to the front, up, and how far it is turned round from the way they look, in blocks and radians.
     */
    float[] helmet() {
        float on = -Helmet.EYES * Puppet.UNIT;
        if (fit < 0 || fit >= DOWN) {
            return new float[]{-0.025f, on, 0};
        }
        if (fit < LIFTS) {
            // Up before them, and only then over them.
            return new float[]{0.56f - 0.5f * ease((fit - 1.4f) / 0.7f), -0.34f + 0.56f * ease((fit - 0.8f) / 0.85f), (float) Math.PI * (1 - ease((fit - 0.6f) / 0.9f))};
        }
        float down = ease((fit - LOWERS) / (DOWN - 0.35f - LOWERS));
        float sits = ease((fit - DOWN + 0.35f) / 0.35f);
        return new float[]{0.06f - 0.045f * down - 0.04f * sits, 0.22f + (on + 0.012f - 0.22f) * down - 0.012f * sits, 0};
    }

    Fitter fitter() {
        return fitter != null && fitter.at() ? fitter : null;
    }

    /** Whether they stand where they can reach the next helmet. */
    private boolean atTable() {
        double[] p = house.at(CLEANS[0], CLEANS[1]);
        return Math.hypot(p[0] - fitter.person.x(), p[1] - fitter.person.z()) < 0.3;
    }

    /** Whether they are to have the next helmet in their hands, to rub it clean. */
    private boolean cleans() {
        return fitter() != null && does == Does.TELLS && fit < 0 && act == Act.WIPE && lifted == 0 && fitter.there() && atTable();
    }

    /** It is picked up from the table and put back there: it is never in one place and then at once in the other. */
    private void picks(float dt) {
        picked = Math.clamp(picked + (cleans() ? dt : -dt) / PICKS, 0f, 1f);
        if (picked > 0 && fitter() != null && does == Does.TELLS) {
            hand(1);
        }
    }

    /** Where it is in their hands. If they let go of it, it goes back from where it was last. */
    private void hand(float alpha) {
        float[] w = Fitter.wiped();
        double yaw = fitter.yaw(alpha);
        double u = fitter.unit();
        inHand[0] = fitter.x(alpha) + (Math.sin(yaw) * w[0] + Math.cos(yaw) * w[2]) * u;
        inHand[1] = fitter.y(alpha) + w[1] * u;
        inHand[2] = fitter.z(alpha) + (-Math.cos(yaw) * w[0] + Math.sin(yaw) * w[2]) * u;
        inHand[3] = yaw + 0.35;
    }

    /** Where the next helmet is, on the table of a house or in their hands: x, y, z, which way it is turned and how far it is tipped. */
    public double[] spare(Building b, float alpha) {
        double[] t = b.at(SPARE[0], SPARE[1]);
        double y = b.y() + OpeningView.TABLE;
        double yaw = b.facing(0, 1) + SPARE[2];
        double k = ease((picked - REACHES) / (1 - REACHES));
        if (k <= 0) {
            return new double[]{t[0], y, t[1], yaw, 0};
        }
        if (fitter() != null && does == Does.TELLS) {
            hand(alpha);
        }
        // Up off the table first, and then to them.
        double up = 0.12 * Math.sin(Math.PI * k);
        return new double[]{t[0] + (inHand[0] - t[0]) * k, y + (inHand[1] - y) * k + up, t[1] + (inHand[2] - t[1]) * k, yaw + Math.IEEEremainder(inHand[3] - yaw, 2 * Math.PI) * k, 0.3 * k};
    }

    /** Whether the bag is about; then where: x, y, z, and which way it stands. */
    boolean bagAbout() {
        return bag && house != null;
    }

    double[] bagAt() {
        if (flies >= 0) {
            float k = Math.min(1, flies / flight);
            return new double[]{from[0] + (to[0] - from[0]) * k, from[1] + (to[1] - from[1]) * k + 4 * k * (1 - k) * (0.4 + 0.12 * flight * 6), from[2] + (to[2] - from[2]) * k, bagYaw + k * 5};
        }
        if (lifted > 0 && fitter() != null) {
            double k = ease(lifted);
            double[] h = held();
            return new double[]{bagX + (h[0] - bagX) * k, bagY + (h[1] - bagY) * k, bagZ + (h[2] - bagZ) * k, bagYaw + Math.IEEEremainder(fitter.yaw(1) + Math.PI - bagYaw, 2 * Math.PI) * k};
        }
        return new double[]{bagX, bagY, bagZ, bagYaw};
    }

    /** Where they have it in their hands: before them, or to their right and then out in front as they throw it. */
    private double[] held() {
        double back = ease(swing / BACK);
        double on = ease((swing - BACK) / (LETS_GO - BACK));
        double ahead = 0.4 - 0.36 * back + 0.62 * on;
        double right = 0.34 * back - 0.3 * on;
        double c = Math.cos(fitter.yaw(1));
        double s = Math.sin(fitter.yaw(1));
        return new double[]{fitter.x(1) + c * ahead - s * right, fitter.y(1) + 0.62 - 0.22 * back + 0.62 * on, fitter.z(1) + s * ahead + c * right};
    }

    // ------------------------------------------------------------------ what they do

    /** They get up. */
    public void up() {
        if (!seated || waits) {
            return;
        }
        seated = false;
        rose = true;
        if (fit >= 0 && fit < DOWN) {
            hurries = true;
        }
    }

    /** They look at the bag. */
    double looks(double x, double y, double z, float dx, float dy, float dz) {
        if (!bagAbout() || flies >= 0) {
            return Double.POSITIVE_INFINITY;
        }
        double[] at = bagAt();
        return Town.box(x - at[0], y - at[1], z - at[2], dx, dy, dz, -0.26, 0, -0.26, 0.26, 0.6, 0.26);
    }

    /** They take it. */
    public void gets() {
        if (bag) {
            takes();
        }
    }

    void takes() {
        bag = false;
        lifted = 0;
        flies = -1;
        play.own.bagless(false);
        if (filled) {
            play.own.bag.put(Item.coins(Numbers.FIRST_COINS));
            play.own.bag.put(new Item(Kind.LAMP));
            play.own.bag.put(new Item(Kind.KNIFE));
        }
        filled = false;
        play.say("You have your bag.");
        if (fitter() != null && does == Does.TELLS && !waits && fit < 0 && !told.contains(Topic.BAG) && topic != Topic.BAG && hears()) {
            says(FitterWords.tookBag(dice++), Act.TALK);
        }
    }

    /** They have given the relic its drop. */
    void bled() {
        if (fitter() == null || does != Does.TELLS || distance() > 26) {
            return;
        }
        if (told.contains(Topic.BLOOD) || topic == Topic.BLOOD && line > 2) {
            says(FitterWords.bled(dice++), Act.TALK);
        } else {
            String[] s = FitterWords.bledEarly();
            told.add(Topic.BLOOD);
            topic = null;
            says(s[0], Act.TALK);
            says = s[1];
        }
        here = false;
    }

    /** What they say right after what they are saying. */
    private String says;

    /** They hit somebody. */
    void hits(Person p) {
        if (p.role().equals(Fitter.ROLE)) {
            same(p);
            hit = true;
            sorry = false;
            if (temper == Temper.NONE) {
                temper = Temper.ANGRY;
            }
            swing = -1;
            does = Does.NOTHING;
        }
    }

    /** Whoever does it now may not be who did it then: a temper goes with who has it. */
    private void same(Person p) {
        if (p.before() != whose) {
            whose = p.before();
            temper = Temper.NONE;
            hit = sorry = paid = false;
            gave = -1e9;
            begun = false;
            asked.clear();
        }
    }

    // ------------------------------------------------------------------ time

    void tick(float dt) {
        if (play.town == null) {
            waited += waits ? dt : 0;
            hold();
            return;
        }
        if (house == null) {
            if (play.town.home() == null) {
                return; // there is no such house here
            }
            house(play.town.home());
        }
        if (waits) {
            hold();
            if (unseen < GIVES_UP && !built.getAsBoolean()) {
                unseen += dt;
                return;
            }
            waited += dt;
            if (fitter == null || !fitter.at()) {
                fitter = Fitter.call(play.town.folk);
            }
            if (fitter == null && waited < 3) {
                return;
            }
            waits = false;
            if (fitter != null) {
                same(fitter.person);
                begun = true;
                double[] at = before(0.98, 0);
                fitter.put(at[0], house.y(), at[1], bench[5] + Math.PI);
            }
        }
        dark = Math.max(0, dark - dt / 1.1f);
        jolt *= (float) Math.exp(-dt * 9);
        if (!seated) {
            seat = Math.max(0, seat - dt / RISES);
            view = Math.min(1, view + dt / BACKS_OFF);
        } else if (Math.hypot(play.player.x - bench[3], play.player.z - bench[4]) > 1.2) {
            up(); // something took them away
        }
        if (fit >= 0) {
            fitting(dt);
        }
        flying(dt);
        picks(dt);
        if (fitter() == null) {
            lifted = Math.max(0, lifted - dt * 3);
            comesBy(dt);
            return;
        }
        fitter.look(play.player.x + seatX(), play.player.y + Player.EYE_HEIGHT + seatY(), play.player.z + seatZ());
        if (does == Does.LEFT) {
            leaving(dt);
        } else if (fit < 0) {
            telling(dt);
        }
    }


    private void hold() {
        if (waits) {
            play.player.vx = play.player.vz = 0;
        }
    }

    /** A place so far before the seat, and so far to the side. */
    private double[] before(double ahead, double side) {
        double c = Math.cos(bench[5]);
        double s = Math.sin(bench[5]);
        return new double[]{bench[0] + c * ahead - s * side, bench[2] + s * ahead + c * side};
    }

    // ------------------------------------------------------------------ the helmet

    private void fitting(float dt) {
        float was = fit;
        fit += dt * (hurries ? HURRIES : 1);
        Fitter f = fitter();
        String[] says = FitterWords.fits(temper, next, dice);
        if (f != null && !hurries) {
            if (passes(was, 0.25f)) {
                tells(says[0]);
            } else if (passes(was, 2.5f)) {
                tells(says[1]);
            } else if (passes(was, 5.7f)) {
                tells(says[2]);
            }
        }
        if (passes(was, LOWERS + 0.7f)) {
            sound(Sound.HELMET_ON);
        }
        if (passes(was, DOWN - 0.05f)) {
            sound(Sound.HELMET_RING);
            jolt = 1.6f;
            if (hurries && f != null) {
                tells(FitterWords.upEarly(dice));
            }
        }
        for (float knock = DOWN + 0.45f; knock < DOWN + 0.9f; knock += 0.32f) {
            if (passes(was, knock) && !hurries && f != null) {
                sound(Sound.HELMET_TAP);
                jolt = 2.2f;
            }
        }
        if (f != null) {
            double near = 0.98 - 0.36 * ease((fit - 1.3f) / 0.9f);
            if (fit < DOWN + 0.9f && !hurries) {
                double[] at = before(near, 0.05);
                f.step(at[0], house.y(), at[1], 1.2);
                holds(f);
            } else if (was < DOWN + 0.9f || f.hands() == Hands.HOLD) {
                f.hands(Hands.REST);
                double[] at = before(1.45, -0.8);
                f.step(at[0], house.y(), at[1], 1.6);
            }
        }
        if (fit >= SITS || hurries && fit >= DOWN) {
            fit = -1;
            rest = hurries ? 1.9f : 1.5f;
        }
    }

    private boolean passes(float was, float at) {
        return was < at && fit >= at;
    }

    /** Both hands go with the helmet, one on either side of it; then the knuckles of one knock on it. */
    private void holds(Fitter f) {
        float[] h = helmet();
        double c = Math.cos(bench[5]);
        double s = Math.sin(bench[5]);
        double x = bench[0] + c * (h[0] + 0.05);
        double y = bench[1] + Player.EYE_HEIGHT - 0.215 + h[1] + (fit < DOWN ? 0.12 : 0.17);
        double z = bench[2] + s * (h[0] + 0.05);
        double wide = 0.185;
        // Their left is the player's right.
        double knocks = fit < DOWN + 0.2f ? 0 : 0.05 * Math.abs(Math.sin((fit - DOWN - 0.45f) / 0.32f * Math.PI));
        f.hold(x - s * wide, y, z + c * wide, x + s * (wide + knocks * 0.4), y + (fit < DOWN + 0.2f ? 0 : 0.12 + knocks), z - c * (wide + knocks * 0.4));
    }

    private void sound(Sound s) {
        play.heard(s, play.player.x + seatX(), play.player.y + Player.EYE_HEIGHT, play.player.z + seatZ(), 1, 1);
    }

    // ------------------------------------------------------------------ the telling

    private double distance() {
        return Math.hypot(fitter.person.x() - play.player.x, fitter.person.z() - play.player.z);
    }

    private boolean hears() {
        return distance() < HEARS && Math.abs(fitter.person.y() - play.player.y) < 3;
    }

    /** Whether they are in the house, in its doorway included. */
    private boolean indoors() {
        double[] o = house.at(0, 0);
        double[] u = house.at(4, 0);
        double[] v = house.at(0, 4);
        double dx = play.player.x - o[0];
        double dz = play.player.z - o[1];
        double along = (dx * (u[0] - o[0]) + dz * (u[1] - o[1])) * 4;
        double in = (dx * (v[0] - o[0]) + dz * (v[1] - o[1])) * 4;
        return along > 4 && along < house.front() - 4 && in > 8.5 && in < 92 && play.player.y > house.y() - 1.5 && play.player.y < house.y() + 14;
    }

    private String named(String what) {
        return what.replace("NAME", play.fate.name()).replace("BEFORE", before);
    }

    /** They say something, for as long as it takes to say. */
    private void tells(String what) {
        String s = named(what);
        fitter.say(s, seconds(s));
    }

    private static float seconds(String s) {
        return 1.3f + s.length() * 0.052f;
    }

    private void says(String what, Act act) {
        this.act = act;
        tells(what);
        rest = seconds(named(what)) + 0.35f;
    }

    /** What comes next, or null if all of it is told. */
    private Topic untold() {
        for (Topic t : Topic.values()) {
            boolean there = switch (t) {
                case BLOOD -> !play.fate.hard() && !play.fate.linked();
                case WALL -> play.fate.hard();
                default -> true;
            };
            if (there && !told.contains(t)) {
                return t;
            }
        }
        return null;
    }

    private void telling(float dt) {
        if (play.town.talk != null && play.town.talk.who == fitter.person) {
            rest = 1.2f; // they ask by themselves
            if (picked > 0) {
                hands();
            }
            return;
        }
        if (play.town.standing().mood().ordinal() > 1 && !play.town.free()) {
            leaves();
            return;
        }
        if (!indoors()) {
            outside += dt;
            if (outside > 0.35f) {
                walksOut();
            }
            return;
        }
        outside = 0;
        carries(dt);
        rest -= dt;
        if (says != null) {
            if (rest <= 0) {
                String s = says;
                says = null;
                says(s, Act.TALK);
            }
            if (picked > 0) {
                hands();
            }
            return;
        }
        boolean arch = topic == Topic.BLOOD && line > 0 && !here;
        if (!hears()) {
            // They look round. Whoever is waited for too long finds them back at their work.
            quiet += dt;
            if (rest <= 0 && !paused) {
                paused = true;
                if (distance() < 14 && !arch) {
                    tells(FitterWords.waits(dice++));
                }
                act = atTable() ? Act.WIPE : Act.TALK;
            }
            if (arch && fitter.there() && quiet > 9) {
                here = true;
                tells(FitterWords.comesBack());
                rest = 2.5f;
                quiet = 0;
                double n = Math.max(0.1, distance());
                double k = Math.max(0, n - 2.6) / n;
                fitter.go(fitter.person.x() + (play.player.x - fitter.person.x()) * k, house.y(), fitter.person.z() + (play.player.z - fitter.person.z()) * k, 1.5);
            } else if (quiet > WAITS) {
                leaves();
            }
            hands();
            return;
        }
        if (paused && rest <= 0) {
            paused = false;
            if (quiet > 2.5f && topic != null && line > 0 && !arch) {
                says(FitterWords.resumes(dice++), act == Act.WIPE ? Act.WIPE : Act.TALK);
            }
        }
        quiet = 0;
        if (rest <= 0 && fitter.there()) {
            next();
        }
        hands();
    }

    /** The next thing they say. */
    private void next() {
        if (topic == null) {
            topic = untold();
            line = 0;
            if (topic == null) {
                does = Does.NOTHING;
                fitter.release();
                return;
            }
        }
        List<Line> lines = FitterWords.tells(topic, next);
        if (line >= lines.size()) {
            told.add(topic);
            topic = null;
            rest = 1.1f;
            return;
        }
        Line l = lines.get(line);
        if (l.act() != Act.WIPE && picked > 0) {
            act = Act.TALK; // first they put the helmet back
            rest = 0;
            return;
        }
        if (l.act() == Act.WIPE && !sent && !atTable()) {
            double[] p = house.at(CLEANS[0], CLEANS[1]);
            sent = true;
            act = Act.TALK;
            fitter.go(p[0], house.y(), p[1], 1.5);
            rest = 0.1f;
            return;
        }
        sent = false;
        if (topic == Topic.BAG && l.act() == Act.BAG && bag && lifted < 0.9f) {
            // First they have it in their hands.
            double[] p = {bagX, bagZ};
            double d = Math.hypot(p[0] - fitter.person.x(), p[1] - fitter.person.z());
            if (lifted == 0 && d > 0.75) {
                double k = (d - 0.55) / d;
                fitter.go(fitter.person.x() + (p[0] - fitter.person.x()) * k, house.y(), fitter.person.z() + (p[1] - fitter.person.z()) * k, 1.3);
            } else {
                act = Act.BAG;
            }
            rest = 0.1f;
            return;
        }
        if (l.act() == Act.ARCH && !here) {
            double[] p = house.at(ARCH[0], ARCH[1]);
            if (Math.hypot(p[0] - fitter.person.x(), p[1] - fitter.person.z()) > 0.9) {
                act = Act.TALK;
                fitter.go(p[0], house.y(), p[1], 1.6);
                rest = 0.1f;
                return;
            }
        }
        line++;
        if (l.act() == Act.BAG && !bag && line != 2) {
            return; // they have it, and have looked into it by now
        }
        says(l.what(), l.act());
    }

    /** The bag goes up into their hands, and down again before whoever it is for. */
    private void carries(float dt) {
        boolean up = bag && act == Act.BAG && flies < 0 && topic == Topic.BAG;
        if (!up && lifted >= 1 && bag) {
            // It comes down where they hold it.
            double yaw = fitter.yaw(1);
            bagX = fitter.x(1) + Math.cos(yaw) * 0.55;
            bagZ = fitter.z(1) + Math.sin(yaw) * 0.55;
            bagYaw = (float) (yaw + Math.PI);
        }
        lifted = Math.clamp(lifted + (up ? dt : -dt) / 0.7f, 0f, 1f);
    }

    /** What their hands do while they say it, or wait. */
    private void hands() {
        if (lifted > 0.02f && bag || swing >= 0) {
            double[] at = swing >= 0 ? held() : bagAt();
            double yaw = fitter.yaw(1);
            double s = Math.sin(yaw) * 0.17;
            double c = Math.cos(yaw) * 0.17;
            fitter.hold(at[0] + s, at[1] + 0.36, at[2] - c, at[0] - s, at[1] + 0.36, at[2] + c);
            return;
        }
        boolean cleans = cleans();
        if (picked > 0 && (picked < 1 || !cleans)) {
            // They bend over the table for it, a hand on either side, and look at what they do.
            double[] at = spare(house, 1);
            double yaw = fitter.yaw(1);
            double s = Math.sin(yaw) * 0.16;
            double c = Math.cos(yaw) * 0.16;
            double[] t = house.at(SPARE[0], SPARE[1]);
            fitter.look(t[0], house.y() + OpeningView.TABLE, t[1]);
            fitter.hold(at[0] + s, at[1] + 0.14, at[2] - c, at[0] - s, at[1] + 0.14, at[2] + c);
            fitter.leans(0.6f * (picked < REACHES ? ease(picked / REACHES) : 1 - ease((picked - REACHES) / (1 - REACHES))));
            return;
        }
        fitter.leans(0);
        boolean speaks = fitter.speaks();
        switch (act) {
            case WIPE -> fitter.hands(cleans ? Hands.WIPE : Hands.TALK);
            case TAP -> fitter.hands(speaks ? Hands.TAP : Hands.REST);
            case RELIC -> {
                Condition.Place r = play.town.relic();
                fitter.point(r.x(), r.y() + 0.9, r.z());
            }
            case LIFTS -> {
                double[] at = lift();
                if (at == null) {
                    fitter.hands(Hands.TALK);
                } else {
                    fitter.point(at[0], house.y() + 1.6, at[1]);
                }
            }
            case HALL -> play.town.map.all(TownPlan.Kind.TOWN_HALL).stream().findFirst().ifPresentOrElse(b -> {
                double[] at = b.door();
                fitter.point(at[0], house.y() + 1.8, at[1]);
            }, () -> fitter.hands(Hands.TALK));
            case LEDGER -> {
                double[] at = house.at(Buildings.LEDGER[0], Buildings.LEDGER[1]);
                fitter.point(at[0], house.y() + 1.2, at[1]);
            }
            default -> fitter.hands(Hands.TALK);
        }
    }

    /** The nearest of the lifts. */
    private double[] lift() {
        double[] best = null;
        for (Lift l : play.town.map.lifts) {
            double[] at = {l.topX, l.topZ};
            if (best == null || Math.hypot(at[0] - bench[0], at[1] - bench[2]) < Math.hypot(best[0] - bench[0], best[1] - bench[2])) {
                best = at;
            }
        }
        return best;
    }

    /** They go back to their work, and what they hadn't got to can still be had from them. */
    private void leaves() {
        does = Does.NOTHING;
        act = Act.TALK;
        lifted = 0;
        swing = -1;
        fitter.release();
    }

    // ------------------------------------------------------------------ walking out

    private void walksOut() {
        outside = 0;
        lifted = 0;
        if (untold() == null || topic == Topic.WAY && line >= 3) {
            told.add(Topic.WAY);
            leaves(); // they have heard it all
            if (bag) {
                tells(FitterWords.leavesBag(Temper.NONE));
            }
            return;
        }
        left++;
        leftAt = play.air.age();
        if (temper == Temper.NONE) {
            long h = (play.fate.nr() * 7919L + (long) (leftAt * 60)) * 0x9E3779B97F4A7C15L ^ play.town.seed();
            h ^= h >>> 31;
            temper = Temper.values()[1 + (int) Math.floorMod(h * 0xBF58476D1CE4E5B9L >>> 17, 5L)];
        }
        does = Does.LEFT;
        after = 0;
        step = 0;
        act = Act.TALK;
        sorry = false;
    }

    /** For pictures and tests: how they are going to take it, and how it stands. */
    public void takesIt(String how) {
        temper = Temper.valueOf(how);
    }

    public boolean begun() {
        return !waits;
    }

    public String state() {
        return does + " " + temper + " told " + told + (topic == null ? "" : " at " + topic + " " + line) + (seated ? " seated" : "") + " left " + left + (hit ? " hit" : "") + (sorry ? " sorry" : "") + (bag ? String.format(java.util.Locale.ROOT, " bag %.1f off", Math.hypot(bagAt()[0] - play.player.x, bagAt()[2] - play.player.z)) : "")
                + (fitter() == null ? " (at their day)" : String.format(" %.1f off", distance()));
    }

    private void leaving(float dt) {
        after += dt;
        boolean throwing = bag && left == 1 && FitterWords.throwsBag(temper);
        String[] calls = FitterWords.walksOut(temper, next);
        if (distance() > 34) {
            leaves(); // nobody to call after any more
            return;
        }
        if (left > 1) {
            if (step == 0) {
                step = 9;
                tells(FitterWords.again(dice++));
                leaves();
            }
            return;
        }
        fitter.hands(temper == Temper.DEFEATED ? Hands.DROOP : lifted > 0 ? fitter.hands() : Hands.TALK);
        switch (step) {
            case 0 -> {
                tells(calls[0]);
                step = 1;
                if (temper == Temper.ANGRY || temper == Temper.WORRIED) {
                    if (throwing) {
                        lifted = 1; // snatched up on the way
                    }
                    double[] d = house.at(DOOR[0], DOOR[1]);
                    fitter.go(d[0], house.y(), d[1], 4.2);
                }
            }
            case 1 -> {
                boolean at = fitter.there() || after > 9;
                if (after > 1.8f && at) {
                    if (throwing) {
                        tells(FitterWords.leavesBag(temper));
                        swing = 0;
                        after = 0;
                        step = 2;
                    } else {
                        tells(calls[1]);
                        after = 0;
                        step = 3;
                    }
                }
            }
            case 2 -> {
                if (after > 2.1f) {
                    tells(calls[1]);
                    after = 0;
                    step = 3;
                }
            }
            case 3 -> {
                if (after > 3.4f) {
                    if (bag && !FitterWords.throwsBag(temper)) {
                        tells(FitterWords.leavesBag(temper));
                    }
                    after = 0;
                    step = 4;
                }
            }
            default -> {
                if (after > 2.6f) {
                    leaves();
                }
            }
        }
        if (swing >= 0) {
            swing += dt;
            if (lifted > 0 && swing >= LETS_GO) {
                throwsIt();
            }
            if (swing > FOLLOWS || !bag) {
                swing = -1;
            }
        }
        fitter.leans(swing < 0 ? 0 : swing < BACK ? 0.25f * ease(swing / BACK) : 0.25f + 0.35f * ease((swing - BACK) / (LETS_GO - BACK)));
        if (lifted > 0 && bag || swing >= 0) {
            hands();
        }
    }

    /** After them, to land a little short of where they are. */
    private void throwsIt() {
        double[] at = bagAt();
        double dx = play.player.x - at[0];
        double dz = play.player.z - at[2];
        double d = Math.max(0.1, Math.hypot(dx, dz));
        double far = Math.clamp(d - 1.3, 1.6, 8);
        double x = at[0];
        double z = at[2];
        double y = house.y();
        for (double on = 0; on < far; on += 0.4) {
            double g = play.town.folk.ground(at[0] + dx / d * on, y, at[2] + dz / d * on);
            if (Double.isNaN(g)) {
                break;
            }
            x = at[0] + dx / d * on;
            y = g;
            z = at[2] + dz / d * on;
        }
        System.arraycopy(at, 0, from, 0, 3);
        to[0] = x;
        to[1] = y;
        to[2] = z;
        flight = 0.3f + (float) Math.hypot(x - at[0], z - at[2]) * 0.075f;
        flies = 0;
        lifted = 0;
        bagYaw = (float) Math.atan2(dz, dx);
    }

    private void flying(float dt) {
        if (flies < 0) {
            return;
        }
        flies += dt;
        if (flies >= flight) {
            bagYaw = (float) bagAt()[3];
            bagX = to[0];
            bagY = to[1];
            bagZ = to[2];
            flies = -1;
            play.heard(Sound.LAND, bagX, bagY, bagZ, 0.8f, 1);
        }
    }

    // ------------------------------------------------------------------ afterwards

    /** Somebody they know comes by while they are at their table. */
    private void comesBy(float dt) {
        after += dt;
        if (after < 0.5f) {
            return;
        }
        after = 0;
        Person p = Fitter.who(play.town.folk);
        if (p == null || p.busy() || p.yields() || p.asleep() || p.talking() || !begun || play.down() || !indoors()) {
            return;
        }
        same(p);
        if (!begun || Math.hypot(p.x() - play.player.x, p.z() - play.player.z) > NEAR || Math.abs(p.y() - play.player.y) > 2 || play.town.standing().mood().ordinal() > 1 && !play.town.free()) {
            return;
        }
        double now = play.air.age();
        if (!hit && untold() != null && (left == 0 && resumed < TIMES || left == 1 && !back && now - leftAt < 900)) {
            fitter = Fitter.call(play.town.folk);
            if (fitter != null) {
                does = Does.TELLS;
                resumed++;
                quiet = 0;
                paused = false;
                here = false;
                says(left == 1 ? FitterWords.cameBack(temper) : FitterWords.resumes(dice++), Act.TALK);
                back |= left == 1;
            }
            return;
        }
        if (now - greeted > 240) {
            greeted = now;
            play.town.folk.calls(p, named(FitterWords.greets(temper, hit, sorry, untold() == null, dice++)));
        }
    }

    /** What they say when they are spoken to, or null for anybody else. */
    String greets(Person p) {
        if (!p.role().equals(Fitter.ROLE)) {
            return null;
        }
        same(p);
        if (fitter() != null && does == Does.TELLS) {
            return "Yes?";
        }
        greeted = play.air.age();
        String gift = begun ? gives() : null;
        return gift != null ? gift : named(FitterWords.greets(temper, hit, sorry, begun && untold() == null, dice++));
    }

    /** Now and then somebody they like gets something. */
    private String gives() {
        double now = play.air.age();
        if (hit && !sorry) {
            return null;
        }
        if (temper == Temper.AMUSED) {
            if (paid || play.own.deepest() > -60) {
                return null;
            }
            paid = true;
            play.own.bag.put(Item.coins(3));
            return FitterWords.gives(temper);
        }
        boolean likes = temper == Temper.WORRIED || temper == Temper.NONE && untold() == null || sorry;
        Item i = new Item(Kind.DRESSING);
        if (!likes || now - gave < GIVES_AGAIN || play.own.bagless() || !play.own.bag.fits(i)) {
            return null;
        }
        gave = now;
        play.own.stow(i);
        return FitterWords.gives(temper);
    }

    /** Puts together what one can say to them. False for anybody else. */
    boolean menu(Talk t) {
        if (!t.who.role().equals(Fitter.ROLE)) {
            return false;
        }
        Town town = play.town;
        if (begun && !sorry && (hit || temper != Temper.NONE && left > 0)) {
            t.choices.add(new Choice(FitterWords.sorry(hit), () -> {
                String f = FitterWords.forgives(temper, hit);
                sorry = true;
                town.menu();
                town.says(f);
            }));
        }
        for (Topic q : Topic.values()) {
            if (q == Topic.BLOOD && play.fate.hard() || q == Topic.WALL && !play.fate.hard()) {
                continue;
            }
            t.choices.add(new Choice(FitterWords.asks(q), () -> {
                String no = sorry || told.contains(q) ? null : FitterWords.notAtOnce(temper);
                if (no != null && asked.add(q)) {
                    town.says(no);
                    return;
                }
                told.add(q);
                if (topic == q) {
                    topic = null;
                }
                town.says(FitterWords.answers(q));
            }));
        }
        t.choices.add(new Choice("That's all.", town::leave));
        return true;
    }

    private static float ease(float t) {
        t = Math.clamp(t, 0f, 1f);
        return t * t * (3 - 2 * t);
    }

    // ------------------------------------------------------------------ keeping

    void write(DataOutput out) throws IOException {
        out.writeInt(1);
        out.writeBoolean(seated);
        out.writeBoolean(fit < 0);
        out.writeBoolean(does == Does.TELLS || does == Does.LEFT);
        out.writeBoolean(next);
        out.writeUTF(before);
        out.writeBoolean(begun);
        out.writeUTF(topic == null ? "" : topic.name());
        out.writeInt(does == Does.TELLS && fitter() != null && fitter.speaks() ? Math.max(0, line - 1) : line); // cut short, it is said again
        topics(out, told);
        topics(out, asked);
        out.writeInt(left);
        out.writeDouble(leftAt);
        out.writeBoolean(back);
        out.writeInt(resumed);
        out.writeUTF(temper.name());
        out.writeInt(whose);
        out.writeBoolean(hit);
        out.writeBoolean(sorry);
        out.writeBoolean(paid);
        out.writeDouble(gave);
        out.writeInt(dice);
        out.writeBoolean(bag);
        out.writeBoolean(filled);
        double[] at = flies >= 0 ? to : new double[]{bagX, bagY, bagZ};
        for (double v : at) {
            out.writeDouble(v);
        }
        out.writeFloat(bagYaw);
        out.writeBoolean(third);
    }

    private static void topics(DataOutput out, Set<Topic> of) throws IOException {
        out.writeInt(of.size());
        for (Topic t : of) {
            out.writeUTF(t.name());
        }
    }

    private static void topics(DataInput in, Set<Topic> of) throws IOException {
        of.clear();
        for (int n = in.readInt(); n > 0; n--) {
            of.add(Topic.valueOf(in.readUTF()));
        }
    }

    void read(DataInput in, TownMap map) throws IOException {
        in.readInt();
        boolean sat = in.readBoolean();
        boolean on = in.readBoolean();
        does = in.readBoolean() ? Does.TELLS : Does.NOTHING;
        next = in.readBoolean();
        before = in.readUTF();
        begun = in.readBoolean();
        String t = in.readUTF();
        topic = t.isEmpty() ? null : Topic.valueOf(t);
        line = in.readInt();
        topics(in, told);
        topics(in, asked);
        left = in.readInt();
        leftAt = in.readDouble();
        back = in.readBoolean();
        resumed = in.readInt();
        temper = Temper.valueOf(in.readUTF());
        whose = in.readInt();
        hit = in.readBoolean();
        sorry = in.readBoolean();
        paid = in.readBoolean();
        gave = in.readDouble();
        dice = in.readInt();
        bag = in.readBoolean();
        filled = in.readBoolean();
        bagX = in.readDouble();
        bagY = in.readDouble();
        bagZ = in.readDouble();
        bagYaw = in.readFloat();
        third = in.readBoolean();
        Building b = map.headquarters();
        if (b == null) {
            does = Does.NOTHING;
            return;
        }
        house(b);
        fit = -1;
        view = 1;
        seat = 0;
        seated = false;
        if (sat) {
            // They sit where they sat; and if the helmet wasn't on yet, it is put on them now.
            sits();
            fit = on ? -1 : 0;
            waits = true;
            dark = 1;
            rest = 2;
        } else if (does == Does.TELLS) {
            waits = false;
            does = Does.NOTHING; // they pick it up again as soon as one is near them
            resumed = Math.min(resumed, TIMES - 1);
        }
    }
}
