package com.example.abyss.play;

import com.example.abyss.entity.BlockRaycast;
import com.example.abyss.build.Cubes;
import com.example.abyss.build.Furnish;
import com.example.abyss.build.Overgrowth;
import com.example.abyss.build.Work;
import com.example.abyss.build.Works;
import com.example.abyss.entity.Body;
import com.example.abyss.entity.Player;
import com.example.abyss.item.Bag;
import com.example.abyss.item.Belongings;
import com.example.abyss.item.Dealings;
import com.example.abyss.item.Device;
import com.example.abyss.item.Finds;
import com.example.abyss.item.Item;
import com.example.abyss.item.Journal;
import com.example.abyss.item.Creature;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Ledger;
import com.example.abyss.item.Party;
import com.example.abyss.item.Loose;
import com.example.abyss.item.Lying;
import com.example.abyss.item.Injuries;
import com.example.abyss.item.Numbers;
import com.example.abyss.light.Lights;
import com.example.abyss.life.Cut;
import com.example.abyss.life.Below;
import com.example.abyss.item.Remains;
import com.example.abyss.item.Stuff;
import com.example.abyss.life.Doors;
import com.example.abyss.life.Folk;
import com.example.abyss.life.Gates;
import com.example.abyss.life.Visitor;
import com.example.abyss.life.Heap;
import com.example.abyss.life.Person;
import com.example.abyss.life.Senses;
import com.example.abyss.life.Things;
import com.example.abyss.mob.Pit;
import com.example.abyss.settings.Keys;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.edit.Habit;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.island.TownMap;
import com.example.abyss.world.power.Powers;
import com.example.abyss.world.voxel.VoxelType;

import java.io.DataInput;
import java.io.DataInputStream;
import java.io.DataOutput;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * What a player does with the things of the world: looks at them, takes them up, carries, uses and puts them down. Everything
 * lasting that comes of a click goes through a method here, with who did it: later those become requests to a host
 * ({@code docs/game/multiplayer.md}). How it looks is {@link PlayView}'s. Main thread only.
 */
public final class Play {

    /** How far a player's hands reach, from the eyes. */
    public static final float REACH = 3.4f;
    /** How long, in seconds, somebody seen from outside turns to what they do something with. */
    public static final float FACES = 0.5f;
    /** Seconds it takes to put an augment on, held against the chest. */
    static final float PUT_ON = 2.6f;
    private static final float THROW = 5.5f;
    /** The pointer has to have gone this many slots with the button down for letting go to lay a thing down. */
    private static final double DRAGGED = 0.5;
    /** How far they can walk from a chest or a trader and still be at it. */
    private static final double LEAVES = 3;
    private static final double FUSE = 4;
    private static final float KEG_BLAST = 5.2f;
    /** How long poured water stands, and how high at most. */
    private static final int COLUMN_TALL = 48;
    static final double COLUMN_WIDE = 1.35;
    /** How far a rope gets down in a tick, in blocks. */
    private static final int ROPE_FALLS = 3;
    private static final double ROPE_REACH = 0.8;
    /** Whose blood is in a relic; there is one player so far. */
    static final String ME = "delver";
    /** How wide a portable relic is, from its middle, and how far before it they are made again. */
    private static final double SMALL_RELIC = 0.3;
    private static final double BEFORE_RELIC = 1.1;
    /** How far round a blow growth comes off something that was built: with a blade, and without. */
    private static final double CUTS = 0.95;
    private static final double TEARS = 0.5;
    /** Further off than this no body falls. */
    private static final double NEAR = 160;
    /** How wide the town's blood relic is, from its middle. */
    private static final double RELIC = 0.55;
    /** How long a wall can be to be streamed through, and how fast that goes. */
    private static final int STREAM = 7;
    private static final float STREAM_SPEED = 9;

    final World world;
    final Player player;
    final Air air;
    final Powers powers;

    public final Belongings own = new Belongings();
    /** Other delvers down there. */
    public final Others others = new Others(this);
    public final Keepers keepers = new Keepers(this);
    /** Their knowledge book, how it is being read, and the one kept in the village, one for the world. */
    /** How many people the world was made for. */
    public final Party party;
    public final Journal book = new Journal(ME);
    public final Reading reading = new Reading(book);
    /** The book of this world: for leaving it, having it stand still, and the settings. */
    public final WorldBook worldBook = new WorldBook();
    public final Journal master = new Journal("");
    /** What they see happen, and so what goes into the book. */
    final Witness witness = new Witness(this);
    /** What they have sold, to whom, and what the hall keeps for them: one for the whole party. */
    public final Dealings dealings = new Dealings();
    public final Lying lying = new Lying(Things::size);
    public final Finds finds;
    public final List<Device> devices = new ArrayList<>();
    /** The bodies the player left, each where it fell. */
    public final List<Remains> fallen = new ArrayList<>();
    /** How their body fares. */
    final Condition body = new Condition(this);
    /** Who they are, who was before them, and what dying takes. */
    public final Fate fate;
    /** How they began, and what whoever gave them their helmet makes of them. */
    public final Opening opening;
    final Drop drop = new Drop(this);
    /** What can be heard of what they do besides what the world makes heard. */
    public Heard ears = (s, x, y, z, loud, pitch) -> { };
    /** Everything that was built. */
    public final Works works;
    /** How ropes hang that are set up. */
    final Hung hung = new Hung(this);
    /** They, building. */
    final Building building = new Building(this);
    /** The rooms that are closed, and what grows on the rest. */
    final Homes homes;
    public final Overgrowth overgrowth;
    /** What grows over the dead. */
    final Shrouds shrouds = new Shrouds(this);
    static final String TEAR = "tear at what grows over it";

    /** What is laid out in front of the player, or null. */
    Spread spread;
    Aim aim;
    /** What was found near, this tick. */
    List<Finds.Find> near = List.of();
    private String note = "";
    private double noteUntil;
    /** Seconds since the last blow began, and how long it takes. */
    float swung = 9;
    /** When this blow was thrown back, by the same clock, or -1. */
    float bounced = -1;
    float swing = 0.5f;
    private boolean landed = true;
    /** What they do with a sword. */
    public final Blade blade = new Blade(this);
    /** What they shoot and throw. */
    public final Aiming aiming = new Aiming(this);
    /** What they do with artifacts, and what goes on because of it. */
    public final Arts arts;
    public final Grown grown = new Grown(this);
    /** The left button has done its work: it has to be let go of before it does anything else. */
    private boolean spent;
    /** How long an augment has been held to the chest. */
    float putting;
    /** Held up to be looked at closely. */
    boolean examining;
    final Charge mist = new Charge(14, 40);
    final Charge quiet = new Charge(60, 90);
    /** Their lights, and how they sleep. */
    final Glow glow = new Glow(this);
    final EarlyMap map = new EarlyMap(this);
    final Sleep sleep = new Sleep(this);
    final Fires fires = new Fires(this);
    /** What is heard of their things. */
    private final Handling handling = new Handling(this);
    private float cooling;
    float doored;
    private float streams;
    private double clock;
    /** A block being hewn at, and how much of it is gone. */
    private long hewn;
    private float hewnSo;
    private int slow;
    /** What they have, in the order they came by it: the wheel goes through it. */
    private final List<Item> order = new ArrayList<>();
    private double speed;
    /** Their dealings with the town; null until its people are there. */
    Town town;
    /** What people left below, and they with it; null until it is known what there is. */
    Ruins ruins;
    /** The doors down there that lead somewhere else, and they through them; null as long. */
    public Doorways ways;
    /** They, as what lives below meets them; null until there is anything. */
    Prey prey;
    /** Whether what is on the pointer is turned a quarter round, to go into the bag so. */
    boolean turned;

    /**
     * Where what is on the pointer came from.
     *
     * @param own   whether it was theirs before
     * @param place where in a grid it lay, or null
     * @param spot  or which place beside one, or null
     * @param owed  whether it is a theft once it stays with them: laid back, nothing has happened
     */
    private record Origin(boolean own, Bag.Place place, Spread.Spot spot, boolean owed) {
    }

    private Origin origin;

    /** The button that took something up, and where: let go of it elsewhere, and the thing is laid down there. */
    private record Drag(boolean left, double u, double v) {
    }

    private Drag drag;

    /** In a world made for one. */
    public Play(World world, Player player, Air air, Powers powers, long seed) {
        this(world, player, air, powers, seed, Party.ALONE);
    }

    public Play(World world, Player player, Air air, Powers powers, long seed, Party party) {
        this.party = party;
        this.world = world;
        this.player = player;
        arts = new Arts(this); // it takes the player as they are
        this.air = air;
        this.powers = powers;
        finds = new Finds(seed, party);
        fate = new Fate(seed);
        opening = new Opening(this);
        player.gifts.climbs = this::climbs;
        player.gifts.grips = (x, y, z, out) -> prey != null && prey.pit.grip(x, y, z, out);
        Ledger.begin(master, false);
        own.bag.put(Item.coins(Numbers.FIRST_COINS));
        own.bag.put(new Item(Kind.LAMP));
        own.bag.put(new Item(Kind.KNIFE));
        own.pouch.back(Numbers.FIRST_STUFF);
        works = new Works(world, new Works.Events() {
            @Override
            public void changed(int x, int y, int z) {
                powers.changed(x, y, z);
            }

            @Override
            public void fell(Work w) {
                Play.this.fell(w);
            }

            @Override
            public boolean inTheWay(double x, double y, double z) {
                return Math.abs(player.x - x) < Player.HALF_WIDTH + 0.13 && Math.abs(player.z - z) < Player.HALF_WIDTH + 0.13 && y > player.y - 0.12 && y < player.y + player.height + 0.12;
            }

            @Override
            public void rides(Work lift, int up) {
                if (Furnish.rides(lift, player.x, player.y, player.z)) {
                    player.y += up * 0.25;
                }
            }
        });
        homes = new Homes(world, works);
        arts.begins();
        overgrowth = new Overgrowth(works, c -> homes.at(Cubes.x(c), Cubes.y(c), Cubes.z(c)));
    }

    /** Something is heard somewhere. */
    public interface Heard {
        void at(com.example.abyss.sound.Sound s, double x, double y, double z, float loud, float pitch);
    }

    public void heard(com.example.abyss.sound.Sound s, double x, double y, double z, float loud, float pitch) {
        ears.at(s, x, y, z, loud, pitch);
    }

    /** The people of the town are there. */
    public void arrive(Folk folk, long seed) {
        town = new Town(this, folk, seed);
        others.arrive(seed);
        arts.meets(folk);
        folk.strews(blade.strewn);
        folk.gates(new Gates(works, overgrowth, (s, x, y, z, loud) -> heard(s, x, y, z, loud, 1)));
    }

    public boolean arrived() {
        return town != null;
    }

    /** From now on what is in the shelters and abandoned places below can be opened and taken. */
    public void below(Below below) {
        ruins = new Ruins(this, below);
        below.lives = keepers::burns;
        finds.also(this::lying);
        powers.keepOff(below.near::keeps);
        ways = new Doorways(this, below);
        powers.keepOff((x, y, z) -> com.example.abyss.world.gen.places.Elsewhere.in(x));
    }

    /** From now on creatures live down there, and meet them. */
    public void meets(Pit pit) {
        prey = new Prey(this, pit);
        arts.meets(pit);
        finds.also(this::lying);
    }

    /** What lies about that wasn't scattered: in what people have left down there, and where creatures live. */
    private List<Finds.Find> lying() {
        List<Finds.Find> left = ruins == null ? List.of() : ruins.lying();
        return prey == null ? left : prey.pit.lying(player.x, player.y, player.z, left);
    }

    /** What lives below; null before {@link #meets}. */
    public Pit pit() {
        return prey == null ? null : prey.pit;
    }

    /** How much of their light is left, with wings before it. */
    float dims() {
        return prey == null ? 1 : prey.dims;
    }

    /** The lights there were when they were last worked out. */
    Lights burning() {
        return burning;
    }

    /** Whether it is known what people left below, and with it what of that was opened. */
    public boolean knowsBelow() {
        return ruins != null;
    }

    /** The people of the town, once they are there. */
    public Folk folk() {
        return town.folk;
    }

    /** Who they are to the people. */
    public Visitor visitor() {
        return town;
    }

    // What pictures are set up with.

    /** How many things are in something that nobody has been at. */
    public static int holds(long seed, com.example.abyss.world.gen.island.TownMap.Fixture f) {
        return Fill.of(seed, f, 0).size();
    }

    /** Where the nearest thing on a table lies. */
    public double[] laid(double x, double z) {
        return town.laid().stream().min((a, b) -> Double.compare(Math.hypot(a.x() - x, a.z() - z), Math.hypot(b.x() - x, b.z() - z)))
                .map(l -> new double[]{l.x(), l.y() + 0.1, l.z()}).orElse(new double[]{x, player.y, z});
    }

    /** All is well between them and the town again. */
    public void clean() {
        town.leave();
        town.standing().settle();
        town.folk.settled(town);
    }

    /** They take something from a pile near a place. */
    public void rob(double x, double z, double within) {
        town.heaps().stream().filter(h -> h.near(x, z, within) && h.left() > 0).findFirst().ifPresent(town::take);
    }

    /** They have done enough to be hunted for it. */
    public void wanted() {
        for (int i = 0; i < 3; i++) {
            town.folk.crime(town, Folk.Crime.KILLING, 0, player.x, player.y, player.z, null);
        }
    }

    /** Whether somebody has stopped them to settle what they did. */
    public boolean stopped() {
        return town.talk != null && town.talk.arrest;
    }

    /** Whether they lie on the ground, knocked out, or are dead: whatever is asked of them until they wake is let go by. */
    public boolean down() {
        return body.away() || sleep.on() || town != null && town.down();
    }

    /** Whether they are to be seen from outside, whichever way they like it. */
    public boolean outside() {
        return body.outside() || sleep.on();
    }

    /** Whether they are dead and look where to wake. */
    public boolean choosing() {
        return body.stage == Condition.Stage.CHOOSING;
    }

    /** The next place to wake at, or the one before; the one with a number; and there. */
    public void turnTo(int step) {
        body.choose(step);
    }

    public void pick(int nr) {
        body.pick(nr);
    }

    public void wake() {
        body.wake();
    }

    /** Whether what is open is a body of theirs. */
    public boolean overBody() {
        return spread != null && spread.of == Spread.Of.FALLEN;
    }

    /** Whoever was there before them wrote a book: it is no thing to carry, what is in it goes into theirs. Whether it was one. */
    private boolean reads(Remains r, Item i) {
        Fate.Gone g = fate.writer(r, i);
        if (g == null) {
            return false;
        }
        r.takes(i, 1);
        fate.reads(this, g);
        say("You put what " + g.name + " wrote into your own book.");
        return true;
    }

    /** Takes back everything on the body that is open: into the hands, onto the hooks and on as it was where they have nothing there, the rest into the bag as far as there is room. */
    public void takeAll() {
        if (!overBody() || own.lifted != null) {
            return;
        }
        Remains r = (Remains) spread.whose;
        Fate.Gone whose = fate.whose(r);
        boolean read = false;
        for (Item i : r.all()) {
            read |= reads(r, i);
        }
        int broken = own.injuries.arms(Injuries.State.BROKEN);
        if (own.hand == null && r.hand != null && holds(r.hand.kind(), broken)) {
            own.hand = r.hand;
            r.hand = null;
        }
        while (own.hooks.size() < Numbers.HOOKS && !r.hooks.isEmpty()) {
            own.hooks.add(r.hooks.removeFirst());
        }
        for (Kind.Part p : Kind.Part.values()) {
            Item i = r.clothed(p);
            if (i != null && own.clothed(p) == null) {
                r.takes(i, 1);
                own.dress(i);
            }
        }
        boolean all = true;
        for (Item i : r.all()) {
            int n = Math.min(i.count(), own.bag.space(i));
            if (n > 0) {
                Item got = r.takes(i, n);
                if (got != null) {
                    own.pocket(got);
                }
            }
            all &= n == i.count();
        }
        say(!all ? "There is no room for the rest." : whose == null ? "You have it all again." : read ? "You have all of it, and what " + whose.name + " knew." : "You have all that " + whose.name + " had.");
        r.pouch.into(own.pouch);
        relay();
    }

    // For pictures.

    /** Where the town's relic is, and which way one steps out of it. */
    public double[] relic() {
        Condition.Place p = town.relic();
        return new double[]{p.x(), p.y(), p.z(), p.yaw()};
    }

    public double[] fallen(int nr) {
        Remains r = fallen.get(nr);
        return new double[]{r.x, r.y, r.z};
    }

    /** Kills them. */
    public void kill(String how) {
        body.die(how);
    }

    /** They sell somebody something they have. */
    public void sells(Person p, Item i) {
        new Shop(p, town).sell(i, true);
    }

    public void dies() {
        body.die("You fell.");
    }

    /** Somebody who died there long enough ago. */
    public void lays(double x, double y, double z, float yaw, double grown) {
        Belongings had = new Belongings();
        had.hand = new Item(Kind.JOINT_PICK);
        had.hooks.add(new Item(Kind.LAMP));
        Remains r = Remains.of(had, x, y, z, yaw, air.age(), "You fell.");
        com.example.abyss.world.edit.Regrowth.Cover c = powers.covers((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
        r.grows -= c == null ? 0 : grown * c.seconds();
        r.seen = 9;
        fallen.add(r);
    }

    /** A keg of powder stands there with its fuse lit: for a clip. */
    public void fuses(double x, double y, double z) {
        devices.add(new Device(new Item(Kind.POWDER), x, y, z, 0, air.age(), 0));
    }

    /** Their body lies somewhere else. */
    public void lies(double x, double y, double z) {
        fallen.getLast().teleport(x, y, z);
    }

    public void feels(float heat, float drowning) {
        body.heat = heat;
        body.drowning = drowning;
    }

    /** Makes them so cold, and so wet, 0 to 1; it goes on from there by where they are. */
    public void chills(float cold, float wet) {
        body.chill.cold = cold;
        body.chill.wet = wet;
        body.chill.air = cold;
    }

    /** Puts them down on their feet: for pictures. */
    public void stands() {
        player.onGround = true;
    }

    /** Has them winding thread round something: for pictures. */
    public void winding(Injuries.Part p) {
        mender.midway(p);
    }

    /** Lays a hand of theirs on what is hurt worst, or takes it off: for pictures. */
    public void tends(boolean on) {
        mender.part = own.injuries.needs(true);
        mender.lies = on && mender.part != null ? 1 : 0;
    }

    /** How cold they are, and how wet, 0 to 1. */
    public float cold() {
        return body.chill.cold;
    }

    public float wet() {
        return body.chill.wet;
    }

    /** As if they had never died. */
    public void alive() {
        body.stage = Condition.Stage.ALIVE;
        body.heat = body.drowning = 0;
        body.chill.clear();
        fallen.clear();
    }

    /** How far over they throw themselves against what holds them, -1 to their left to 1. */
    public float twists() {
        return prey == null ? 0 : prey.sway();
    }

    /** How far they lie, bound in silk, 0 to 1; and how far their eyes are then from where they would be. */
    public float laid() {
        return prey == null ? 0 : prey.laid();
    }

    public void laidEyes(double[] out) {
        prey.eyes(out);
    }

    /** How far a fall that hurt them has their eyes down, in blocks, and their head, in degrees. */
    public float crashDips(float alpha) {
        return body.crash.dips(alpha);
    }

    public float crashNods(float alpha) {
        return body.crash.nods(alpha);
    }

    /** How much the view sways with a broken head, 0 to 1. */
    public float sways() {
        return body.sways();
    }

    /** They are dead: whatever they were at is over. */
    void leaves() {
        close();
        if (building.on) {
            building.toggle();
        }
        if (town != null) {
            town.leave();
        }
        if (prey != null) {
            prey.pit.forget(prey);
        }
        powers.letGo();
        examining = false;
        putting = 0;
        player.gifts.streaming = false;
        quiet.set(false);
        mist.set(false);
    }

    /** Where they can wake. */
    List<Condition.Place> places() {
        List<Condition.Place> all = new ArrayList<>();
        if (fate.hard()) {
            return all;
        }
        if (town != null && fate.linked()) {
            all.add(town.relic());
        }
        for (Device d : devices) {
            if (d.kind() == Kind.BLOOD_RELIC && d.item.knows(fate.me()) && rooted(d) >= 1) {
                double[] at = before(d);
                if (at != null) {
                    all.add(new Condition.Place(Layer.forY((int) Math.floor(d.y)).displayName() + ", " + Math.max(0, Math.round(-d.y)) + " down", at[0], at[1], at[2], (float) at[3]));
                }
            }
        }
        return all;
    }

    /** How far a blood relic that was set down has taken root, 0 to 1. */
    double rooted(Device d) {
        return Math.clamp((air.age() - d.since) / Numbers.ROOTS, 0, 1);
    }

    /** Where there is room to stand by a relic, first on the side they set it down from; and away from it. Null if there is none. What isn't loaded is believed to be as it was. */
    double[] before(Device d) {
        for (int k = 0; k < 16; k++) {
            double a = d.yaw + (k % 2 == 0 ? k / 2 : -(k + 1) / 2) * Math.PI / 8;
            double x = d.x + Math.cos(a) * BEFORE_RELIC;
            double z = d.z + Math.sin(a) * BEFORE_RELIC;
            if (world.getBlock((int) Math.floor(x), (int) Math.floor(d.y), (int) Math.floor(z)) == World.UNLOADED) {
                return new double[]{x, d.y, z, a};
            }
            for (double up = 0.75; up > -1.1; up -= 0.25) {
                if (!Body.overlapsSolid(world, x - 0.3, d.y + up + 0.05, z - 0.3, x + 0.3, d.y + up + Player.HEIGHT, z + 0.3)
                        && Body.overlapsSolid(world, x - 0.3, d.y + up - 0.25, z - 0.3, x + 0.3, d.y + up, z + 0.3)) {
                    return new double[]{x, d.y + up, z, a};
                }
            }
        }
        return null;
    }

    /** Whether what is hurt gets well where they are. */
    boolean restful() {
        return town != null && town.restful() || homes.home() || keepers.restful();
    }

    Homes homes() {
        return homes;
    }

    final Mender mender = new Mender(this);

    /** They hold the key of what has grown into them; call it for as long as they do. */
    public void holds() {
        grown.holds();
    }

    /** How dull everything sounds to them, 0 to 1. */
    public float dulled() {
        return down() ? 0 : own.injuries.dulls();
    }

    /** Whether something of theirs is getting well just now. */
    boolean mends() {
        return !down() && body.resting() && own.injuries.any();
    }

    /** They are in a layer for the first time. */
    void entered(Layer l) {
        book.been(l);
    }

    /** What their arms can't hold any more falls. */
    void grips() {
        int broken = own.injuries.arms(Injuries.State.BROKEN);
        if (own.hand != null && !holds(own.hand.kind(), broken)) {
            Item i = own.hand;
            own.hand = null;
            toss(i, 0.5f);
            say(broken > 1 ? "You can't hold anything." : "You can't hold that with one arm.");
            relay();
        }
    }

    private static boolean holds(Kind k, int broken) {
        return broken == 0 || broken == 1 && Things.of(k).grip() != Things.Grip.ARMS;
    }

    // ------------------------------------------------------------------ telling the player something

    void say(String what) {
        note = what;
        noteUntil = clock + 4;
    }

    public String note() {
        return clock < noteUntil ? note : "";
    }

    /** They lie down to sleep, if they can here. */
    public void sleep() {
        if (!down() && !opening.seated()) {
            close();
            sleep.lie();
        }
    }

    /** Gives them one of the lights, burning, for a picture; or with no such name puts all of that away. */
    public void lit(String what) {
        glow.show(what);
    }

    /** They cover their light, or open it again. */
    public void cover() {
        if (!down() && !arts.covers()) {
            glow.cover();
        }
    }

    /** Whether nothing outside can make them out: they stand in a dark of their own. */
    public boolean hidden() {
        return glow.hidden() || mist.on || grown.slipped();
    }

    /** Frightens whatever lives near a place. */
    interface Startling {
        void startles(double x, double y, double z, double within);
    }

    private Startling startling = (x, y, z, within) -> { };

    /** Told of what goes on where they set it up. */
    public interface GoesOn {
        void goes(com.example.abyss.sound.Sound s, int which, double x, double y, double z);
    }

    public void goesOn(GoesOn to) {
        handling.goesOn(to);
    }

    /** Whether they have the quiet out of its jar. */
    public boolean still() {
        return quiet.on;
    }

    /** Told of what they do that is heard. */
    public interface Hears {
        void heard(Cue cue, double x, double y, double z);
    }

    /** Told of what of theirs burns near by: a flare, or a torch. */
    public interface Burns {
        void burns(boolean flare, int which, double x, double y, double z);
    }

    Hears hears = (cue, x, y, z) -> { };

    public void hears(Hears to) {
        hears = to;
    }

    public void burning(Burns to) {
        glow.burning(to);
    }

    /** Whether it is a flare that burns. */
    boolean burns(Loose l) {
        return glow.burns(l);
    }

    void startles(double x, double y, double z, double within) {
        startling.startles(x, y, z, within);
    }

    private Lights burning;
    final Lights.Lit into = new Lights.Lit();
    private float lit = 1;
    private int litAt = -99;

    /** How light it is where they are, 0 to 1. */
    public float lit() {
        if (slow - litAt > 5 || slow < litAt) {
            litAt = slow;
            float open = com.example.abyss.life.Life.open(world, player.x, player.y, player.z);
            lit = glow.dark ? 0 : Senses.lit(burning, into, com.example.abyss.world.air.Day.light(air.now()), open, player.x, player.y, player.z);
        }
        return lit;
    }

    /** From how far off their light gives them away. */
    public float glare() {
        return Math.max(glow.glare(), arts.handy.glare());
    }

    /** The dark they carry about, for the picture: where its middle is, and how far it goes; nothing for 0. */
    public void darkness(float[] out, float alpha) {
        out[0] = (float) player.lerpX(alpha);
        out[1] = (float) player.lerpY(alpha) + 1;
        out[2] = (float) player.lerpZ(alpha);
        out[3] = glow.dark ? Numbers.DARK_FAR : 0;
    }

    /** Rock-sight Lanterns that burn near, for the picture: where each is and how far it goes, four numbers each. Says how many. */
    public int glass(float[] out, float alpha) {
        return glow.rocksight.lanterns(out, alpha);
    }

    /** What the Early Map shows over the place while it is unrolled, seen from the camera. */
    public void ahead(com.example.abyss.render.SmallCubes to, double x, double y, double z) {
        if (map.open()) {
            map.fill(to, x, y, z, 0.25f + 0.75f * lit());
        }
    }

    /** Has the map unrolled, all of it at once, for a picture. */
    public void unroll() {
        if (!map.open()) {
            map.turn();
        }
        map.settle();
    }

    /** Has the light of theirs gone all its way, for a picture. */
    public void settleGlass() {
        glow.rocksight.settle();
    }

    /** Whether there is water at a place. */
    boolean wet(double x, double y, double z) {
        int id = world.getBlock((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
        return id == VoxelType.WATER.ordinal() || id == VoxelType.FALLING_WATER.ordinal();
    }

    void knows(Kind k) {
        learn(k);
    }

    /** Something of theirs is another from now on, and keeps its place among what they have. */
    void becomes(Item was, Item now) {
        if (was != now && own.becomes(was, now)) {
            order.replaceAll(i -> i == was ? now : i);
        }
    }

    void learn(Kind k) {
        if (own.learn(k)) {
            say("Now you know: " + k.label + ". " + k.does);
        }
    }

    // ------------------------------------------------------------------ time

    public void tick(float dt) {
        clock += dt;
        swung += dt;
        cooling = Math.max(0, cooling - dt);
        doored = Math.max(0, doored - dt);
        speed = Math.sqrt(player.vx * player.vx + player.vy * player.vy + (double) player.vz * player.vz);
        gifts(dt);
        mender.tick(dt);
        body.tick(dt);
        if (prey != null) {
            prey.gifts();
        }
        if (!body.away()) {
            witness.tick(dt);
        }
        if (++slow % 10 == 0) {
            grips();
            undermined();
            loosened();
        }
        for (Remains r : fallen) {
            if (Math.abs(r.x - player.x) < NEAR && Math.abs(r.y - player.y) < NEAR && Math.abs(r.z - player.z) < NEAR) {
                r.settle(world, dt);
            }
        }
        if (town != null && !body.away()) {
            Condition.Place p = town.relic();
            if (!fate.hard()) {
                aside(p.x(), p.y(), p.z(), RELIC);
            }
            for (Device d : devices) {
                if (d.kind() == Kind.BLOOD_RELIC) {
                    aside(d.x, d.y, d.z, SMALL_RELIC);
                }
            }
        }
        if (!landed && swung > swing * 0.4f) {
            landed = true;
            land();
        }
        blade.tick(dt);
        aiming.tick(dt);
        arts.tick(dt);
        grown.tick(dt);
        lying.tick(world, dt, player.x, player.y, player.z, player.ground, air.time());
        if (prey != null) {
            prey.tick(dt);
        }
        near = finds.near(player.x, player.y, player.z, speed);
        for (int i = devices.size() - 1; i >= 0; i--) {
            Device d = devices.get(i);
            switch (d.kind()) {
                case ENDLESS_ROPE, COIL, GRAPNEL -> falls(d);
                case POWDER -> burns(d);
                default -> {
                }
            }
        }
        through();
        if (ways != null) {
            ways.tick(dt);
        }
        mist.tick(dt);
        quiet.tick(dt);
        glow.tick(dt);
        map.tick(dt);
        sleep.tick(dt);
        works.tick(dt);
        homes.tick(player.x, player.y + 1, player.z, dt);
        if (homes.closed(player.x, player.y + 1, player.z)) {
            body.rested(); // it is said here
            say("Closed all round. This is a place to rest and get well.");
        }
        overgrowth.tick(air.age(), player.x, player.y, player.z);
        shrouds.tick();
        for (Work w : works.all()) {
            if (w.sort == Work.Sort.LIFT && works.moves(w) && Math.hypot(player.x - w.ax, player.z - w.az) > 5) {
                works.halt(w); // nobody is there to crank it
            }
        }
        if (town != null) {
            others.tick(dt);
            keepers.tick(dt);
            fires.tick(dt);
            town.tick(dt);
        }
        opening.tick(dt);
        drop.tick(dt);
        handling.tick(dt);
        if (spread != null && spread.of != Spread.Of.OWN && (Math.hypot(player.x - spread.x, player.z - spread.z) > LEAVES || Math.abs(player.y - spread.y) > LEAVES)) {
            close();
        }
    }

    /** Nobody walks through something round that stands there: they are moved out of it. */
    private void aside(double x, double y, double z, double r) {
        double ox = player.x - x;
        double oz = player.z - z;
        double d = Math.hypot(ox, oz);
        double out = r + Player.HALF_WIDTH - d;
        if (out <= 0 || player.y > y + 1.9 || player.y + player.height < y || player.flying || player.noclip) {
            return;
        }
        double nx = player.x + (d < 1e-3 ? 1 : ox / d) * out;
        double nz = player.z + (d < 1e-3 ? 0 : oz / d) * out;
        if (!Body.overlapsSolid(world, nx - 0.3, player.y + 0.05, nz - 0.3, nx + 0.3, player.y + player.height, nz + 0.3)) {
            player.x = nx;
            player.z = nz;
        }
    }

    /** What they can do by what they wear and hold. */
    private void gifts(float dt) {
        var g = player.gifts;
        double age = air.age();
        g.sacs = own.growth(Kind.FLOATER_SACS, age);
        g.membrane = own.growth(Kind.GLIDER_MEMBRANE, age);
        g.grip = own.growth(Kind.LIMPET_GRIP, age);
        g.roots = own.growth(Kind.HEARTWOOD, age);
        g.anchored = (own.hand != null && own.hand.kind() == Kind.BREATH_ANCHOR || own.held(Kind.BREATH_ANCHOR) != null) && !down();
        grown.gifts();
        if (g.streaming) {
            streams -= dt;
            boolean out = !Body.overlapsSolid(world, player.x - 0.3, player.y, player.z - 0.3, player.x + 0.3, player.y + 1.8, player.z + 0.3);
            if (streams < -1.5f || streams < 0 && out) {
                g.streaming = false;
                player.vx *= 0.3f;
                player.vy *= 0.3f;
                player.vz *= 0.3f;
            }
        }
    }

    /** A find whose floor was dug away falls like anything else. */
    private void undermined() {
        for (Finds.Find f : List.copyOf(near)) {
            int at = world.getBlock((int) Math.floor(f.x()), (int) Math.floor(f.y() + 0.1), (int) Math.floor(f.z()));
            boolean free = !Body.overlapsSolid(world, f.x() - 0.1, f.y() - 0.4, f.z() - 0.1, f.x() + 0.1, f.y(), f.z() + 0.1); // a floor may be thin
            boolean buried = at > 0 && VoxelType.isSolid(at);
            if ((free || buried) && finds.take(f)) {
                lying.drop(new Item(f.kind()), f.x(), f.y(), f.z(), f.yaw(), 0, 0, 0, air.age());
            }
        }
    }

    /** Looks round for what lies near a place without anything happening: for pictures. False until all of it is known. */
    public boolean peek(double x, double y, double z) {
        near = finds.near(x, y, z, 0);
        return finds.settled();
    }

    // ------------------------------------------------------------------ looking

    /** Works out what they look at, from the eyes at (x, y, z) along a direction of length one; or with something open, what the pointer is on. */
    public void look(double x, double y, double z, float dx, float dy, float dz) {
        aim = null;
        if (spread != null) {
            aim = pointed();
            return;
        }
        if (building.on) {
            building.look(x, y, z, dx, dy, dz);
            return;
        }
        BlockRaycast.Hit wall = BlockRaycast.cast(world, x, y, z, dx, dy, dz, REACH + 1);
        double free = wall == null ? REACH : distance(wall, x, y, z, dx, dy, dz) + 0.35;
        if (town != null) {
            free = Math.min(free, town.free(x, y, z, dx, dy, dz, free) + 0.05);
        }
        double best = 0;
        for (Loose l : lying.all()) {
            double s = sees(x, y, z, dx, dy, dz, l.x, l.y + l.height / 2, l.z, Math.max(l.halfWidth, l.height / 2), free);
            if (s > best) {
                best = s;
                aim = new Aim(Aim.What.LOOSE, l, title(l.item), l.item.stolen() ? "pick it up (it isn't yours)" : "pick it up");
            }
        }
        for (Finds.Find f : near) {
            double[] size = Things.size(f.kind());
            double s = sees(x, y, z, dx, dy, dz, f.x(), f.y() + size[1] / 2, f.z(), Math.max(size[0], size[1]) / 2, free);
            if (s > best) {
                best = s;
                aim = new Aim(Aim.What.FIND, f, f.kind().name(own.knows(f.kind())), "pick it up");
            }
        }
        for (Remains r : fallen) {
            // Lying on their back, their middle where they stood.
            for (double k = -0.8; k < 0.9; k += 0.4) {
                double s = sees(x, y, z, dx, dy, dz, r.x - Math.cos(r.yaw) * k, r.y + 0.2, r.z - Math.sin(r.yaw) * k, 0.3, free);
                if (s > best) {
                    best = s;
                    Fate.Gone g = fate.whose(r);
                    aim = new Aim(Aim.What.FALLEN, r, g == null ? "Your body" : "What is left of " + g.name, r.all().isEmpty() ? null : shrouds.holds(Shrouds.of(r)) ? TEAR : g == null ? "take back what you had" : "see what they had");
                }
            }
        }
        for (Device d : devices) {
            double up = d.kind() == Kind.HALF_DOOR ? 0.7 : d.kind() == Kind.NAIL ? 0 : 0.2;
            double s = sees(x, y, z, dx, dy, dz, d.x, d.y + up, d.z, d.kind() == Kind.HALF_DOOR ? 0.6 : 0.4, free + (d.kind() == Kind.NAIL ? 2 : 0));
            if (d.kind() == Kind.PEG) {
                s = sees(x, y, z, dx, dy, dz, d.x, d.y, d.z, 0.22, free);
            }
            if (d.kind() == Kind.ENDLESS_ROPE && s == 0 && Math.hypot(d.x - x, d.z - z) < 1.4 && y < d.y + 1 && y > d.extent && dy > 0.5f) {
                s = 0.1; // looking up along it
            }
            if (d.kind() == Kind.GRAPNEL && s == 0 && best == 0 && Math.hypot(d.x - x, d.z - z) < 1.6 && y < d.y - 1 && y > d.extent - 1 && player.gifts.way != com.example.abyss.entity.Gifts.Way.CLIMB
                    && (dx * (d.x - x) + dz * (d.z - z) > 0 || dy > 0.5f)) {
                s = 0.01; // at the rope of it, from below
            }
            if (d.kind() == Kind.UPWARD_BUCKET && s == 0 && best == 0 && Math.hypot(d.x - x, d.z - z) < COLUMN_WIDE + 0.7 && y > d.y + 2 && y < d.extent + 3) {
                s = 0.01; // in its water, or over it: if there is nothing else to put a hand to
            }
            if (s > best && !(d.kind() == Kind.POWDER)) {
                best = s;
                aim = new Aim(Aim.What.DEVICE, d, d.kind() == Kind.BLOOD_RELIC ? relicTitle(d) : d.kind().name(own.knows(d.kind())), switch (d.kind()) {
                    case BLOOD_RELIC -> d.item.knows(fate.me()) ? "take it up (it has to root again)" : "give it a drop of your blood";
                    case ENDLESS_ROPE -> "pull it in";
                    case COIL -> "untie it";
                    case GRAPNEL -> player.y < d.y - 1.5 ? "shake it loose" : "take it up";
                    case PEG -> on(d) != null ? "untie the rope" : "pull it out";
                    case NAIL -> "pull it out";
                    case UPWARD_BUCKET -> y > d.y + 2.2 ? "draw the bucket up after you" : "take it";
                    default -> "take it";
                });
            }
        }
        if (aim == null) {
            aim = door(x, y, z, dx, dy, dz);
        }
        if (aim == null && prey != null) {
            aim = prey.look(x, y, z, dx, dy, dz, free);
        }
        if (aim == null && town != null) {
            aim = town.look(x, y, z, dx, dy, dz, free);
        }
        if (aim == null && ruins != null) {
            aim = ruins.look(x, y, z, dx, dy, dz, free);
        }
    }

    private String relicTitle(Device d) {
        double far = rooted(d);
        return "Blood relic: " + (far >= 1 ? "rooted" : far < 0.05 ? "asleep, beginning to root" : "taking root, " + Math.round(far * 100) + " in 100");
    }

    /** What somebody built that does something: a door they look at or through, a chest, a shelf, a lift. */
    private Aim door(double x, double y, double z, double dx, double dy, double dz) {
        Works.Look l = works.look(x, y, z, dx, dy, dz, REACH + 0.6);
        Work w = l != null && l.work() != null ? l.work() : null;
        Work shelf = null;
        double best = 0;
        for (Work o : works.all()) { // what stands on a shelf, over it
            if (o.sort == Work.Sort.SHELF && o.shown != null && Math.abs(o.ax - x) + Math.abs(o.az - z) < 6) {
                double[] size = Things.size(o.shown.kind());
                double s = sees(x, y, z, (float) dx, (float) dy, (float) dz, o.ax, o.ay + size[1] / 2, o.az, Math.max(size[0], size[1]) / 2, l == null ? REACH : l.far() + 0.3);
                if (s > best) {
                    best = s;
                    shelf = o;
                }
            }
        }
        if (shelf != null) {
            w = shelf;
        }
        if (w != null && w.sort == Work.Sort.GROWTH && works.byId(w.in()) != null && works.byId(w.in()).sort == Work.Sort.DOOR) {
            w = works.byId(w.in());
        }
        String does = w == null ? null : switch (w.sort) {
            case DOOR -> overgrowth.holds(w) ? TEAR : w.open() ? "close it" : "open it";
            case CHEST -> "open it";
            case SHELF -> w.shown != null ? "take it down" : own.hand != null ? "put up what you hold" : null;
            case LIFT -> works.moves(w) ? "stop it" : Furnish.rides(w, player.x, player.y, player.z) ? w.atTop() ? "crank yourself down" : "crank yourself up" : w.atTop() ? "let it down" : "haul it up";
            case GROWTH -> null;
            case STAIR -> l != null && com.example.abyss.build.Stair.ends(w, x + dx * l.far(), y + dy * l.far(), z + dz * l.far()) ? "fold it up" : "";
            default -> "";
        };
        if (does == null || !does.isEmpty()) {
            return w == null ? through(x, y, z, dx, dy, dz, l) : new Aim(Aim.What.WORK, w, w.sort == Work.Sort.SHELF && w.shown != null ? title(w.shown) : w.name(), does);
        }
        return through(x, y, z, dx, dy, dz, l);
    }

    private Aim through(double x, double y, double z, double dx, double dy, double dz, Works.Look l) {
        Work w = works.through(x, y, z, dx, dy, dz, l == null ? REACH : l.far());
        return w == null ? null : new Aim(Aim.What.WORK, w, w.name(), w.open() ? "close it" : "open it");
    }

    /** They tear at what has grown over somebody, if that is in the way. */
    boolean torn(Shrouds.Lies l) {
        if (l == null || !shrouds.holds(l)) {
            return false;
        }
        if (swung >= swing) { // one pull after another
            blow(0.6f);
            landed = true;
            arts.effort.begins(com.example.abyss.life.Effort.Does.TEARS);
            shrouds.grips(l, own.hand != null && (cuts(own.hand.kind()) || bite(own.hand.kind(), VoxelType.BARK.id()) > 0));
        }
        return true;
    }

    /** They use something that was built. */
    private void work(Work w) {
        switch (w.sort) {
            case DOOR -> {
                Work g = overgrowth.on(w);
                if (g != null) {
                    boolean held = overgrowth.holds(w);
                    Cubes c = g.cubes();
                    cut(g, c.at((int) (Math.abs(Math.sin(clock * 91)) * c.size())), held ? CUTS : 9);
                    if (held) {
                        blow(0.4f);
                        landed = true;
                        return;
                    }
                }
                heard(w.open() ? com.example.abyss.sound.Sound.DOOR_SHUTS : com.example.abyss.sound.Sound.DOOR_OPENS, w.ax, w.ay, w.az, 1, 1);
                works.swing(w);
            }
            case STAIR -> arts.handy.folds(w);
            case CHEST -> lay(open(Spread.Of.CHEST, "Chest", w));
            case SHELF -> {
                if (w.shown != null) {
                    if (room(w.shown)) {
                        Item i = w.shown;
                        w.shown = null;
                        own.take(i);
                    }
                } else if (own.hand != null) {
                    w.shown = own.hand;
                    own.hand = null;
                }
            }
            case LIFT -> {
                if (works.moves(w)) {
                    works.halt(w);
                } else if (own.injuries.arms(Injuries.State.BROKEN) > 1) {
                    say("You need an arm for the crank.");
                } else {
                    works.crank(w);
                }
            }
            default -> {
            }
        }
    }

    /** Some of what grows on something comes off. */
    private void cut(Work growth, long at, double reach) {
        powers.crumble(overgrowth.cut(growth, at, reach, air.age()));
    }

    /** Puts the pointer somewhere on what is open: so many slots to the right of the player's middle, and down from it. */
    public void point(double u, double v) {
        if (spread != null) {
            spread.u = u;
            spread.v = v;
        }
    }

    /** What the pointer is on: a thing, where the one it carries would go, or a place beside the grids. */
    private Aim pointed() {
        Spread.Spot s = spread.spot();
        if (own.lifted != null) {
            Spread.Cell c = spread.cell(own.lifted, turned);
            return c != null ? new Aim(Aim.What.CELL, c, title(own.lifted), null) : s != null ? new Aim(Aim.What.SPOT, s, title(own.lifted), null) : null;
        }
        Spread.Slot under = spread.under();
        if (under != null) {
            return new Aim(Aim.What.SLOT, under, title(under.item()), null);
        }
        return s == null ? null : new Aim(Aim.What.SPOT, s, switch (s.what()) {
            case HEAD -> "Nothing over the helmet";
            case BODY -> "Nothing over the body";
            case HOOK -> s.own() ? "A free hook" : "Nothing on the hook";
            case PURSE -> "No money";
            case HANDS -> s.own() ? "Empty hands" : "Nothing in their hands";
            case SPARE -> "A free hand, for a thing you only carry";
            case LITTLE -> "It holds out its hands";
            case PART -> own.injuries.says(Injuries.Part.values()[s.nr()])
                    + (own.injuries.of(Injuries.Part.values()[s.nr()]) == Injuries.State.BROKEN ? " Right click: splint it, with " + splint() + " from your pouch."
                    : open(Injuries.Part.values()[s.nr()]) ? " Right click: bandage it, with " + splint() + " from your pouch." : "");
        }, null);
    }

    /** Whether something on the body that is open is the book of whoever that was. */
    boolean theirs(Item i) {
        return spread != null && spread.whose instanceof Remains r && fate.writer(r, i) != null;
    }

    String title(Item i) {
        Fate.Gone g = spread != null && spread.whose instanceof Remains r ? fate.writer(r, i) : null;
        return g != null ? g.name + "'s book" : i.name(own.knows(i.kind()));
    }

    private static double distance(BlockRaycast.Hit h, double x, double y, double z, float dx, float dy, float dz) {
        double t = (h.x() + 0.5 - x) * dx + (h.y() + 0.5 - y) * dy + (h.z() + 0.5 - z) * dz;
        return Math.max(0, t);
    }

    private static double facing(double x, double y, double z, float dx, float dy, float dz) {
        double n = Math.sqrt(x * x + y * y + z * z);
        return n < 1e-3 ? 1 : (x * dx + y * dy + z * dz) / n;
    }

    /** How well they look at something so big, over 0 if at all: straight at it is best. */
    static double sees(double x, double y, double z, float dx, float dy, float dz, double tx, double ty, double tz, double wide, double free) {
        double ox = tx - x;
        double oy = ty - y;
        double oz = tz - z;
        double along = ox * dx + oy * dy + oz * dz;
        if (along < 0.1 || along > Math.min(REACH, free) + wide) {
            return 0;
        }
        double off = Math.sqrt(Math.max(0, ox * ox + oy * oy + oz * oz - along * along));
        double size = Math.max(0.16, wide) + along * 0.03;
        return off > size ? 0 : 2 - off / size - along * 0.1;
    }

    // ------------------------------------------------------------------ taking and leaving

    /** The interact key: takes, opens or turns to what they look at, and puts away what is open. */
    public void interact() {
        if (down() || grown.stone()) {
            return;
        }
        if (spread != null) {
            close();
            return;
        }
        if (aim == null) {
            return;
        }
        player.faceAim(FACES);
        grown.reaches(aim.what());
        switch (aim.what()) {
            case LOOSE -> {
                Loose l = (Loose) aim.of();
                if (room(l.item) && lying.take(l)) {
                    own.take(l.item);
                    if (town != null && l.item.stolen()) {
                        town.took(l);
                    }
                }
            }
            case FIND -> {
                Finds.Find f = (Finds.Find) aim.of();
                Item i = new Item(f.kind());
                if (room(i) && finds.take(f)) {
                    own.take(i);
                }
            }
            case DEVICE -> pull((Device) aim.of());
            case LAID -> town.take((Town.Laid) aim.of());
            case HEAP -> town.take((Heap) aim.of());
            case HOLDER -> town.open((TownMap.Fixture) aim.of());
            case PERSON -> town.meet((Person) aim.of());
            case DOOR -> town.door((Doors.Door) aim.of());
            case LEFT -> ruins.open(aim.of());
            case WILD -> prey.takes((Pit.Found) aim.of());
            case FALLEN -> {
                if (torn(Shrouds.of((Remains) aim.of()))) {
                    return;
                }
                Fate.Gone g = fate.whose((Remains) aim.of());
                lay(open(Spread.Of.FALLEN, g == null ? "What you carried" : "What " + g.name + " carried", aim.of()));
            }
            case RELIC -> town.bleeds();
            case BAG -> opening.takes();
            case WORK -> work((Work) aim.of());
            case LEDGER -> town.writes();
            default -> { // only in what is open, which the mouse is for
            }
        }
    }

    /** Puts something in their hands, whatever they held. */
    public void give(Item i) {
        if (own.hand != null && !own.hold(null)) {
            toss(own.hand, 1);
        }
        own.hand = i;
        relay();
    }

    /** Lays something on the ground before them, so far ahead and so far to their right: for a command. */
    public void lays(Item i, double ahead, double right) {
        double yaw = Math.toRadians(player.yaw);
        double x = player.x + Math.cos(yaw) * ahead - Math.sin(yaw) * right;
        double z = player.z + Math.sin(yaw) * ahead + Math.cos(yaw) * right;
        double y = player.y + 0.6;
        for (int k = 0; k < 16 && Body.overlapsSolid(world, x - 0.2, y, z - 0.2, x + 0.2, y + 0.4, z + 0.2); k++) {
            y += 0.25;
        }
        lying.drop(i, x, y, z, (float) (yaw + Math.PI), 0, 0, 0, air.age());
    }

    /** Whether they could take something up; tells them if not. */
    boolean room(Item i) {
        if (own.room(i)) {
            return true;
        }
        say("There is no room for it: free your hands, or pack your bag better.");
        return false;
    }

    // ------------------------------------------------------------------ what is open, and the mouse in it

    /**
     * A button of the mouse, in what is open.
     *
     * @param left  which one
     * @param down  whether it is down
     * @param just  whether it went down this very frame
     * @param shift whether it is to go straight to the other side
     */
    public void mouse(boolean left, boolean down, boolean just, boolean shift) {
        if (left) {
            spent = down; // what closes the bag isn't a blow as well
        }
        if (spread == null || down()) {
            return;
        }
        if (just) {
            boolean free = own.lifted == null;
            if (left) {
                click(shift);
            } else {
                second(shift);
            }
            drag = free && own.lifted != null && spread != null ? new Drag(left, spread.u, spread.v) : null;
            aim = null; // it isn't there any more, or something else is
        } else if (!down && drag != null && drag.left == left) {
            if (own.lifted != null && Math.hypot(spread.u - drag.u, spread.v - drag.v) > DRAGGED) {
                letGo();
                aim = null;
            }
            drag = null;
        }
    }

    /** The left button: takes something up, all there is of it, or lays down all of what is on the pointer. */
    private void click(boolean shift) {
        if (own.lifted != null) {
            layDown(own.lifted.count());
        } else if (aim != null && aim.what() == Aim.What.SLOT) {
            Spread.Slot s = (Spread.Slot) aim.of();
            if (spread.of == Spread.Of.SHOP) {
                ((Shop) spread.whose).deal(s, shift);
                relay();
            } else if (shift) {
                across(s);
            } else {
                lift(s, s.item().count());
            }
        }
    }

    /** The right button: takes half of a stack, or lays down one of what is on the pointer. A single thing of theirs it puts on. */
    private void second(boolean shift) {
        if (own.lifted != null) {
            layDown(own.lifted.many() ? 1 : own.lifted.count());
        } else if (aim != null && aim.what() == Aim.What.SLOT && spread.of != Spread.Of.SHOP) {
            Spread.Slot s = (Spread.Slot) aim.of();
            if (shift) {
                across(s);
            } else if (s.item().many()) {
                lift(s, (s.item().count() + 1) / 2);
            } else if (s.own()) {
                equip(s);
                relay();
            } else {
                lift(s, s.item().count());
            }
        } else if (aim != null && aim.what() == Aim.What.SPOT && ((Spread.Spot) aim.of()).what() == Spread.Beside.PART) {
            Injuries.Part p = Injuries.Part.values()[((Spread.Spot) aim.of()).nr()];
            if ((own.injuries.of(p) == Injuries.State.BROKEN || open(p)) && cuts() && mends(Kind.DRESSING, p)) {
                own.pouch.spend(Numbers.SPLINT);
            }
        }
    }

    /** Whether there is a stump that nobody has bandaged. It does no harm to leave it. */
    private boolean open(Injuries.Part p) {
        return own.injuries.gone(p) && !own.injuries.bound(p);
    }

    /** Whether there is wood and fibre enough for a splint; tells them what there isn't. */
    private boolean cuts() {
        Stuff lacks = own.pouch.lacks(Numbers.SPLINT);
        if (lacks != null) {
            say("A splint takes " + splint() + ". You have " + own.pouch.of(lacks) + " " + lacks.label + ".");
        }
        return lacks == null;
    }

    /** What a splint is made of, in words. */
    static String splint() {
        return Numbers.SPLINT[Stuff.WOOD.ordinal()] + " wood and " + Numbers.SPLINT[Stuff.FIBRE.ordinal()] + " fibre";
    }

    /** They make a splint out of what is in the pouch, and put it away. */
    void makesSplint() {
        if (!cuts()) {
            return;
        }
        if (own.pocket(new Item(Kind.DRESSING)) != null) {
            say("There is no room for it: free your hands, or pack your bag better.");
            return;
        }
        own.pouch.spend(Numbers.SPLINT);
        say("Two sticks and a strip of fibre: a splint. It is with your things.");
    }

    /** Takes so many of something onto the pointer. */
    private void lift(Spread.Slot s, int n) {
        boolean owed = false;
        Item i;
        if (s.own()) {
            i = own.part(s.item(), n);
        } else if (spread.whose instanceof Remains r && reads(r, s.item())) {
            i = null;
        } else {
            i = takes(s.item(), n);
            if (i != null && spread.of == Spread.Of.PERSON) {
                town.theft(spread, i); // off somebody it is one at once
            } else {
                owed = i != null && i.stolen() && !spread.of.free();
            }
        }
        if (i != null) {
            own.lifted = i;
            origin = new Origin(s.own(), s.place(), s.spot(), owed);
            turned = s.place() != null && s.place().turned();
        }
        relay();
    }

    /** Takes so many of something out of what is open, or off somebody. Null if it is gone. */
    private Item takes(Item i, int n) {
        return spread.whose instanceof Ruins.Box b ? b.bag().split(i, n) : spread.whose instanceof Remains r ? r.takes(i, n) : spread.whose instanceof Work w ? w.bag.split(i, n) : town.takes(spread, i, n);
    }

    /** So many of what is on the pointer leave it. If they stay with the player, or in the world, and weren't theirs, that is a theft now. */
    private Item off(int n, boolean kept) {
        Item part = own.lifted.times(n);
        boolean owed = kept && origin != null && origin.owed;
        own.lifted = n >= own.lifted.count() ? null : own.lifted.times(own.lifted.count() - n);
        if (own.lifted == null) {
            origin = null;
        }
        if (owed) {
            town.theft(spread, part);
        }
        return part;
    }

    /** Lays so many of what is on the pointer down where that is. Past everything it is dropped. */
    private void layDown(int n) {
        if (aim != null && aim.of() instanceof Spread.Cell c) {
            into(c, n);
        } else if (aim != null && aim.of() instanceof Spread.Spot s) {
            onto(s, n);
        } else if (spread.outside()) {
            toss(off(n, true), 2.2f);
        }
        relay();
    }

    /** Into a grid: onto a stack, where it is free, or for the one thing in its way. */
    private void into(Spread.Cell c, int n) {
        Bag bag = c.panel().bag();
        boolean mine = c.panel().own();
        Item held = own.lifted;
        if (!mine && spread.of == Spread.Of.PERSON) {
            say("They have enough to carry.");
            return;
        }
        if (!c.fits()) {
            say(held.kind().wide == held.kind().high ? "It doesn't fit there." : Keys.current().hint("It doesn't fit there. R turns it."));
            return;
        }
        if (c.joins()) {
            bag.join(c.under().place(), off(Math.min(n, c.under().item().spare()), mine));
        } else if (c.under() == null) {
            bag.add(off(n, mine), c.x(), c.y(), c.turned());
        } else if (n == held.count()) {
            Item out = c.under().item();
            if (spread.whose instanceof Remains r && !mine && reads(r, out)) {
                return;
            }
            bag.remove(out);
            bag.add(off(n, mine), c.x(), c.y(), c.turned());
            up(out, mine, c.under().place().turned());
        } else {
            return;
        }
        if (!mine && !spread.of.free()) {
            town.keeps(spread, bag);
        }
    }

    /** What made way for something is on the pointer now. */
    private void up(Item i, boolean mine, boolean lay) {
        own.lifted = i;
        origin = new Origin(mine, null, null, !mine && i.stolen() && !spread.of.free());
        turned = lay;
    }

    /** Onto a place of their own beside the grid: into their hands, onto a hook, over the helmet or the rest, or into the purse. */
    private void onto(Spread.Spot s, int n) {
        Item held = own.lifted;
        Kind k = held.kind();
        if (s.what() == Spread.Beside.PART) {
            Injuries.Part p = Injuries.Part.values()[s.nr()];
            if (mends(k, p)) {
                off(1, true);
            }
            return;
        }
        String not = !s.own() ? "They have enough to carry." : switch (s.what()) {
            case HOOK -> Belongings.hangs(k) ? null : "That doesn't hang on a hook.";
            case HEAD -> k.part == Kind.Part.HEAD ? null : "That isn't worn there.";
            case BODY -> k.part == Kind.Part.BODY ? null : "That isn't worn there.";
            case PURSE -> k.heaps() ? null : "Only money goes in the purse.";
            case HANDS -> holds(k, own.injuries.arms(Injuries.State.BROKEN)) ? null : "You can't hold that as you are.";
            case SPARE -> Belongings.spares(k) ? null : "Those hands only hold things. They don't swing, and they don't aim.";
            case LITTLE -> Belongings.spares(k) ? null : "It can't hold that.";
            case PART -> null;
        };
        if (not != null) {
            say(not);
            return;
        }
        if (k.heaps()) {
            own.bag.add(off(n, true));
            return;
        }
        Item there = there(s);
        if (there == null) {
            set(s, off(n, true));
        } else if (there.joins(held) && there.spare() > 0) {
            int more = Math.min(n, there.spare());
            off(more, true);
            set(s, there.plus(held, more));
        } else if (s.what() == Spread.Beside.HOOK && own.hooks.size() < Numbers.HOOKS) {
            own.hooks.add(s.nr(), off(n, true)); // there is one free: what hangs here moves along
        } else if (n == held.count()) {
            set(s, off(n, true));
            up(there, true, false);
        }
    }

    /** What they have at a place beside the grid, or null. */
    private Item there(Spread.Spot s) {
        return switch (s.what()) {
            case HANDS -> own.hand;
            case SPARE -> own.spare[s.nr()];
            case LITTLE -> own.little;
            case HOOK -> s.nr() < own.hooks.size() ? own.hooks.get(s.nr()) : null;
            case HEAD -> own.clothed(Kind.Part.HEAD);
            case BODY -> own.clothed(Kind.Part.BODY);
            case PURSE -> own.bag.purse();
            case PART -> null;
        };
    }

    private void set(Spread.Spot s, Item i) {
        switch (s.what()) {
            case HANDS -> own.hand = i;
            case SPARE -> own.spare[s.nr()] = i;
            case LITTLE -> own.little = i;
            case HOOK -> own.hang(s.nr(), i);
            case HEAD, BODY -> own.clothe(i);
            case PURSE -> own.bag.add(i);
            case PART -> {
            }
        }
    }

    /** They dragged something and let go of it: it is laid down there, or goes back where it was. */
    private void letGo() {
        Origin from = origin;
        layDown(own.lifted.count());
        if (own.lifted == null) {
            return;
        }
        // It didn't fit, or not all of it; or something else made way for it, which goes where it was if there is room.
        if (origin != from) {
            if (from == null || !from.own || !origin.own || from.place == null || !own.bag.add(own.lifted, from.place.x(), from.place.y(), from.place.turned())) {
                return; // it stays on the pointer
            }
            own.lifted = null;
            origin = null;
        } else {
            back();
        }
        relay();
    }

    /** What is on the pointer goes back where it came from; or if there is no room there any more, wherever there is. */
    private void back() {
        Item i = own.lifted;
        Origin o = origin;
        own.lifted = null;
        origin = null;
        if (i == null || o != null && returns(i, o)) {
            return;
        }
        if (o != null && o.owed) {
            town.theft(spread, i);
        }
        Item left = own.pocket(i);
        if (left != null) {
            toss(left, 1);
        }
    }

    private boolean returns(Item i, Origin o) {
        if (!o.own) {
            if (spread != null && spread.whose instanceof Ruins.Box b) {
                return o.place != null && b.bag().add(i, o.place.x(), o.place.y(), o.place.turned()) || b.bag().add(i);
            }
            if (spread != null && spread.whose instanceof Remains r) {
                return o.place != null && r.bag.add(i, o.place.x(), o.place.y(), o.place.turned()) || r.bag.add(i);
            }
            if (spread != null && spread.whose instanceof Work w) {
                return o.place != null && w.bag.add(i, o.place.x(), o.place.y(), o.place.turned()) || w.bag.add(i);
            }
            return town.returns(spread, i, o.place);
        }
        if (o.place != null) {
            return own.bag.add(i, o.place.x(), o.place.y(), o.place.turned());
        }
        if (o.spot == null) {
            return false;
        }
        Item there = there(o.spot);
        if (there == null || i.kind().heaps()) {
            set(o.spot, i);
            return true;
        }
        if (there.joins(i) && there.spare() >= i.count()) {
            set(o.spot, there.plus(i, i.count()));
            return true;
        }
        if (o.spot.what() == Spread.Beside.HOOK && own.hooks.size() < Numbers.HOOKS) {
            own.hooks.add(o.spot.nr(), i); // the other moved up when it was taken off
            return true;
        }
        return false;
    }

    /** Straight to the other side, as much of it as there is room for: out of a chest into wherever they have room, out of their bag into the chest. */
    private void across(Spread.Slot s) {
        Item i = s.item();
        if (!s.own() && spread.whose instanceof Remains r && reads(r, i)) {
            relay();
            return;
        }
        if (!s.own()) {
            int n = own.space(i);
            Item got = n == 0 ? null : takes(i, n);
            if (n == 0) {
                say("There is no room for it.");
            } else if (got != null) {
                own.pocket(got);
                if (!spread.of.free()) {
                    town.theft(spread, got);
                }
            }
        } else if (spread.of == Spread.Of.HOLDER || spread.of.free()) {
            Bag b = spread.panels.stream().filter(p -> !p.own()).findFirst().orElseThrow().bag();
            int n = b.space(i);
            Item gone = n == 0 ? null : own.part(i, n);
            if (n == 0) {
                say("There is no room for it in there.");
            } else if (gone != null) {
                b.fill(gone);
                if (spread.of == Spread.Of.HOLDER) {
                    town.keeps(spread, b);
                }
            }
        } else {
            equip(s);
        }
        relay();
    }

    /** Puts something on that is in their bag: clothes, or on a free hook, or into their hands. What they have on or hold goes into the bag. */
    private void equip(Spread.Slot s) {
        Item i = s.item();
        if (s.spot() != null) {
            if (s.spot().what() == Spread.Beside.PURSE) {
                return; // it is where it belongs
            }
            int n = own.bag.space(i);
            if (n == 0) {
                say("There is no room for it in the bag.");
            } else {
                own.bag.fill(own.part(i, n));
            }
        } else if (i.kind().part != null) {
            if (!own.dress(i)) {
                say("There is no room in the bag for what you wear.");
            }
        } else if (Belongings.hangs(i.kind()) && own.hooks.size() < Numbers.HOOKS) {
            own.hooks.add(own.part(i, i.count()));
        } else if (Belongings.spares(i.kind()) && grown.hands() && own.hand != null && (own.spare[0] == null || own.spare[1] == null)) {
            Item got = own.part(i, i.count()); // their own have something in them: the others take it
            own.spare[own.spare[0] == null ? 0 : 1] = got;
        } else if (!own.hold(i)) {
            say("There is no room in the bag for what you hold.");
        }
    }

    /** Lays something out before them. */
    void lay(Spread s) {
        close();
        spread = s;
        examining = false;
        turned = false;
        drag = null;
        relay();
    }

    /** Lays out a chest with these in it, for a picture. */
    public void layChest(List<Item> in) {
        Bag b = new Bag(10, 6, false);
        in.forEach(b::put);
        lay(open(Spread.Of.LEFT, "", new Ruins.Box(b, "Chest")));
    }

    Spread open(Spread.Of of, String title, Object whose) {
        return new Spread(of, title, whose, player.x, player.y, player.z);
    }

    /** They answer whoever they talk with. */
    public void choose(int nr) {
        if (town != null && !down()) {
            town.choose(nr);
        }
    }

    /** Takes a device back. */
    private void pull(Device d) {
        if (d.kind() == Kind.NAIL) {
            if (own.hand != null && !own.hold(null)) {
                say("You need your hands free.");
                return;
            }
            devices.remove(d);
            own.hand = d.item;
            if (arts.around.pins.frees(d)) {
                relay();
                return;
            }
            for (double in = 1.8; in > 0; in -= 0.4) {
                if (powers.liftAt((int) Math.floor(d.x - Math.cos(d.yaw) * in), (int) Math.floor(d.y), (int) Math.floor(d.z - Math.sin(d.yaw) * in))) {
                    break;
                }
            }
            return;
        }
        if (d.kind() == Kind.HALF_DOOR) {
            Item other = half();
            if (other != null) {
                own.lose(other);
                Item whole = other.times(2);
                if (own.hand == null) {
                    own.hand = whole;
                } else if (!own.stow(whole)) {
                    own.bag.put(whole);
                }
                devices.remove(d);
                apart(d);
                return;
            }
        }
        if (d.kind() == Kind.PEG && on(d) != null) {
            d = on(d);
        }
        if (d.kind() == Kind.BLOOD_RELIC && !d.item.knows(fate.me())) {
            d.item = d.item.given(fate.me());
            heard(com.example.abyss.sound.Sound.DROP, d.x, d.y + 0.4, d.z, 1, 1);
            say(rooted(d) >= 1 ? "It has your blood. You can wake here." : "It has your blood. Once it is rooted, you can wake here.");
            keepers.bled(d);
            return;
        }
        if (d.kind() == Kind.UPWARD_BUCKET && player.y > d.y + 1) {
            devices.remove(d);
            arts.around.draws(d);
            return;
        }
        if (d.kind() == Kind.GRAPNEL) {
            if (player.y < d.y - 1.5) {
                arts.grapnels.shakes(d);
                return;
            }
            d.item = Grapnels.plain(d.item);
        }
        if (room(d.item)) {
            devices.remove(d);
            apart(d);
            own.take(d.item);
            keepers.taken(d);
        }
    }

    private Item half() {
        for (Item i : own.all()) {
            if (i.kind() == Kind.HALF_DOOR && i.count() == 1) {
                return i;
            }
        }
        return null;
    }

    /** The other half of a door that was taken up leads nowhere. */
    private void apart(Device d) {
        for (Device o : devices) {
            if (o.kind() == Kind.HALF_DOOR && o.extent == d.extent) {
                o.extent = 0;
            }
        }
    }

    /** Drops what they hold; with the bag open, what is on the pointer or what that is on. */
    public void drop() {
        if (down()) {
            return;
        }
        if (spread != null && own.lifted != null) {
            toss(off(own.lifted.count(), true), 2.2f);
            relay();
            return;
        }
        if (spread != null && aim != null) {
            if (aim.of() instanceof Spread.Slot s && s.own() && own.lose(s.item())) {
                toss(s.item(), 2.2f);
                relay();
            }
            return;
        }
        if (spread == null && arts.drops()) {
            return;
        }
        if (own.hand == null || spread != null && spread.of == Spread.Of.SHOP) {
            return;
        }
        if (!powers.carried().isEmpty()) {
            powers.letGo();
            return;
        }
        Item i = own.hand;
        if (i.kind() == Kind.TORCH) {
            glow.thrown();
            relay();
            return;
        }
        own.hand = null;
        toss(i, i.kind().slots() > 15 ? 1.5f : THROW * 0.5f);
        relay();
    }

    void toss(Item i, float speed) {
        throwing(i, speed);
    }

    /** How far off, in radians, what the coldest hands throw goes, from one side to the other. */
    private static final double AIMS_OFF = 0.22;

    /** Throws something the way they look. */
    Loose throwing(Item i, float speed) {
        return throwing(i, speed, air.age());
    }

    Loose throwing(Item i, float speed, double since) {
        i = arts.leaves(i);
        double off = AIMS_OFF * body.chill.shakes(); // cold hands
        double yaw = Math.toRadians(player.aimYaw()) + off * (Math.random() - 0.5);
        double pitch = Math.toRadians(player.aimPitch()) + off * (Math.random() - 0.5);
        player.faceAim(FACES);
        float ahead = (float) Math.cos(pitch);
        double reach = Math.min(0.55, 0.3 + Things.of(i.kind()).size()[0] / 2);
        double x = player.x + Math.cos(yaw) * reach;
        double z = player.z + Math.sin(yaw) * reach;
        double y = player.y + 1.1;
        if (Body.overlapsSolid(world, x - 0.2, y, z - 0.2, x + 0.2, y + 0.3, z + 0.2)) {
            x = player.x;
            z = player.z;
        }
        return lying.drop(i, x, y, z, (float) yaw, player.vx + (float) Math.cos(yaw) * ahead * speed, 1 + (float) Math.sin(pitch) * speed, player.vz + (float) Math.sin(yaw) * ahead * speed, since);
    }

    /** Takes the next thing they have in hand, or the one before; nothing at all is one of them. */
    public void cycle(int step) {
        if (!powers.carried().isEmpty() || down() || spread != null) {
            return;
        }
        if (building.on) {
            building.cycle(step);
            return;
        }
        List<Item> all = own.all();
        order.removeIf(i -> all.stream().noneMatch(o -> o == i));
        for (Item i : all) {
            if (i.kind() != Kind.COINS && order.stream().noneMatch(o -> o == i)) {
                order.add(i);
            }
        }
        int at = 0;
        for (int i = 0; i < order.size(); i++) {
            at = order.get(i) == own.hand ? i + 1 : at;
        }
        int next = Math.floorMod(at + step, order.size() + 1);
        if (!own.hold(next == 0 ? null : order.get(next - 1))) {
            say("There is no room in the bag for what you hold.");
        }
    }

    /** The bag's key: opens their bag, or closes what is open. In a shop it turns to what they'd buy, and back. */
    public void layOut() {
        if (down()) {
            return;
        }
        if (reading.open) {
            reading.closes();
        }
        if (spread != null && spread.whose instanceof Shop s) {
            s.selling = !s.selling;
            relay();
        } else if (spread != null) {
            close();
        } else {
            lay(open(Spread.Of.OWN, "", null));
        }
    }

    /** Turns what is on the pointer a quarter round, to lie in the bag so. */
    public void turn() {
        turned = own.lifted != null && !turned;
    }

    /** Whether something is open: then the mouse is a pointer on it, and doesn't turn their head. */
    public Spread spread() {
        return spread;
    }

    public boolean isOpen() {
        return spread != null || reads();
    }

    /** Whether they have a book before their eyes: what they know, or the one of this world. */
    public boolean reads() {
        return reading.open || worldBook.open;
    }

    /** Takes out the knowledge book, or puts it away. */
    public void read() {
        if (reading.open) {
            reading.closes();
        } else if (!down()) {
            close();
            if (builds()) {
                pouch();
            }
            reading.opens();
        }
    }

    /** Opens the book somewhere: for pictures. */
    public void reads(String at, int page) {
        reading.closes();
        reading.at = at;
        reading.opens();
        reading.page = page;
    }

    /** Something grew somewhere. */
    public void grown(int x, int y, int z) {
        witness.grown(x, y, z);
    }

    /** The animals that are about can be seen from now on. */
    public void live(com.example.abyss.life.Life life) {
        witness.beasts = life::beasts;
        startling = life::startles;
    }

    /** Holds what is in the hands up to look at closely. */
    public void examine(boolean on) {
        examining = on && !isOpen();
    }

    /** Puts away what is open. What is on the pointer goes back where it was. */
    public void close() {
        reading.closes();
        if (spread == null) {
            return;
        }
        back();
        boolean shop = spread.of == Spread.Of.SHOP;
        spread = null;
        drag = null;
        if (shop) {
            town.leave();
        }
    }

    void relay() {
        if (spread == null) {
            return;
        }
        spread.clear();
        if (spread.whose instanceof Ruins.Box b) {
            beside(b.bag(), b.title());
            return;
        }
        if (spread.whose instanceof Remains r) {
            Fate.Gone g = fate.whose(r);
            double v = beside(r.bag, g == null ? "Your old bag" : g.name + "'s bag");
            double u = -Spread.BESIDE - r.bag.wide - 3.2;
            spread.spot(new Spread.Spot(Spread.Beside.HANDS, 0, false, u, v, 2.6, 3.4), r.hand);
            for (int k = 0; k < r.hooks.size(); k++) {
                spread.spot(new Spread.Spot(Spread.Beside.HOOK, k, false, u + k * 1.4, v + 4.6, 1.2, 3.8), r.hooks.get(k));
            }
            int row = 0;
            for (Kind.Part p : Kind.Part.values()) {
                if (r.clothed(p) != null) {
                    spread.spot(new Spread.Spot(p == Kind.Part.HEAD ? Spread.Beside.HEAD : Spread.Beside.BODY, 0, false, u, v + 9.2 + 3.4 * row++, 2.6, 2.6), r.clothed(p));
                }
            }
            return;
        }
        if (spread.whose instanceof Work w) {
            beside(w.bag, "Chest");
            return;
        }
        if (spread.of != Spread.Of.OWN) {
            town.relay(spread);
            return;
        }
        double v = -Math.max(Numbers.BAG_HIGH, own.bag.high) / 2.0 - 0.4;
        mine(Spread.BESIDE, v);
        gear(-9.2, v);
        spread.spot(new Spread.Spot(Spread.Beside.HEAD, 0, true, -5.9, v, 2.6, 2.2), own.clothed(Kind.Part.HEAD));
        spread.spot(new Spread.Spot(Spread.Beside.BODY, 0, true, -5.9, v + 3, 2.6, 2.8), own.clothed(Kind.Part.BODY));
        for (Injuries.Part p : Injuries.Part.values()) {
            if (own.injuries.of(p) != Injuries.State.FINE) {
                double[] at = PARTS[p.ordinal()];
                boolean back = player.seen(); // from behind, left is left
                spread.spot(new Spread.Spot(Spread.Beside.PART, p.ordinal(), true, back ? -at[0] - at[2] : at[0], at[1], at[2], at[3]), null);
            }
        }
    }

    /** Where the parts of the delver shown between are, by {@link Injuries.Part}, seen from before: slots across, down, wide and high. */
    private static final double[][] PARTS = {{-0.9, -5, 1.8, 2}, {-1, -2.9, 2, 3}, {1.05, -2.6, 1.3, 3.8}, {-2.35, -2.6, 1.3, 3.8}, {0.05, 0.3, 1.2, 4.3}, {-1.25, 0.3, 1.2, 4.3}};

    /** Lays somebody's bag out to the left, and their own to the right. How far up the grids begin. */
    private double beside(Bag theirs, String title) {
        double v = -Math.max(theirs.high, Math.max(Numbers.BAG_HIGH, own.bag.high)) / 2.0;
        spread.grid(theirs, false, title, -Spread.BESIDE - theirs.wide, v);
        mine(Spread.BESIDE, v);
        gear(Spread.BESIDE + own.bag.wide + 0.8, v);
        return v;
    }

    /** Lays out their own bag, with the purse under it. */
    void mine(double u, double v) {
        if (own.bagless()) {
            return;
        }
        spread.grid(own.bag, true, "Your bag", u, v);
        spread.spot(new Spread.Spot(Spread.Beside.PURSE, 0, true, u, v + own.bag.rows() + 0.35, 2.4, 0.9), own.bag.purse());
    }

    /** And what they have at hand: in their hands, and on the hooks. */
    void gear(double u, double v) {
        spread.spot(new Spread.Spot(Spread.Beside.HANDS, 0, true, u, v, 2.6, 3.8), own.hand);
        for (int k = 0; k < Numbers.HOOKS; k++) {
            spread.spot(new Spread.Spot(Spread.Beside.HOOK, k, true, u + k * 1.4, v + 4.6, 1.2, 3.8), k < own.hooks.size() ? own.hooks.get(k) : null);
        }
        if (grown.hands()) {
            for (int k = 0; k < 2; k++) {
                spread.spot(new Spread.Spot(Spread.Beside.SPARE, k, true, u + k * 1.4, v + 9.2, 1.2, 3.8), own.spare[k]);
            }
        }
        if (grown.driver()) {
            spread.spot(new Spread.Spot(Spread.Beside.LITTLE, 0, true, u + 3.3, v + 9.2, 1.6, 1.9), own.little);
        }
    }

    /** Where the delver is shown beside their bag, seen through their own eyes: the middle between their feet, in slots; and how tall they are, in slots. */
    public static final double[] SHOWN = {0, 4.6, 9.6};

    // ------------------------------------------------------------------ using

    /** So long the use button is down before they hold up what is in their hand. */
    private static final float GUARDS = 0.15f;
    private float guarding = -1;

    /** Whether what the use button does with it waits until they let go, since holding the button holds it up. */
    private static boolean defers(Kind k) {
        return com.example.abyss.life.Weapon.of(k).guards() && k != Kind.JOINT_PICK && k != Kind.BREATH_ANCHOR && k != Kind.TORCH;
    }

    /** Holding the use button holds a weapon up before them. Whether it was only a click, and is over. */
    private boolean guards(Item i, boolean held, boolean just, float dt) {
        if (just) {
            guarding = 0;
        }
        boolean could = i != null && com.example.abyss.life.Weapon.of(i.kind()).guards();
        if (held && guarding >= 0) {
            guarding += dt;
        }
        could &= i == null || !com.example.abyss.life.Weapon.of(i.kind()).grip.both() || own.injuries.arms(Injuries.State.BROKEN) == 0;
        blade.wards(held && could && guarding >= GUARDS);
        if (!held && guarding >= 0) {
            boolean click = guarding < GUARDS;
            guarding = -1;
            return click && could && defers(i.kind());
        }
        return false;
    }

    /**
     * The use button.
     *
     * @param held whether it is down
     * @param just whether it went down this very frame
     * @param dt   seconds it has been down since the last call
     */
    public void use(boolean held, boolean just, double x, double y, double z, float dx, float dy, float dz, float dt) {
        if (down() || player.rolling() || grown.stone() || bound()) {
            putting = 0;
            blade.wards(false);
            return;
        }
        if (spread != null) {
            blade.wards(false);
            return;
        }
        if (building.on) {
            blade.wards(false);
            putting = 0;
            if (just) {
                player.faceAim(FACES);
                building.build();
            }
            return;
        }
        Item i = own.hand;
        if (i != null && i.kind().sort == Kind.Sort.AUGMENT) {
            putting = held ? putting + dt : 0;
            if (putting > PUT_ON) {
                putting = 0;
                own.hand = null;
                own.putOn(i.kind(), air.age());
                if (own.learn(i.kind())) {
                    say("It is part of you now: " + i.kind().label + ". " + i.kind().does + (i.kind().works ? "" : " (Nothing here needs it yet.)"));
                }
            }
            return;
        }
        putting = 0;
        if (arts.use(i, held, just)) {
            blade.wards(false);
            return;
        }
        if (guards(i, held, just, dt)) {
            just = true; // it was a short click, and is one now that they let go
        } else if (i != null && defers(i.kind()) && dt > 0) {
            return;
        }
        if (!just || i == null || cooling > 0) {
            return;
        }
        player.faceAim(FACES);
        Kind k = i.kind();
        Stuff stuff = k == Kind.COIL ? null : Stuff.of(k); // that is for tying
        if (stuff != null) {
            int n = own.pouch.put(stuff, Stuff.in(k));
            if (n == 0) {
                say("Your pouch holds no more " + stuff.label + ".");
            } else {
                own.use();
                say("Into the pouch: " + n + " " + stuff.label + ".");
            }
            return;
        }
        if (!k.works) {
            say("You turn it over. Nothing happens that you can see.");
            return;
        }
        if (glow.use(i, k == Kind.TORCH || k == Kind.CANDLE ? floor(x, y, z, dx, dy, dz) : null)) {
            cooling = 0.25f;
            return;
        }
        if (prey != null && prey.use(i, x, y, z, dx, dy, dz)) {
            cooling = 0.4f;
            return;
        }
        switch (k) {
            case ENDLESS_ROPE -> throwRope(x, y, z, dx, dy, dz);
            case COIL -> tie(x, y, z, dx, dy, dz);
            case HAMMER, PEG -> drive(x, y, z, dx, dy, dz);
            case JOINT_PICK -> {
                BlockRaycast.Hit h = BlockRaycast.cast(world, x, y, z, dx, dy, dz, REACH + 0.6f);
                if (h != null && powers.use(Powers.Power.CUT, (float) x, (float) y, (float) z, dx, dy, dz, player.y)) {
                    cooling = 1.6f;
                    blow(0.7f);
                    learn(k);
                }
            }
            case NAIL -> nail(x, y, z, dx, dy, dz);
            case HALF_DOOR -> stand(x, y, z, dx, dy, dz);
            case JAR_OF_QUIET -> {
                if (quiet.set(!quiet.on)) {
                    learn(k);
                    say(quiet.on ? "Not a sound." : "Closed.");
                }
            }
            case UPWARD_BUCKET -> pour(x, y, z, dx, dy, dz);
            case EARLY_MAP -> map.turn();
            case ROCKSIGHT_LANTERN -> {
                double[] at = own.knows(k) ? floor(x, y, z, dx, dy, dz) : null;
                if (at != null) {
                    own.hand = null;
                    lying.drop(i, at[0], at[1] + 0.02, at[2], (float) Math.toRadians(player.yaw + 180), 0, 0, 0, air.age());
                } else {
                    learn(k);
                    say(k.does);
                }
            }
            case DEPTH_METER, BREATH_ANCHOR -> {
                learn(k);
                say(k.does);
            }
            case POWDER -> {
                double[] at = floor(x, y, z, dx, dy, dz);
                if (at != null) {
                    own.hand = null;
                    devices.add(new Device(i, at[0], at[1], at[2], 0, air.age(), 0));
                    say("The fuse is lit.");
                }
            }
            case BLOOD_RELIC -> {
                double[] at = floor(x, y, z, dx, dy, dz);
                if (at == null || Body.overlapsSolid(world, at[0] - 0.25, at[1] + 0.1, at[2] - 0.25, at[0] + 0.25, at[1] + 0.7, at[2] + 0.25)) {
                    say("It needs a clear bit of floor.");
                    return;
                }
                own.hand = null;
                devices.add(new Device(i, at[0], at[1], at[2], (float) Math.atan2(player.z - at[2], player.x - at[0]), air.age(), 0));
                say("It feels for the ground. It takes a while to root.");
            }
            case DRESSING -> {
                Injuries.Part p = own.injuries.worst();
                if (p == null) {
                    say(own.injuries.any() ? "Nothing is broken. The rest needs time, somewhere safe." : "There is nothing to bind.");
                } else if (mends(k, p)) {
                    own.use();
                    cooling = 1;
                }
            }
            case MENDING_THREAD -> {
                Injuries.Part p = own.injuries.needs(true);
                if (p == null) {
                    say(own.injuries.any() ? "There is thread in it already." : own.knows(k) ? "Nothing is hurt." : "The end of it feels its way over your arm, and finds nothing to do.");
                } else if (mends(k, p)) {
                    own.use();
                    cooling = 1;
                }
            }
            default -> {
                if (k.part != null) {
                    own.dress(i);
                    return;
                }
                double[] at = floor(x, y, z, dx, dy, dz);
                if (at != null) {
                    own.hand = null;
                    lying.drop(arts.leaves(i), at[0], at[1] + 0.02, at[2], (float) Math.toRadians(player.yaw + 180), 0, 0, 0, air.age());
                }
            }
        }
    }

    /** Uses something that heals on a part of their body. Whether it did any good, and is used up. */
    private boolean mends(Kind k, Injuries.Part p) {
        if (k == Kind.MENDING_THREAD) {
            if (!own.injuries.wind(p)) {
                say(own.injuries.of(p) == Injuries.State.FINE ? "Nothing is wrong with it." : "There is thread in it already.");
                return false;
            }
            own.learn(k);
            mender.winds(p);
            say(p.label + ": the thread winds itself round and begins to sew.");
            relay();
            return true;
        }
        if (k != Kind.DRESSING) {
            say("That heals nothing.");
            return false;
        }
        if (!own.injuries.bind(p)) {
            say(own.injuries.of(p) == Injuries.State.FINE ? "Nothing is wrong with it." : "It isn't broken. It needs time, somewhere safe.");
            return false;
        }
        say(p.label + (p.arm() || p.leg() ? ": splinted" : ": bandaged") + ". It will hold until you can rest.");
        relay();
        return true;
    }

    /** Where something can be set down that they look at: on top of a block, or before one they look at the side of. */
    double[] floor(double x, double y, double z, float dx, float dy, float dz) {
        BlockRaycast.Hit h = BlockRaycast.cast(world, x, y, z, dx, dy, dz, REACH + 0.6f);
        if (h == null) {
            return null;
        }
        // Where the look meets it, a little back from there.
        double t = meets(h, x, y, z, dx, dy, dz) - 0.12;
        double px = x + dx * t;
        double py = y + dy * t;
        double pz = z + dz * t;
        for (int k = 0; k < 16; k++) {
            if (Body.overlapsSolid(world, px - 0.05, py - 0.25, pz - 0.05, px + 0.05, py, pz + 0.05)) {
                // Down onto it, by what is left.
                double q = py;
                while (q > py - 0.27 && !Body.overlapsSolid(world, px - 0.05, q - 0.03, pz - 0.05, px + 0.05, q, pz + 0.05)) {
                    q -= 0.03;
                }
                return new double[]{px, q, pz};
            }
            py -= 0.25;
        }
        return null;
    }

    /** How far along a look the block it hits begins. */
    static double meets(BlockRaycast.Hit h, double x, double y, double z, float dx, float dy, float dz) {
        double from = 0;
        double[] o = {x, y, z};
        float[] d = {dx, dy, dz};
        int[] b = {h.x(), h.y(), h.z()};
        for (int a = 0; a < 3; a++) {
            if (Math.abs(d[a]) > 1e-6) {
                from = Math.max(from, Math.min((b[a] - o[a]) / d[a], (b[a] + 1 - o[a]) / d[a]));
            }
        }
        return from;
    }

    // ------------------------------------------------------------------ the rope

    /** Throws it over an edge near where they look, or down from where they are when there is only air. */
    private void throwRope(double x, double y, double z, float dx, float dy, float dz) {
        double flat = Math.max(0.05, Math.hypot(dx, dz));
        double fx = dx / flat;
        double fz = dz / flat;
        // Out over the ground before them, until there is none.
        for (double t = 0.6; t < 5; t += 0.25) {
            double px = x + fx * t;
            double pz = z + fz * t;
            int bx = (int) Math.floor(px);
            int bz = (int) Math.floor(pz);
            int by = (int) Math.floor(player.y - 0.05);
            if (passes(bx, by, bz) && passes(bx, by - 1, bz) && passes(bx, by - 2, bz) && passes(bx, by + 1, bz)) {
                Item i = own.hand;
                own.hand = null;
                devices.add(new Device(i, bx + 0.5, by + 1.0, bz + 0.5, (float) Math.atan2(fz, fx), air.age(), by - 2));
                learn(Kind.ENDLESS_ROPE);
                return;
            }
            if (!passes(bx, by + 1, bz) && !passes(bx, by + 2, bz)) {
                break;
            }
        }
        say("It needs an edge to hang over.");
    }

    /** Somebody else hangs a rope over an edge into a column of blocks, from so high up. Null if there is no room for one. */
    Device hangs(Item rope, double x, double y, double z) {
        int bx = (int) Math.floor(x);
        int bz = (int) Math.floor(z);
        int by = (int) Math.floor(y - 0.05);
        if (!passes(bx, by, bz) || !passes(bx, by - 1, bz)) {
            return null;
        }
        Device d = new Device(rope, bx + 0.5, by + 1.0, bz + 0.5, 0, rope.kind() == Kind.COIL ? 1 : air.age(), by - 1);
        devices.add(d);
        return d;
    }

    /** Somebody else pours an upward bucket at their feet. */
    Device pours(Item bucket, double x, double y, double z) {
        int tall = 0;
        int by = (int) Math.floor(y + 0.3);
        while (tall < COLUMN_TALL && passes((int) Math.floor(x), by + tall, (int) Math.floor(z))) {
            tall++;
        }
        if (tall < 2) {
            return null;
        }
        Device d = new Device(bucket, Math.floor(x) + 0.5, y, Math.floor(z) + 0.5, 0, air.age(), by + tall);
        devices.add(d);
        return d;
    }

    private boolean passes(int x, int y, int z) {
        int id = world.getBlock(x, y, z);
        return id != World.UNLOADED && id != VoxelType.FINE.ordinal() && !VoxelType.isSolid(id);
    }

    /** Its end runs down until it lies on something. */
    private void falls(Device d) {
        int bx = (int) Math.floor(d.x);
        int bz = (int) Math.floor(d.z);
        double end = d.kind() != Kind.ENDLESS_ROPE ? d.y - ropeLong(d.item) + d.since : Double.NEGATIVE_INFINITY;
        for (int k = 0; k < ROPE_FALLS && d.extent - 1 > end && passes(bx, (int) d.extent - 1, bz); k++) {
            d.extent--;
        }
    }

    // ------------------------------------------------------------------ pegs, and a rope that has to be tied to something

    /** Somebody cuts a rope at a height: what hung below that falls. */
    void cutRope(Device d, double at) {
        double below = at - d.extent;
        if (d.kind() != Kind.ENDLESS_ROPE && below >= 1) {
            // One long rope is two short ones then.
            d.item = d.item.keeping("" + Math.max(1, Math.round(d.y - at + d.since)));
            lying.drop(new Item(Kind.COIL).keeping("" + Math.round(below)), d.x, Math.max(d.extent, at - 1.5), d.z, d.yaw, 0.2f, 0, 0.2f, air.age());
        }
        powers.rubble(d.x, at - Math.min(2, below / 2), d.z, VoxelType.VINE, 6, 0.3);
        d.extent = Math.ceil(at);
        heard(com.example.abyss.sound.Sound.DIG_LEAVES, d.x, at, d.z, 0.5f, 1.5f);
    }

    /** How long a coil of rope is, in blocks: what somebody cut is only as long as what was left of it. */
    static int ropeLong(Item i) {
        return i.blood().matches("[0-9]{1,2}") ? Integer.parseInt(i.blood()) : i.kind() == Kind.GRAPNEL ? Numbers.GRAPNEL_LONG : Numbers.ROPE_LONG; // in the words a thing remembers, which every save has
    }

    /** Drives a peg into what they look at. */
    private void drive(double x, double y, double z, float dx, float dy, float dz) {
        Item peg = theirs(Kind.PEG);
        if (theirs(Kind.HAMMER) == null || peg == null) {
            say(peg == null ? "You have no pegs to drive." : "You need a hammer to drive it in.");
            return;
        }
        BlockRaycast.Hit h = BlockRaycast.cast(world, x, y, z, dx, dy, dz, REACH + 0.6f);
        if (h == null) {
            return;
        }
        double t = meets(h, x, y, z, dx, dy, dz);
        double[] at = {x + dx * t, y + dy * t, z + dz * t};
        // Where a round trunk or a thin root is met, not where its block begins.
        for (int k = 0; k < 40 && !Body.overlapsSolid(world, at[0] - 0.01, at[1] - 0.01, at[2] - 0.01, at[0] + 0.01, at[1] + 0.01, at[2] + 0.01); k++) {
            at[0] += dx * 0.03;
            at[1] += dy * 0.03;
            at[2] += dz * 0.03;
        }
        if (!bears(at[0] + dx * 0.02, at[1] + dy * 0.02, at[2] + dz * 0.02)) {
            say("It won't hold in that.");
            return;
        }
        int up = h.normalY();
        float yaw = up == 0 ? (float) Math.atan2(h.normalZ(), h.normalX()) : (float) Math.atan2(-dz, -dx);
        own.part(peg, 1);
        devices.add(new Device(peg.times(1), at[0], at[1], at[2], yaw, air.age(), up));
        powers.spark(h.x(), h.y(), h.z(), at[0] - dx * 0.05, at[1] - dy * 0.05, at[2] - dz * 0.05);
        cooling = 0.5f;
        blow(0.5f);
        relay();
    }

    /** The first of a kind that they have, wherever they have it; null if none. */
    private Item theirs(Kind k) {
        for (Item i : own.all()) {
            if (i.kind() == k) {
                return i;
            }
        }
        return null;
    }

    /** Whether what is at a place is hard enough to hold a peg. What isn't loaded is. */
    boolean bears(double x, double y, double z) {
        int id = cube(x, y, z);
        if (id == World.UNLOADED) {
            return true;
        }
        return VoxelType.isSolid(id) && com.example.abyss.art.Grapnel.bears(VoxelType.byId(id));
    }

    private int cube(double x, double y, double z) {
        int qx = (int) Math.floor(x * 4);
        int qy = (int) Math.floor(y * 4);
        int qz = (int) Math.floor(z * 4);
        return world.getCube(qx >> 2, qy >> 2, qz >> 2, com.example.abyss.world.voxel.FineBlocks.sub(qx & 3, qy & 3, qz & 3));
    }

    /** Whether there is wood at a place a rope can go round. */
    private boolean wood(double x, double y, double z) {
        int id = cube(x, y, z);
        if (id == World.UNLOADED || !VoxelType.isSolid(id)) {
            return id == World.UNLOADED;
        }
        VoxelType t = VoxelType.byId(id);
        return t == VoxelType.WOOD || t == VoxelType.BARK || t == VoxelType.DEADWOOD || t == VoxelType.ROTWOOD || t == VoxelType.TIMBER || t == VoxelType.PLANK || t == VoxelType.STEM || t == VoxelType.IRON;
    }

    /** Ties the coil of rope to the peg or the wood they look at, and lets it down from there, or over the nearest edge. */
    private void tie(double x, double y, double z, float dx, float dy, float dz) {
        double[] to = null;
        BlockRaycast.Hit h = BlockRaycast.cast(world, x, y, z, dx, dy, dz, REACH + 0.6f);
        double free = h == null ? REACH : distance(h, x, y, z, dx, dy, dz) + 0.35;
        double best = 0;
        double outX = 0;
        double outZ = 0;
        for (Device d : devices) {
            double s = d.kind() == Kind.PEG && on(d) == null ? sees(x, y, z, dx, dy, dz, d.x, d.y, d.z, 0.35, free) : 0;
            if (s > best) {
                best = s;
                to = new double[]{d.x, d.y, d.z};
                outX = d.extent == 0 ? Math.cos(d.yaw) : 0;
                outZ = d.extent == 0 ? Math.sin(d.yaw) : 0;
            }
        }
        if (to == null && h != null) {
            double t = meets(h, x, y, z, dx, dy, dz);
            for (int k = 0; k < 40 && to == null; k++, t += 0.03) {
                if (wood(x + dx * t, y + dy * t, z + dz * t)) {
                    to = new double[]{x + dx * t, y + dy * t, z + dz * t};
                    outX = h.normalX();
                    outZ = h.normalZ();
                }
            }
        }
        if (to == null) {
            say("It needs something to hold it: a peg, or wood.");
            return;
        }
        // Straight down from there; or over an edge near it, first the way they look.
        double look = Math.atan2(dz, dx);
        double way = outX == 0 && outZ == 0 ? look : Math.atan2(outZ, outX);
        for (double run = outX == 0 && outZ == 0 ? 0.6 : 0.3; run <= Numbers.ROPE_RUNS; run += 0.25) {
            for (int k = 0; k < 16; k++) {
                double a = way + (k % 2 == 0 ? k / 2 : -(k + 1) / 2) * Math.PI / 8;
                double px = to[0] + Math.cos(a) * run;
                double pz = to[2] + Math.sin(a) * run;
                int bx = (int) Math.floor(px);
                int bz = (int) Math.floor(pz);
                int by = (int) Math.floor(to[1] - 0.05);
                if (passes(bx, by, bz) && passes(bx, by - 1, bz) && passes(bx, by - 2, bz) && open(to, bx + 0.5, bz + 0.5)) {
                    double back = Math.hypot(bx + 0.5 - to[0], bz + 0.5 - to[2]);
                    Item i = own.hand;
                    own.hand = null;
                    devices.add(new Device(i, bx + 0.5, to[1], bz + 0.5, (float) Math.atan2(bz + 0.5 - to[2], bx + 0.5 - to[0]), back, by - 2));
                    relay();
                    return;
                }
            }
        }
        say("There is nowhere near it for the rope to hang down.");
    }

    /** Drives a peg in near them and ties a rope to it, over the nearest edge they see: for pictures. */
    public void ropeBy() {
        devices.removeIf(d -> d.kind() == Kind.PEG || d.kind() == Kind.COIL);
        double yaw = Math.toRadians(player.yaw);
        for (double far = 1.5; far < 9; far += 0.5) {
            for (int k = 0; k < 9; k++) {
                double a = yaw + (k % 2 == 0 ? k / 2 : -(k + 1) / 2) * 0.12;
                double x = player.x + Math.cos(a) * far;
                double z = player.z + Math.sin(a) * far;
                for (double y = player.y + 1; y > player.y - 5; y -= 0.25) {
                    if (cube(x, y, z) == VoxelType.AIR.id() && bears(x, y - 0.25, z)) {
                        Device peg = new Device(new Item(Kind.PEG), x, y, z, (float) a, air.age(), 1);
                        devices.add(peg);
                        Item had = own.hand;
                        own.hand = new Item(Kind.COIL);
                        double ex = x - Math.cos(a) * 0.6;
                        double ez = z - Math.sin(a) * 0.6;
                        double n = Math.hypot(0.6, 0.6);
                        tie(ex, y + 0.6, ez, (float) (Math.cos(a) * 0.6 / n), (float) (-0.6 / n), (float) (Math.sin(a) * 0.6 / n));
                        own.hand = had;
                        if (on(peg) != null) {
                            for (int i = 0; i < 40; i++) {
                                falls(on(peg));
                            }
                            return;
                        }
                        devices.remove(peg);
                        break;
                    }
                }
            }
        }
    }

    /** Whether a rope can run from where it is tied to where it hangs down, just over what lies between. */
    private boolean open(double[] from, double x, double z) {
        for (double k = 0.25; k <= 1; k += 0.125) {
            double px = from[0] + (x - from[0]) * k;
            double pz = from[2] + (z - from[2]) * k;
            if (Body.overlapsSolid(world, px - 0.02, from[1] + 0.06, pz - 0.02, px + 0.02, from[1] + 0.12, pz + 0.02)) {
                return false;
            }
        }
        return true;
    }

    /** The rope that is tied to a peg, or null. */
    Device on(Device peg) {
        for (Device d : devices) {
            if (d.kind() == Kind.COIL && Math.abs(d.y - peg.y) < 0.1 && Math.hypot(d.x - Math.cos(d.yaw) * d.since - peg.x, d.z - Math.sin(d.yaw) * d.since - peg.z) < 0.1) {
                return d;
            }
        }
        return null;
    }

    /** Pegs whose rock is gone fall out, and ropes that nothing holds any more fall. */
    private void loosened() {
        for (Device d : List.copyOf(devices)) {
            if (d.kind() == Kind.PEG) {
                double in = 0.12;
                if (!bears(d.x - (d.extent == 0 ? Math.cos(d.yaw) * in : 0), d.y - d.extent * in, d.z - (d.extent == 0 ? Math.sin(d.yaw) * in : 0))) {
                    devices.remove(d);
                    lying.drop(d.item, d.x, d.y, d.z, d.yaw, 0, 0, 0, air.age());
                }
            } else if (d.kind() == Kind.BLOOD_RELIC && !Body.overlapsSolid(world, d.x - 0.2, d.y - 0.3, d.z - 0.2, d.x + 0.2, d.y - 0.02, d.z + 0.2)) {
                devices.remove(d);
                lying.drop(d.item, d.x, d.y, d.z, d.yaw, 0, 0, 0, air.age());
            } else if (d.kind() == Kind.GRAPNEL && !arts.grapnels.holds(d)) {
                devices.remove(d);
                lying.drop(Grapnels.plain(d.item), d.x, d.y - 0.2, d.z, d.yaw, 0, 0, 0, air.age());
            } else if (d.kind() == Kind.COIL && !tied(d)) {
                devices.remove(d);
                lying.drop(d.item, d.x, d.y - 0.6, d.z, d.yaw, 0, 0, 0, air.age());
            }
        }
    }

    private boolean tied(Device rope) {
        double x = rope.x - Math.cos(rope.yaw) * rope.since;
        double z = rope.z - Math.sin(rope.yaw) * rope.since;
        for (Device d : devices) {
            if (d.kind() == Kind.PEG && on(d) == rope) {
                return true;
            }
        }
        for (int k = 0; k < 27; k++) {
            if (wood(x + (k % 3 - 1) * 0.12, rope.y + (k / 3 % 3 - 1) * 0.12, z + (k / 9 - 1) * 0.12)) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ light

    /** Says every light that is the player's or near them: what they hold and wear, what lies about, their bases' and their home's. */
    public void lights(Lights to, float alpha) {
        burning = to;
        arts.art.lights(to);
        if (!down()) {
            glow.lights(to, alpha);
        }
        arts.handy.lights(to, alpha);
        for (Remains r : fallen) {
            float most = r.hand == null ? 0 : Numbers.lights(r.hand.kind());
            for (Item i : r.hooks) {
                most = Math.max(most, Numbers.lights(i.kind()));
            }
            most *= (float) (1 - 0.8 * shrouds.grown(Shrouds.of(r))); // what is under all that hardly shines
            if (near(r.x, r.y, r.z)) {
                to.still(r, r.x, r.y + 0.5, r.z, FLAME[0], FLAME[1], FLAME[2], most, r);
            }
        }
        for (Loose l : lying.all()) {
            if (near(l.x, l.y, l.z)) {
                glow.lies(to, l, alpha);
            }
        }
        for (Work w : works.all()) {
            boolean lamp = w.sort == Work.Sort.LAMP;
            float far = lamp ? Numbers.BASE_LAMP : w.shown != null ? Numbers.lights(w.shown.kind()) : 0;
            if (far > 0 && near(w.ax, w.ay, w.az)) {
                int rgb = lamp ? Furnish.RGB[w.colour] : 0xffb366;
                float most = Math.max(rgb >> 16 & 255, Math.max(rgb >> 8 & 255, rgb & 255));
                float[] c = new float[3];
                for (int k = 0; k < 3; k++) { // a tint, not a flood: what it lights keeps its own colours
                    c[k] = 0.42f * WARM[k] + 0.58f * (rgb >> 16 - 8 * k & 255) / most;
                }
                to.still(w, w.ax, w.ay + (lamp ? 0.2 : 0.3), w.az, c[0], c[1], c[2], far, w);
            }
        }
        fires.lights(to);
        for (Homes.Room r : homes.rooms()) {
            // A breath of green in a room that is closed, and more of it for a moment when it has just become one.
            float now = r.glow * (Numbers.HOME_GLOWS + 2.2f * Numbers.HOME_GLOWS * (float) Math.sin(Math.PI * Math.min(1, r.lit / Homes.CLOSES)));
            if (now >= 0.01f && near(r.middle[0], r.middle[1], r.middle[2])) {
                to.moving(r.middle[0], r.middle[1], r.middle[2], 0.35f * now, now, 0.45f * now, Math.clamp(r.wide * 2.2f + 3, 6, 18), r);
            }
        }
    }

    private static final float[] FLAME = {1, 0.70f, 0.40f};
    private static final float[] WARM = {1, 0.8f, 0.58f};

    private static void flame(Lights to, double x, double y, double z, float far, Object by) {
        to.moving(x, y, z, FLAME[0], FLAME[1], FLAME[2], far, by);
    }

    /** Whether a light there may be seen from here: as far as a base's lamps are. */
    private boolean near(double x, double y, double z) {
        return Math.abs(x - player.x) + Math.abs(y - player.y) + Math.abs(z - player.z) < 1200;
    }

    // ------------------------------------------------------------------ the nail, the door, the bucket, the keg

    private void nail(double x, double y, double z, float dx, float dy, float dz) {
        if (powers.carried().isEmpty()) {
            BlockRaycast.Hit h = BlockRaycast.cast(world, x, y, z, dx, dy, dz, REACH + 1.5f);
            if (h != null && powers.use(Powers.Power.LIFT, (float) x, (float) y, (float) z, dx, dy, dz, player.y)) {
                cooling = 0.5f;
                blow(0.6f);
            }
        } else if (powers.use(Powers.Power.LIFT, (float) x, (float) y, (float) z, dx, dy, dz, player.y)) {
            // In the side they stand at, level.
            double flat = Math.max(0.05, Math.hypot(dx, dz));
            double nx = Math.floor(powers.heldX()) + 0.5;
            double ny = Math.floor(powers.heldY()) + 0.5;
            double nz = Math.floor(powers.heldZ()) + 0.5;
            for (int i = 0; i < 40 && !passes((int) Math.floor(nx), (int) Math.floor(ny), (int) Math.floor(nz)); i++) {
                nx -= dx / flat * 0.1;
                nz -= dz / flat * 0.1;
            }
            devices.add(new Device(own.hand, nx, ny, nz, (float) Math.atan2(-dz, -dx), air.age(), 0));
            own.hand = null;
            learn(Kind.NAIL);
        } else {
            say("There is no room for it there.");
        }
    }

    private void stand(double x, double y, double z, float dx, float dy, float dz) {
        double[] at = floor(x, y, z, dx, dy, dz);
        if (at == null || Body.overlapsSolid(world, at[0] - 0.25, at[1] + 0.1, at[2] - 0.25, at[0] + 0.25, at[1] + 1.4, at[2] + 0.25)) {
            say("It won't stand there.");
            return;
        }
        Item i = own.hand;
        own.hand = i.count() > 1 ? i.times(1) : null;
        double id = air.age() + 1; // never 0: that is a half by itself
        Device other = null;
        for (Device d : devices) {
            if (d.kind() == Kind.HALF_DOOR && d.extent == 0) {
                other = d;
            }
        }
        if (other != null) {
            other.extent = id;
        }
        devices.add(new Device(i.times(1), at[0], at[1], at[2], (float) Math.atan2(z - at[2], x - at[0]), id, other == null ? 0 : id));
        doored = 1;
    }

    /** Walks them out of the other half of a door they walk into. */
    private void through() {
        if (doored > 0) {
            return;
        }
        for (Device d : devices) {
            if (d.kind() != Kind.HALF_DOOR || d.extent == 0 || Math.abs(player.y - d.y) > 1.2) {
                continue;
            }
            double cos = Math.cos(d.yaw);
            double sin = Math.sin(d.yaw);
            double ox = player.x - d.x;
            double oz = player.z - d.z;
            if (Math.abs(ox * cos + oz * sin) > 0.24 || Math.abs(-ox * sin + oz * cos) > 0.62) {
                continue;
            }
            for (Device o : devices) {
                if (o != d && o.kind() == Kind.HALF_DOOR && o.extent == d.extent) {
                    // In at one face, out at the other half's face.
                    boolean front = player.vx * cos + player.vz * sin < 0;
                    double turn = o.yaw - d.yaw + (front ? Math.PI : 0);
                    float vx = player.vx;
                    float vz = player.vz;
                    double c = Math.cos(turn);
                    double s = Math.sin(turn);
                    player.teleport(o.x + Math.cos(o.yaw) * 0.7, o.y + 0.05, o.z + Math.sin(o.yaw) * 0.7);
                    player.vx = (float) (vx * c - vz * s);
                    player.vz = (float) (vx * s + vz * c);
                    player.turn((float) Math.toDegrees(turn));
                    doored = 0.8f;
                    learn(Kind.HALF_DOOR);
                    return;
                }
            }
        }
    }

    private void pour(double x, double y, double z, float dx, float dy, float dz) {
        double[] at = floor(x, y, z, dx, dy, dz);
        if (at == null) {
            return;
        }
        int bx = (int) Math.floor(at[0]);
        int bz = (int) Math.floor(at[2]);
        int by = (int) Math.floor(at[1] + 0.3);
        int tall = 0;
        while (tall < COLUMN_TALL && passes(bx, by + tall, bz)) {
            tall++;
        }
        if (tall < 2) {
            say("There is no room for it to rise.");
            return;
        }
        devices.add(new Device(own.hand, bx + 0.5, at[1], bz + 0.5, (float) Math.atan2(dz, dx), air.age(), by + tall));
        own.hand = null;
        cooling = 1;
        learn(Kind.UPWARD_BUCKET);
    }

    private void burns(Device d) {
        if (air.age() - d.since < FUSE) {
            return;
        }
        devices.remove(d);
        powers.blast((int) Math.floor(d.x), (int) Math.floor(d.y + 0.2), (int) Math.floor(d.z), KEG_BLAST);
        blown(d.x, d.y, d.z, KEG_BLAST);
    }

    /** They set off a blast somewhere. */
    public void blown(double x, double y, double z, double radius) {
        shove(x, y, z, radius);
        if (town != null) {
            town.blast(x, y, z, radius);
        }
        if (prey != null) {
            prey.blast(x, y, z, radius);
        }
    }

    /** They dug a block away. */
    public void broke(int x, int y, int z) {
        if (town != null) {
            town.broke(x, y, z);
        }
    }

    /** What a blast does to whoever set it off, if they are near. */
    private void shove(double x, double y, double z, double radius) {
        double ox = player.x - x;
        double oy = player.y + 0.9 - y;
        double oz = player.z - z;
        double d = Math.sqrt(ox * ox + oy * oy + oz * oz);
        if (d < radius * 2.2) {
            double near = 1 - d / (radius * 2.2);
            player.vx += (float) (ox / Math.max(0.5, d) * near * 16);
            player.vy += (float) (6 * near + oy / Math.max(0.5, d) * near * 10);
            player.vz += (float) (oz / Math.max(0.5, d) * near * 16);
            body.blown((float) near);
        }
    }

    /** What there is to climb where the player is. */
    private boolean climbs(double x, double y, double z, double[] out) {
        out[5] = out[6] = out[7] = 0;
        for (Work w : works.all()) {
            if (w.sort == Work.Sort.LADDER && Math.abs(x - w.ax) < 0.95 && Math.abs(z - w.az) < 0.95 && y > w.ay - 0.4 && y < w.by + 1.1) {
                // On the side of it they are at.
                double cos = Math.cos(w.yaw);
                double sin = Math.sin(w.yaw);
                double before = (x - w.ax) * cos + (z - w.az) * sin;
                if (Math.abs(before) < 0.85 && Math.abs((x - w.ax) * sin - (z - w.az) * cos) < 0.6) {
                    double off = before < 0 ? -0.45 : 0.45;
                    out[0] = w.ax + cos * off;
                    out[1] = w.az + sin * off;
                    out[2] = w.by + 0.35;
                    out[3] = w.ay;
                    out[4] = 0;
                    out[5] = -cos * Math.signum(off);
                    out[6] = -sin * Math.signum(off);
                    out[7] = 0.4;
                    return true;
                }
            }
        }
        for (Device d : devices) {
            if (d.rope() && Math.abs(x - d.x) < ROPE_REACH && Math.abs(z - d.z) < ROPE_REACH && y > d.extent - 0.5 && y < d.y + 1.1) {
                out[0] = d.x;
                out[1] = d.z;
                out[2] = d.y + 0.2;
                out[3] = d.extent;
                out[4] = 0;
                double[] side = Hung.side(world, d);
                out[5] = side[0];
                out[6] = side[1];
                out[7] = Hung.HELD;
                return true;
            }
            if (d.kind() == Kind.UPWARD_BUCKET && Math.hypot(x - d.x, z - d.z) < COLUMN_WIDE && y > d.y - 0.5 && y < d.extent + 1) {
                out[0] = d.x;
                out[1] = d.z;
                out[2] = d.extent;
                out[3] = d.y;
                out[4] = 5.5;
                return true;
            }
        }
        return player.gifts.grips.at(x, y, z, out);
    }

    // ------------------------------------------------------------------ what augments do at the press of a key

    /** The key for what has grown into them goes down: which of it that is, {@link Grown} knows. */
    public void gift(double x, double y, double z, float dx, float dy, float dz) {
        if (!down()) {
            grown.press(x, y, z, dx, dy, dz);
        }
    }

    /**
     * They stream through a thin wall they look at.
     *
     * @param asks only whether they could
     */
    boolean streams(double x, double y, double z, float dx, float dy, float dz, boolean asks) {
        if (own.wears(Kind.SWARM) && !player.gifts.streaming) {
            BlockRaycast.Hit h = BlockRaycast.cast(world, x, y, z, dx, dy, dz, 2.6f);
            if (h != null) {
                double from = meets(h, x, y, z, dx, dy, dz);
                int thick = 2 + (int) (own.growth(Kind.SWARM, air.age()) * (STREAM - 2));
                for (double t = from + 0.6; t < from + thick; t += 0.25) {
                    double px = x + dx * t;
                    double py = y + dy * t - Player.EYE_HEIGHT;
                    double pz = z + dz * t;
                    if (!Body.overlapsSolid(world, px - 0.3, py + 0.02, pz - 0.3, px + 0.3, py + 1.8, pz + 0.3)) {
                        if (asks) {
                            return true;
                        }
                        var g = player.gifts;
                        g.streaming = true;
                        g.streamX = dx * STREAM_SPEED;
                        g.streamY = dy * STREAM_SPEED;
                        g.streamZ = dz * STREAM_SPEED;
                        streams = (float) (t / STREAM_SPEED);
                        return true;
                    }
                }
                if (!asks) {
                    say("It is too thick to get through.");
                }
            }
        }
        return false;
    }

    /** They call their weather up, or send it off. */
    void weather() {
        if (!mist.set(!mist.on)) {
            say("The clouds are still gathering.");
        }
    }

    // ------------------------------------------------------------------ building

    /** Takes the pouch out, to build, or puts it away. */
    public void pouch() {
        if (down()) {
            return;
        }
        close();
        building.toggle();
    }

    /** Whether they build. */
    /** Whether they are at something that has to be aimed from far off. */
    public boolean aims() {
        return arts.aims();
    }

    public boolean builds() {
        return building.on;
    }

    /** Lets go of what they began to build, or puts the pouch away. False if it wasn't out. */
    public boolean unbuild() {
        if (building.on && !building.cancel()) {
            building.toggle();
            return true;
        }
        return building.on;
    }

    /** Lets so many seconds go by in the rooms there are: for pictures. */
    public void homely(float seconds) {
        for (Homes.Room r : homes.rooms()) {
            r.lit = seconds;
            r.glow = Math.min(1, seconds);
        }
    }

    /** Whether a place is in a closed room: for pictures. */
    public boolean shut(double x, double y, double z) {
        homes.look(x, y, z);
        return homes.home();
    }

    /** What is at a place: for pictures. */
    public int block(int x, int y, int z) {
        return world.getBlock(x, y, z);
    }

    /** What they have just been told: for pictures. */
    public String said() {
        String s = note();
        note = "";
        return s;
    }

    /** The next colour for lamps and banners. */
    public void tint() {
        building.tint();
    }

    /** One of the things that can be built, by its number. */
    public void builds(int nr) {
        building.pick(nr);
    }

    /** What the wheel turns to while they build. */
    public void builds(Work.Sort s) {
        building.choose(s);
    }

    /** Whether something is where nobody but the town builds. */
    boolean kept(Work w) {
        return town != null && town.kept(w);
    }

    /** They built something. */
    void built(Work w) {
        handling.built(w, false);
        blow(0.4f);
        landed = true;
    }

    /** Whatever was built and has something of itself there is gone, with all that was in it: nothing falls out of it. What it held up comes down. */
    void unbuilt(com.example.abyss.world.power.Slice.Through there) {
        for (Work w : List.copyOf(works.all())) {
            boolean hit = false;
            com.example.abyss.build.Cubes c = w.cubes();
            for (int k = 0; k < c.size() && !hit; k++) {
                long at = c.at(k);
                hit = there.at((com.example.abyss.build.Cubes.x(at) + 0.5) / 4, (com.example.abyss.build.Cubes.y(at) + 0.5) / 4, (com.example.abyss.build.Cubes.z(at) + 0.5) / 4);
            }
            if (!hit || works.byId(w.id()) != w) {
                continue;
            }
            for (Work o : works.remove(w)) {
                handling.built(o, true);
                if (spread != null && spread.whose == o) {
                    close();
                }
            }
        }
    }

    /** Something that stands in a base and isn't a wall is cut through: it falls, and what was in it lies there. */
    void cutWorks(com.example.abyss.art.Fan f) {
        for (Work w : List.copyOf(works.all())) {
            switch (w.sort) {
                case LAMP, BANNER, CHEST, SHELF, LIFT -> {
                    if (Math.abs(w.ax - f.x()) < f.far() + 1 && Math.abs(w.az - f.z()) < f.far() + 1
                            && (f.crosses(w.ax, w.ay - 0.4, w.az, w.ax, w.ay + 0.9, w.az) >= 0 || f.crosses(w.ax - 0.3, w.ay + 0.2, w.az - 0.3, w.ax + 0.3, w.ay + 0.2, w.az + 0.3) >= 0)) {
                        for (Work o : works.remove(w)) {
                            fell(o);
                        }
                    }
                }
                default -> {
                }
            }
        }
    }

    /** Something that was built has lost its hold: it comes down in pieces. */
    private void fell(Work w) {
        powers.crumble(w.cubes());
        handling.built(w, true);
        if (spread != null && spread.whose == w) {
            close();
        }
        if (w.shown != null) {
            lying.drop(w.shown, w.ax, w.ay, w.az, w.yaw, 0, 0, 0, air.age());
        }
        if (w.bag != null) {
            for (Item i : w.bag.items()) {
                lying.drop(i, w.ax, w.ay, w.az, w.yaw, 0, 0, 0, air.age());
            }
        }
    }

    // ------------------------------------------------------------------ striking

    /** Whether the button went down on a block that what they hold takes apart, with nobody in the way: then it is work for as long as it is down, and else a fight. */
    private boolean toils;
    private boolean pressed;

    /** The left button is down. The click that put away what was open isn't a blow as well, however long it lasts: they have to let go first. */
    public void press(boolean down) {
        boolean fresh = down && !pressed;
        pressed = down;
        if (!down) {
            arts.press(false);
            blade.press(false);
            aiming.press(false);
            spent = toils = false;
            return;
        }
        if (spent) {
            return;
        }
        if (building.on) {
            if (spread == null && !down()) {
                spent = true;
                building.takeDown();
            }
            return;
        }
        opening.up();
        if (arts.press(true)) {
            return;
        }
        if (aiming.bow()) {
            aiming.press(true);
            return;
        }
        if (fresh) {
            toils = toils();
            if (!toils && !loaded() && own.hand != null && arts.weapon().grip.both() && own.injuries.arms(Injuries.State.BROKEN) > 0) {
                say("That takes both hands.");
                spent = true;
                return;
            }
            if (!toils && loaded()) {
                shoves(); // both arms are full: what is in them does the pushing
                spent = true;
                return;
            }
        }
        if (toils) {
            strike();
        } else {
            blade.press(true);
        }
    }

    /** Whether they have something long in their hand to hop along with. */
    boolean leans() {
        return own.hand != null && switch (own.hand.kind()) {
            case STAFF, SPEAR, BROOM, HOE, PADDLE, ROD -> true;
            default -> false;
        };
    }

    /** Whether their arms are wound so fast to them that they can't move them. */
    boolean bound() {
        return prey != null && prey.fast();
    }

    /** How quickly their arms do anything, of how quickly they would: what is hurt and what is wound round them slows them. */
    float arms() {
        return own.injuries.work() * (prey == null ? 1 : 1 - 0.6f * prey.swathed());
    }

    /** Whether they carry something in both arms. */
    private boolean loaded() {
        return own.hand != null && Things.of(own.hand.kind()).grip() == Things.Grip.ARMS;
    }

    /** Whether what they look at is something to work on with what they hold, and nobody is there to fight. */
    private boolean toils() {
        Kind k = own.hand == null ? null : own.hand.kind();
        if (k == Kind.SWORD || arts.fights(k)) {
            return false;
        }
        double yaw = Math.toRadians(player.aimYaw());
        double pitch = Math.toRadians(player.aimPitch());
        float dx = (float) (Math.cos(pitch) * Math.cos(yaw));
        float dy = (float) Math.sin(pitch);
        float dz = (float) (Math.cos(pitch) * Math.sin(yaw));
        double y = player.y + player.eyes();
        BlockRaycast.Hit h = BlockRaycast.cast(world, player.x, y, player.z, dx, dy, dz, REACH + 0.6f);
        if (h == null) {
            return false;
        }
        Works.Look grown = works.look(player.x, y, player.z, dx, dy, dz, REACH + 0.6);
        boolean work = bite(k, made(h)) > 0 || grown != null && grown.work() != null && grown.work().sort == Work.Sort.GROWTH;
        return work && !blade.faces();
    }

    /** The left button did something else already: no blow before they have let go of it. */
    public void spend() {
        spent = true;
    }

    /** One blow with what they hold, or their fist: at a block if that is what they work on, and else at whoever is there. */
    public void strike() {
        opening.up();
        if (!fights()) {
            return;
        }
        if (toils || toils()) {
            if (swung >= swing && !blade.swing().on()) {
                blow(Numbers.swing(own.hand == null ? null : own.hand.kind()));
                landed = false;
            }
        } else if (swung >= swing) {
            blade.act(blade.way(), false);
        }
    }

    /** Pushes whoever is before them with both hands. */
    public void shoves() {
        opening.up();
        if (fights() && own.injuries.arms(Injuries.State.BROKEN) < 2) {
            blade.shoves();
        }
    }

    /** Whether they hold things in their left hand, because the other one doesn't. */
    boolean leftly() {
        return own.injuries.of(Injuries.Part.RIGHT_ARM).compareTo(Injuries.State.BROKEN) >= 0 && own.injuries.of(Injuries.Part.LEFT_ARM).compareTo(Injuries.State.BROKEN) < 0;
    }

    /** An arm or a leg of theirs is off. */
    public void lost(Injuries.Part p) {
        say(p.label + (p.arm() ? " is gone. What the other can't hold falls." : " is gone."));
        heard(com.example.abyss.sound.Sound.TOWN_CHOP, player.x, player.y + 1, player.z, 1, 0.8f);
        blade.strewn.drips(player.x, player.y + (p.arm() ? 1.1 : 0.5), player.z, 0, 0.5f, 0, 16, 2.4f);
        if (p == Injuries.Part.RIGHT_ARM && own.hand != null) {
            knocked(); // it goes with the arm
        }
        grips();
    }

    /** What they hold is knocked out of their hand, and lands a step or two away. */
    void knocked() {
        Item i = own.hand;
        if (i == null || loaded()) {
            return;
        }
        own.hand = null;
        i = arts.leaves(i);
        double way = Math.toRadians(player.yaw) + 0.9 + 1.2 * Math.sin(clock * 7);
        lying.drop(i, player.x + Math.cos(way) * 0.3, player.y + 1.1, player.z + Math.sin(way) * 0.3, (float) way, (float) Math.cos(way) * 2.6f, 2.4f, (float) Math.sin(way) * 2.6f, air.age());
        say("It is knocked out of your hand.");
        relay();
    }

    /** What they hold up breaks. */
    void breaks() {
        Item i = own.hand;
        if (i == null) {
            return;
        }
        own.hand = null;
        heard(com.example.abyss.sound.Sound.WOOD_BREAKS, player.x, player.y + 1.2, player.z, 1, 1);
        say(i.kind().label + ": broken in two.");
        relay();
    }

    /** Whether they are in a state to strike. */
    boolean fights() {
        return !bound() && spread == null && !down() && !player.rolling() && !body.away() && !grown.stone();
    }

    public String spar(String what, boolean still) {
        return spar(what, still, Kind.SWORD);
    }

    /** How many creatures have come to be practised on. */
    private int sparred;

    /**
     * Somebody or something to try a weapon on, a few steps ahead: a person who lets it happen, one who fights back, or a creature by its
     * name, which may stand {@code still} until the first blow; none sends them away. Nobody minds what is done to a person who came for this.
     *
     * @param theirs what the person has in their hand, or null for their fists
     * @return what is wrong, or null
     */
    public String spar(String what, boolean still, Kind theirs) {
        boolean many = what.equals("gang");
        boolean able = what.equals("delver");
        boolean person = what.equals("person") || what.startsWith("guard") || what.equals("fight") || many || able;
        if (what.equals("none")) {
            if (town != null) {
                town.rests();
            }
            if (prey != null) {
                prey.pit.natural();
            }
            return null;
        }
        double yaw = Math.toRadians(player.yaw);
        // As far off as one would stand to use it on them.
        double far = person ? Math.max(1.35, com.example.abyss.life.Weapon.of(own.hand == null ? null : own.hand.kind()).reach - 0.8) : 3.3;
        double x = player.x + Math.cos(yaw) * far;
        double z = player.z + Math.sin(yaw) * far;
        double y = com.example.abyss.life.Footing.ground(world, x, player.y, z, 2, 4);
        if (Double.isNaN(y)) {
            return "There is no level ground ahead of you to stand on.";
        }
        if (person) {
            if (town == null) {
                return "The town isn't there yet.";
            }
            if (!town.spars(x, y, z, !what.equals("person") && !what.equals("guard"), what.startsWith("guard"), able, false, theirs)) {
                return "There is nobody who could come.";
            }
            for (int i = 0; many && i < 2; i++) {
                double side = yaw + (i == 0 ? 0.7 : -0.7);
                double bx = player.x + Math.cos(side) * (far + 1.2);
                double bz = player.z + Math.sin(side) * (far + 1.2);
                double by = com.example.abyss.life.Footing.ground(world, bx, player.y, bz, 2, 4);
                if (!Double.isNaN(by)) {
                    town.spars(bx, by, bz, true, false, false, true, theirs);
                }
            }
        } else {
            if (prey == null) {
                return "There are no creatures here.";
            }
            if (prey.safe(x, y, z)) {
                return "No creature comes this close to the town. Go some way off from it.";
            }
            String kind = switch (what) {
                case "goat", "goats" -> "GOATS";
                case "ox", "oxen" -> "OXEN";
                case "cat" -> "CAT";
                case "crab" -> "PACKWEARER";
                default -> com.example.abyss.mob.Called.kind(what);
            };
            if (kind == null) {
                return "There is no such creature.";
            }
            prey.pit.empty();
            if (town != null) {
                town.rests(); // it comes instead of whoever was there
            }
            try {
                // Each has a home of its own, or whoever comes after one that was killed would be as dead.
                if (prey.pit.put(kind, x, y, z, yaw + Math.PI, 7 + sparred++) == 0) {
                    prey.pit.natural();
                    return "There is no place for one here. /creature takes you to where they live.";
                }
                prey.pit.turn(0, yaw + Math.PI / 2);
                prey.pit.bold(still);
            } catch (IllegalArgumentException e) {
                return "There is no such creature.";
            }
        }
        return null;
    }

    /** Where the right elbow of whoever they practise on is, or null. */
    public double[] elbow() {
        com.example.abyss.life.Person p = town == null ? null : town.sparring();
        return p == null ? null : p.elbow();
    }

    /** Whether whoever they practise on has given up. */
    public boolean spared() {
        return town != null && town.sparring() != null && town.sparring().yields();
    }

    /** Whoever they practise on is thrown up into the air, that fast: for films. */
    public void hurls(float up) {
        com.example.abyss.life.Person p = town.sparring();
        if (p != null) {
            town.folk.flings(town, p, 1, up, 0);
        }
    }

    /** Where whoever they practise on is, and which way a creature looks; or null. */
    public double[] sparring() {
        com.example.abyss.life.Person p = town == null ? null : town.sparring();
        if (p != null) {
            return new double[]{p.x(), p.y(), p.z()};
        }
        if (prey == null || prey.pit.all().isEmpty()) {
            return null;
        }
        Pit.Seen s = prey.pit.all().getFirst();
        return new double[]{s.x(), s.y(), s.z(), s.yaw()};
    }

    /** Where the weapon in their hand is, to stop somebody's blow with, or null. */
    double[] steel() {
        return own.hand == null || !fights() || player.gifts.way != com.example.abyss.entity.Gifts.Way.FOOT || !com.example.abyss.life.Steel.is(own.hand.kind()) ? null
                : com.example.abyss.life.Steel.held(player.x, player.y, player.z, Math.toRadians(blade.swing().on() ? blade.yaw() : player.yaw), Math.toRadians(blade.pitch()),
                blade.swing(), own.hand.kind(), 1);
    }

    /** Every frame: how the look moves is part of how a blow does. */
    public void looks(float dt) {
        blade.looks(dt);
    }

    private void blow(float seconds) {
        swung = 0;
        bounced = -1;
        swing = seconds / arms() / body.chill.hands();
        player.faceAim(seconds);
    }

    /** The blow lands on what they look at then. */
    private void land() {
        double yaw = Math.toRadians(player.aimYaw());
        double pitch = Math.toRadians(player.aimPitch());
        float dx = (float) (Math.cos(pitch) * Math.cos(yaw));
        float dy = (float) Math.sin(pitch);
        float dz = (float) (Math.cos(pitch) * Math.sin(yaw));
        double x = player.x;
        double y = player.y + player.eyes();
        double z = player.z;
        BlockRaycast.Hit h = BlockRaycast.cast(world, x, y, z, dx, dy, dz, REACH + 0.6f);
        Kind k = own.hand == null ? null : own.hand.kind();
        Blade.Landed l = blade.lands(k, new float[]{dx, dy, dz}, h == null ? 9 : distance(h, x, y, z, dx, dy, dz) + 0.05);
        if (l == Blade.Landed.BOUNCED) {
            bounced = swung;
            swing = Math.max(swing, swung + 0.45f / arms() / body.chill.hands());
        }
        if (l != Blade.Landed.NOBODY) {
            return;
        }
        hews(h, k, x, y, z, dx, dy, dz);
    }

    /** What a blade does to what grows there, or stands there, when it meets nobody. */
    void hews(float dx, float dy, float dz) {
        double y = player.y + player.eyes();
        hews(BlockRaycast.cast(world, player.x, y, player.z, dx, dy, dz, REACH + 0.6f), own.hand == null ? null : own.hand.kind(), player.x, y, player.z, dx, dy, dz);
    }

    private void hews(BlockRaycast.Hit h, Kind k, double x, double y, double z, float dx, float dy, float dz) {
        if (h == null) {
            return;
        }
        Works.Look grown = works.look(x, y, z, dx, dy, dz, REACH + 0.6);
        if (grown != null && grown.work() != null && grown.work().sort == Work.Sort.GROWTH) {
            powers.spark(h.x(), h.y(), h.z(), x + dx * grown.far(), y + dy * grown.far(), z + dz * grown.far());
            cut(grown.work(), grown.cube(), k != null && (cuts(k) || bite(k, VoxelType.BARK.id()) > 0) ? CUTS : TEARS);
            return;
        }
        float bite = bite(k, made(h)) * arms();
        double t = meets(h, x, y, z, dx, dy, dz) - 0.05;
        if (bite <= 0) {
            return;
        }
        powers.spark(h.x(), h.y(), h.z(), x + dx * t, y + dy * t, z + dz * t);
        long key = (long) h.x() << 40 ^ (long) h.y() << 20 & 0xFFFFF00000L ^ h.z() & 0xFFFFFL;
        hewnSo = key == hewn ? hewnSo + bite : bite;
        hewn = key;
        if (hewnSo >= 1) {
            hewnSo = 0;
            gather(h.x(), h.y(), h.z());
            powers.chip(h.x(), h.y(), h.z());
            broke(h.x(), h.y(), h.z());
            witness.broke();
        }
    }

    /** What a block is made of goes into the pouch, as it is taken apart. */
    private void gather(int x, int y, int z) {
        int[] cubes = new int[Stuff.values().length];
        for (int s = 0; s < 64; s++) {
            int id = world.getCube(x, y, z, s);
            Stuff stuff = id <= 0 || !VoxelType.isSolid(id) ? null : Stuff.of(VoxelType.byId(id));
            if (stuff != null) {
                cubes[stuff.ordinal()]++;
            }
        }
        for (Stuff s : Stuff.values()) {
            if (cubes[s.ordinal()] > 0) {
                own.pouch.put(s, (int) Math.ceil(cubes[s.ordinal()] * Numbers.PER_BLOCK / 64.0));
            }
        }
    }

    /** What goes through leaves and vines. */
    private static boolean cuts(Kind k) {
        return k == Kind.KNIFE || k == Kind.GLASS_BLADE || k == Kind.SICKLE || k == Kind.SWORD || k == Kind.CLEAVER;
    }

    /** What a block is made of that was hit: of a fine one it matters whether that is silk. */
    private int made(BlockRaycast.Hit h) {
        if (h.blockId() == VoxelType.FINE.id()) {
            for (int s = 0; s < 64; s++) {
                if (world.getCube(h.x(), h.y(), h.z(), s) == VoxelType.SILK.id()) {
                    return VoxelType.SILK.id();
                }
            }
        }
        return h.blockId();
    }

    /** How much of a block one blow takes off. */
    static float bite(Kind k, int block) {
        if (block == VoxelType.SILK.id()) {
            return k == null ? 0.2f : cuts(k) || k == Kind.JOINT_PICK ? 1 : k == Kind.AXE || k == Kind.SAW ? 0.6f : 0.25f; // hands tear at it, an edge goes through
        }
        if (k == null || block < 0 || block == VoxelType.CORE.id()) {
            return 0;
        }
        VoxelType t = VoxelType.byId(block);
        boolean wood = t == VoxelType.WOOD || t == VoxelType.BARK || t == VoxelType.DEADWOOD || t == VoxelType.ROTWOOD || t == VoxelType.LEAVES || t == VoxelType.VINE || t == VoxelType.FINE;
        return switch (k) {
            case JOINT_PICK -> 1;
            case KNUCKLE_PICK -> t == VoxelType.OBSIDIAN || t == VoxelType.BASALT ? 0.5f : 0.6f;
            case PICK -> t == VoxelType.OBSIDIAN || t == VoxelType.BASALT ? 0.17f : 0.34f;
            case HAMMER, NAIL -> 0.2f;
            case AXE -> wood ? 0.5f : 0.05f;
            case SAW, CLEAVER -> wood ? 0.25f : 0;
            case KNIFE, GLASS_BLADE, SICKLE, SWORD -> t == VoxelType.LEAVES || t == VoxelType.VINE || t == VoxelType.CROP || t == VoxelType.SILK ? 0.5f : 0;
            case HOE -> t == VoxelType.DIRT || t == VoxelType.GRASS || t == VoxelType.SAND ? 0.4f : 0;
            default -> 0;
        };
    }

    /** Whether something lies or stands in a block, or is built there, so that nothing may grow there. */
    public boolean occupies(int x, int y, int z) {
        if (works.at(x, y, z) || homes.block(x, y, z)) {
            return true;
        }
        for (Loose l : lying.all()) {
            if (l.intersectsBlock(x, y, z)) {
                return true;
            }
        }
        for (Device d : devices) {
            if (d.kind() != Kind.UPWARD_BUCKET && Math.floor(d.x) == x && Math.floor(d.z) == z && y >= Math.floor(d.rope() ? d.extent : d.y) && y <= d.y + 1) {
                return true;
            }
        }
        return shrouds.above(x, y, z);
    }

    /** Whether a body lies in a block: growth closes over that in the end, but nothing else is put there. */
    public boolean lies(int x, int y, int z) {
        for (Remains r : fallen) {
            if (r.y < y + 1 && r.y + r.height > y && Math.hypot(r.x - x - 0.5, r.z - z - 0.5) < 1.3) {
                return true;
            }
        }
        return false;
    }

    /** A block is about to be put there: what lies there is put on top of it. Whether something else stands in its way. */
    boolean fills(int x, int y, int z) {
        for (Loose l : lying.all()) {
            if (l.intersectsBlock(x, y, z)) {
                l.lift(y + 1.02);
            }
        }
        return occupies(x, y, z) || lies(x, y, z);
    }

    /** Something changed at a block. */
    public void changed(int x, int y, int z) {
        shrouds.changed(x, y, z);
        lying.wake(x, y, z);
        works.changed(x, y, z);
        for (Remains r : fallen) {
            if (Math.abs(r.x - x) < 3 && Math.abs(r.z - z) < 3 && r.y - y > -2 && r.y - y < 4) {
                r.wake();
            }
        }
        if (town != null) {
            town.changed(x, y, z);
        }
        if (ruins != null) {
            ruins.changed(x, y, z);
        }
    }

    // ------------------------------------------------------------------ what the meter reads

    /** What the depth meter says, if it is at hand and they know how to read it; else "". */
    String depth() {
        if (!own.ready(Kind.DEPTH_METER)) {
            return "";
        }
        float t = air.time();
        double until = com.example.abyss.world.air.Breath.untilEruption(t);
        return String.format("%s %,.0f   %s   the breath breaks out in %d:%02d", player.y >= 0 ? "Height" : "Depth", Math.abs(player.y), Layer.forY((int) player.y).displayName(),
                (int) until / 60, (int) until % 60);
    }

    // ------------------------------------------------------------------ keeping

    /** What is the world's: what lies about, what was taken from where it was found, what is set up. */
    public void writeWorld(DataOutput out) throws IOException {
        // What hovers, flies or hangs on a line lies at their feet the next time.
        List<Loose> lent = new java.util.ArrayList<>();
        for (Item i : arts.out()) {
            lent.add(lying.drop(i, player.x, player.y + 0.3, player.z, player.yaw, 0, 0, 0, air.age()));
        }
        try {
            lying.write(out);
        } finally {
            lying.all().removeAll(lent);
        }
        finds.write(out);
        out.writeInt(devices.size());
        for (Device d : devices) {
            d.write(out);
        }
    }

    public void readWorld(DataInput in) throws IOException {
        lying.read(in);
        finds.read(in);
        for (int n = in.readInt(); n > 0; n--) {
            Device d = Device.read(in);
            if (d != null) {
                devices.add(d);
            }
        }
    }

    /** What was built. */
    public void writeWorks(DataOutput out) throws IOException {
        works.write(out);
        homes.write(out);
    }

    public void readWorks(DataInput in) throws IOException {
        works.read(in);
        homes.read(in);
    }

    /** Their knowledge book, and the village's. */
    public void writeBook(DataOutputStream out) throws IOException {
        book.write(out);
        master.write(out);
    }

    public void readBook(DataInputStream in) throws IOException {
        book.read(in);
        master.read(in);
        Ledger.begin(master, fate.hard());
    }

    /** In a save from before there was a book: it holds what they know and where they have been. */
    public void rememberBook() {
        for (Layer l : Layer.values()) {
            if (own.been(l)) {
                book.been(l);
            }
        }
        for (Kind k : Kind.values()) {
            if (k.artifact() && own.knows(k)) {
                book.met(k);
            }
        }
    }

    /** A world begins, and somebody in it. */
    public void begins(boolean hard, TownMap map) {
        fate.begins(hard);
        master.clear();
        keepers.begins();
        Ledger.begin(master, hard);
        opening.begins(map, null);
    }

    /** Whoever was there is dead for good. Somebody else has come to the delvers' house. */
    void another(Remains body) {
        close();
        if (body == null) { // the game was left while they lay there: it is the last of those that are nobody else's
            body = fallen.stream().filter(b -> fate.gone().stream().noneMatch(g -> g.since >= b.since)).max(java.util.Comparator.comparingDouble(b -> b.since)).orElse(null);
        }
        fate.another(this, body);
        this.body.begins();
        if (town != null) {
            town.another();
            opening.begins(town.map, fate.gone().getLast().name);
        }
    }

    /** For checks: whom it is about, the town they are in, and what would else take a fall, or steps up to the stone. */
    public Player player() {
        return player;
    }

    public Town town() {
        return town;
    }

    public void dies(String how) {
        body.die(how);
    }

    public void bleeds() {
        town.bleeds();
    }

    public void writeOpening(DataOutputStream out) throws IOException {
        opening.write(out);
    }

    public void readOpening(DataInputStream in, TownMap map) throws IOException {
        opening.read(in, map);
    }

    /** Who they are, and who was before them. */
    public void writeDelver(DataOutputStream out) throws IOException {
        fate.write(out);
    }

    public void readDelver(DataInputStream in) throws IOException {
        fate.read(in);
    }

    /** The bodies they left, and how they are themselves. */
    public void writeFallen(DataOutput out) throws IOException {
        body.write(out);
        out.writeInt(fallen.size());
        for (Remains r : fallen) {
            r.write(out);
        }
        for (Remains r : fallen) {
            out.writeDouble(r.grows);
        }
    }

    /** What wasn't kept of their body before there was cold; read it after {@link #readPlayer}, which knows what is hurt. */
    public void writeBody(DataOutput out) throws IOException {
        body.chill.write(out);
        own.injuries.writeThread(out);
    }

    public void readBody(DataInput in) throws IOException {
        body.chill.read(in);
        own.injuries.readThread(in);
    }

    public void readFallen(DataInput in) throws IOException {
        body.read(in);
        for (int n = in.readInt(); n > 0; n--) {
            fallen.add(Remains.read(in));
        }
        try {
            for (Remains r : fallen) {
                r.grows = in.readDouble();
            }
        } catch (java.io.EOFException e) {
            // saved before anything grew over them: it has since they died
        }
        if (body.away() && !fallen.isEmpty()) {
            body.left = fallen.getLast();
        }
    }

    /** What has happened to the town and its people. */
    public void writeTown(DataOutput out) throws IOException {
        town.write(out);
    }

    public void readTown(DataInput in) throws IOException {
        town.read(in);
    }

    /** What was opened of all that people left below. */
    public void writeBelow(DataOutput out) throws IOException {
        ruins.write(out);
    }

    public void readBelow(DataInput in) throws IOException {
        ruins.read(in);
    }

    /** What became of what lives below. */
    public void writePit(DataOutput out) throws IOException {
        prey.write(out);
    }

    public void readPit(DataInput in) throws IOException {
        prey.read(in);
    }

    /** What is the player's own. */
    public void writePlayer(DataOutput out) throws IOException {
        own.write(out);
    }

    public void readPlayer(DataInput in) throws IOException {
        own.read(in);
    }

    /** How many days it takes an augment to grow in, for who asks. */
    static double days(double seconds) {
        return seconds / Habit.DAY;
    }
}
