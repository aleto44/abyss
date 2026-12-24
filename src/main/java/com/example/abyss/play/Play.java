package com.example.abyss.play;

import com.example.abyss.entity.BlockRaycast;
import com.example.abyss.entity.Body;
import com.example.abyss.entity.Player;
import com.example.abyss.item.Bag;
import com.example.abyss.item.Belongings;
import com.example.abyss.item.Device;
import com.example.abyss.item.Finds;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Loose;
import com.example.abyss.item.Lying;
import com.example.abyss.item.Numbers;
import com.example.abyss.life.Below;
import com.example.abyss.life.Folk;
import com.example.abyss.life.Visitor;
import com.example.abyss.life.Heap;
import com.example.abyss.life.Person;
import com.example.abyss.life.Things;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.edit.Habit;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.island.TownMap;
import com.example.abyss.world.power.Powers;
import com.example.abyss.world.voxel.VoxelType;

import java.io.DataInput;
import java.io.DataOutput;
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
    private static final double COLUMN_LASTS = 45;
    private static final int COLUMN_TALL = 48;
    private static final double COLUMN_WIDE = 1.35;
    /** How far a rope gets down in a tick, in blocks. */
    private static final int ROPE_FALLS = 3;
    private static final double ROPE_REACH = 0.8;
    static final float LANTERN_SEES = 48;
    /** How long a wall can be to be streamed through, and how fast that goes. */
    private static final int STREAM = 7;
    private static final float STREAM_SPEED = 9;

    final World world;
    final Player player;
    final Air air;
    final Powers powers;

    public final Belongings own = new Belongings();
    public final Lying lying = new Lying(Things::size);
    public final Finds finds;
    public final List<Device> devices = new ArrayList<>();

    /** What is laid out in front of the player, or null. */
    Spread spread;
    Aim aim;
    /** What was found near, this tick. */
    List<Finds.Find> near = List.of();
    private String note = "";
    private double noteUntil;
    /** Seconds since the last blow began, and how long it takes. */
    float swung = 9;
    float swing = 0.5f;
    private boolean landed = true;
    /** The left button has done its work: it has to be let go of before it does anything else. */
    private boolean spent;
    /** How long an augment has been held to the chest. */
    float putting;
    /** Held up to be looked at closely. */
    boolean examining;
    final Charge mist = new Charge(14, 40);
    final Charge quiet = new Charge(60, 90);
    private float cooling;
    private float doored;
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

    public Play(World world, Player player, Air air, Powers powers, long seed) {
        this.world = world;
        this.player = player;
        this.air = air;
        this.powers = powers;
        finds = new Finds(seed);
        player.gifts.climbs = this::climbs;
        own.bag.put(Item.coins(Numbers.FIRST_COINS));
        own.bag.put(new Item(Kind.LAMP));
        own.bag.put(new Item(Kind.KNIFE));
    }

    /** The people of the town are there. */
    public void arrive(Folk folk, long seed) {
        town = new Town(this, folk, seed);
    }

    public boolean arrived() {
        return town != null;
    }

    /** From now on what is in the shelters and abandoned places below can be opened and taken. */
    public void below(Below below) {
        ruins = new Ruins(this, below);
        finds.also(ruins::lying);
        powers.keepOff(below.near::keeps);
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

    /** Whether they lie on the ground, knocked out: whatever is asked of them until they wake is let go by. */
    public boolean down() {
        return town != null && town.down();
    }

    // ------------------------------------------------------------------ telling the player something

    void say(String what) {
        note = what;
        noteUntil = clock + 4;
    }

    String note() {
        return clock < noteUntil ? note : "";
    }

    private void learn(Kind k) {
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
        if (!landed && swung > swing * 0.4f) {
            landed = true;
            land();
        }
        lying.tick(world, dt, player.x, player.y, player.z);
        near = finds.near(player.x, player.y, player.z, speed);
        if (++slow % 10 == 0) {
            undermined();
        }
        for (int i = devices.size() - 1; i >= 0; i--) {
            Device d = devices.get(i);
            switch (d.kind()) {
                case ENDLESS_ROPE -> falls(d);
                case POWDER -> burns(d);
                case UPWARD_BUCKET -> {
                    if (air.age() - d.since > COLUMN_LASTS) {
                        devices.remove(i);
                    }
                }
                default -> {
                }
            }
        }
        through();
        if (own.wears(Kind.HEARTWOOD)) {
            own.health = Math.min(Numbers.HEALTH, own.health + dt * 0.5f * own.growth(Kind.HEARTWOOD, air.age()));
        }
        mist.tick(dt);
        quiet.tick(dt);
        if (town != null) {
            town.tick(dt);
        }
        if (spread != null && spread.of != Spread.Of.OWN && (Math.hypot(player.x - spread.x, player.z - spread.z) > LEAVES || Math.abs(player.y - spread.y) > LEAVES)) {
            close();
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
        g.anchored = own.hand != null && own.hand.kind() == Kind.BREATH_ANCHOR;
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
        BlockRaycast.Hit wall = BlockRaycast.cast(world, x, y, z, dx, dy, dz, REACH + 1);
        double free = wall == null ? REACH : distance(wall, x, y, z, dx, dy, dz) + 0.35;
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
        for (Device d : devices) {
            double up = d.kind() == Kind.HALF_DOOR ? 0.7 : d.kind() == Kind.NAIL ? 0 : 0.2;
            double s = sees(x, y, z, dx, dy, dz, d.x, d.y + up, d.z, d.kind() == Kind.HALF_DOOR ? 0.6 : 0.4, free + (d.kind() == Kind.NAIL ? 2 : 0));
            if (d.kind() == Kind.ENDLESS_ROPE && s == 0 && Math.hypot(d.x - x, d.z - z) < 1.4 && y < d.y + 1 && y > d.extent && dy > 0.5f) {
                s = 0.1; // looking up along it
            }
            if (s > best && d.kind() != Kind.UPWARD_BUCKET && !(d.kind() == Kind.POWDER)) {
                best = s;
                aim = new Aim(Aim.What.DEVICE, d, d.kind().name(own.knows(d.kind())), d.kind() == Kind.ENDLESS_ROPE ? "pull it in" : d.kind() == Kind.NAIL ? "pull it out" : "take it");
            }
        }
        if (aim == null && town != null) {
            aim = town.look(x, y, z, dx, dy, dz, free);
        }
        if (aim == null && ruins != null) {
            aim = ruins.look(x, y, z, dx, dy, dz, free);
        }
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
        }, null);
    }

    String title(Item i) {
        return i.name(own.knows(i.kind()));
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
        if (down()) {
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
            case LEFT -> ruins.open(aim.of());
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
        }
    }

    /** Takes so many of something onto the pointer. */
    private void lift(Spread.Slot s, int n) {
        boolean owed = false;
        Item i;
        if (s.own()) {
            i = own.part(s.item(), n);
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
        return spread.whose instanceof Ruins.Box b ? b.bag().split(i, n) : town.takes(spread, i, n);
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
            say(held.kind().wide == held.kind().high ? "It doesn't fit there." : "It doesn't fit there. R turns it.");
            return;
        }
        if (c.joins()) {
            bag.join(c.under().place(), off(Math.min(n, c.under().item().spare()), mine));
        } else if (c.under() == null) {
            bag.add(off(n, mine), c.x(), c.y(), c.turned());
        } else if (n == held.count()) {
            Item out = c.under().item();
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
        String not = !s.own() ? "They have enough to carry." : switch (s.what()) {
            case HOOK -> Belongings.hangs(k) ? null : "That doesn't hang on a hook.";
            case HEAD -> k.part == Kind.Part.HEAD ? null : "That isn't worn there.";
            case BODY -> k.part == Kind.Part.BODY ? null : "That isn't worn there.";
            case PURSE -> k.heaps() ? null : "Only money goes in the purse.";
            case HANDS -> null;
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
            case HOOK -> s.nr() < own.hooks.size() ? own.hooks.get(s.nr()) : null;
            case HEAD -> own.clothed(Kind.Part.HEAD);
            case BODY -> own.clothed(Kind.Part.BODY);
            case PURSE -> own.bag.purse();
        };
    }

    private void set(Spread.Spot s, Item i) {
        switch (s.what()) {
            case HANDS -> own.hand = i;
            case HOOK -> own.hang(s.nr(), i);
            case HEAD, BODY -> own.clothe(i);
            case PURSE -> own.bag.add(i);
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
        if (room(d.item)) {
            devices.remove(d);
            apart(d);
            own.take(d.item);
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
        if (own.hand == null || spread != null && spread.of == Spread.Of.SHOP) {
            return;
        }
        if (!powers.carried().isEmpty()) {
            powers.letGo();
            return;
        }
        Item i = own.hand;
        own.hand = null;
        toss(i, i.kind().slots() > 15 ? 1.5f : THROW * 0.5f);
        relay();
    }

    void toss(Item i, float speed) {
        double yaw = Math.toRadians(player.aimYaw());
        double pitch = Math.toRadians(player.aimPitch());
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
        lying.drop(i, x, y, z, (float) yaw, player.vx + (float) Math.cos(yaw) * ahead * speed, 1 + (float) Math.sin(pitch) * speed, player.vz + (float) Math.sin(yaw) * ahead * speed, air.age());
    }

    /** Takes the next thing they have in hand, or the one before; nothing at all is one of them. */
    public void cycle(int step) {
        if (!powers.carried().isEmpty() || down() || spread != null) {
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
    public boolean isOpen() {
        return spread != null;
    }

    /** Holds what is in the hands up to look at closely. */
    public void examine(boolean on) {
        examining = on && spread == null;
    }

    /** Puts away what is open. What is on the pointer goes back where it was. */
    public void close() {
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
        if (spread.of != Spread.Of.OWN) {
            town.relay(spread);
            return;
        }
        double v = -own.bag.high / 2.0 - 0.4;
        mine(Spread.BESIDE, v);
        gear(-9.2, v);
        spread.spot(new Spread.Spot(Spread.Beside.HEAD, 0, true, -5.9, v, 2.6, 2.2), own.clothed(Kind.Part.HEAD));
        spread.spot(new Spread.Spot(Spread.Beside.BODY, 0, true, -5.9, v + 3, 2.6, 2.8), own.clothed(Kind.Part.BODY));
    }

    /** Lays somebody's bag out to the left, and their own to the right. How far up the grids begin. */
    private double beside(Bag theirs, String title) {
        double v = -Math.max(theirs.high, own.bag.high) / 2.0;
        spread.grid(theirs, false, title, -Spread.BESIDE - theirs.wide, v);
        mine(Spread.BESIDE, v);
        gear(Spread.BESIDE + own.bag.wide + 0.8, v);
        return v;
    }

    /** Lays out their own bag, with the purse under it. */
    void mine(double u, double v) {
        spread.grid(own.bag, true, "Your bag", u, v);
        spread.spot(new Spread.Spot(Spread.Beside.PURSE, 0, true, u, v + own.bag.rows() + 0.35, 2.4, 0.9), own.bag.purse());
    }

    /** And what they have at hand: in their hands, and on the hooks. */
    void gear(double u, double v) {
        spread.spot(new Spread.Spot(Spread.Beside.HANDS, 0, true, u, v, 2.6, 3.8), own.hand);
        for (int k = 0; k < Numbers.HOOKS; k++) {
            spread.spot(new Spread.Spot(Spread.Beside.HOOK, k, true, u + k * 1.4, v + 4.6, 1.2, 3.8), k < own.hooks.size() ? own.hooks.get(k) : null);
        }
    }

    /** Where the delver is shown beside their bag, seen through their own eyes: the middle between their feet, in slots; and how tall they are, in slots. */
    public static final double[] SHOWN = {0, 4.6, 9.6};

    // ------------------------------------------------------------------ using

    /**
     * The use button.
     *
     * @param held whether it is down
     * @param just whether it went down this very frame
     * @param dt   seconds it has been down since the last call
     */
    public void use(boolean held, boolean just, double x, double y, double z, float dx, float dy, float dz, float dt) {
        if (down()) {
            putting = 0;
            return;
        }
        if (spread != null) {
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
        if (!just || i == null || cooling > 0) {
            return;
        }
        player.faceAim(FACES);
        Kind k = i.kind();
        if (!k.works) {
            say("You turn it over. Nothing happens that you can see.");
            return;
        }
        switch (k) {
            case ENDLESS_ROPE -> throwRope(x, y, z, dx, dy, dz);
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
            case DEPTH_METER, ROCKSIGHT_LANTERN, BREATH_ANCHOR -> {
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
            case DRESSING -> {
                own.use();
                own.health = Math.min(Numbers.HEALTH, own.health + 45);
                say("That will hold.");
            }
            default -> {
                if (k.part != null) {
                    own.dress(i);
                    return;
                }
                double[] at = floor(x, y, z, dx, dy, dz);
                if (at != null) {
                    own.hand = null;
                    lying.drop(i, at[0], at[1] + 0.02, at[2], (float) Math.toRadians(player.yaw + 180), 0, 0, 0, air.age());
                }
            }
        }
    }

    /** Where something can be set down that they look at: on top of a block, or before one they look at the side of. */
    private double[] floor(double x, double y, double z, float dx, float dy, float dz) {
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
    private static double meets(BlockRaycast.Hit h, double x, double y, double z, float dx, float dy, float dz) {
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

    private boolean passes(int x, int y, int z) {
        int id = world.getBlock(x, y, z);
        return id != World.UNLOADED && id != VoxelType.FINE.ordinal() && !VoxelType.isSolid(id);
    }

    /** Its end runs down until it lies on something. */
    private void falls(Device d) {
        int bx = (int) Math.floor(d.x);
        int bz = (int) Math.floor(d.z);
        for (int k = 0; k < ROPE_FALLS && passes(bx, (int) d.extent - 1, bz); k++) {
            d.extent--;
        }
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
        devices.removeIf(d -> d.kind() == Kind.UPWARD_BUCKET);
        devices.add(new Device(own.hand, bx + 0.5, at[1], bz + 0.5, 0, air.age(), by + tall));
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
            hurt((float) (near * near * 90));
        }
    }

    void hurt(float much) {
        own.health = Math.max(0, own.health - much);
        if (town != null) {
            town.hurt();
        }
    }

    /** What there is to climb where the player is. */
    private boolean climbs(double x, double y, double z, double[] out) {
        for (Device d : devices) {
            if (d.kind() == Kind.ENDLESS_ROPE && Math.abs(x - d.x) < ROPE_REACH && Math.abs(z - d.z) < ROPE_REACH && y > d.extent - 0.5 && y < d.y + 1.1) {
                out[0] = d.x;
                out[1] = d.z;
                out[2] = d.y + 0.2;
                out[3] = d.extent;
                out[4] = 0;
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
        return false;
    }

    // ------------------------------------------------------------------ what augments do at the press of a key

    /** The key for what has grown into them: they stream through a thin wall they look at, or call up their weather. */
    public void gift(double x, double y, double z, float dx, float dy, float dz) {
        if (down()) {
            return;
        }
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
                        var g = player.gifts;
                        g.streaming = true;
                        g.streamX = dx * STREAM_SPEED;
                        g.streamY = dy * STREAM_SPEED;
                        g.streamZ = dz * STREAM_SPEED;
                        streams = (float) (t / STREAM_SPEED);
                        return;
                    }
                }
                if (!own.wears(Kind.SMALL_WEATHER)) {
                    say("It is too thick to get through.");
                }
            }
        }
        if (own.wears(Kind.SMALL_WEATHER)) {
            if (!mist.set(!mist.on)) {
                say("The clouds are still gathering.");
            }
        }
    }

    // ------------------------------------------------------------------ striking

    /** The left button is down. The click that put away what was open isn't a blow as well, however long it lasts: they have to let go first. */
    public void press(boolean down) {
        if (!down) {
            spent = false;
        } else if (!spent) {
            strike();
        }
    }

    /** The left button did something else already: no blow before they have let go of it. */
    public void spend() {
        spent = true;
    }

    /** Strikes with what they hold, or their fist. */
    public void strike() {
        if (spread != null || down()) {
            return;
        }
        if (swung >= swing) {
            blow(Numbers.swing(own.hand == null ? null : own.hand.kind()));
            landed = false;
        }
    }

    private void blow(float seconds) {
        swung = 0;
        swing = seconds;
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
        double y = player.y + Player.EYE_HEIGHT;
        double z = player.z;
        BlockRaycast.Hit h = BlockRaycast.cast(world, x, y, z, dx, dy, dz, REACH + 0.6f);
        Kind k = own.hand == null ? null : own.hand.kind();
        if (town != null && town.strike(x, y, z, dx, dy, dz, h == null ? REACH : distance(h, x, y, z, dx, dy, dz) + 0.5, k)) {
            return;
        }
        if (h == null) {
            return;
        }
        float bite = bite(k, h.blockId());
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
            powers.chip(h.x(), h.y(), h.z());
            broke(h.x(), h.y(), h.z());
        }
    }

    /** How much of a block one blow takes off. */
    static float bite(Kind k, int block) {
        if (k == null || block < 0 || block == VoxelType.CORE.id()) {
            return 0;
        }
        VoxelType t = VoxelType.byId(block);
        boolean wood = t == VoxelType.WOOD || t == VoxelType.BARK || t == VoxelType.DEADWOOD || t == VoxelType.ROTWOOD || t == VoxelType.LEAVES || t == VoxelType.VINE || t == VoxelType.FINE;
        return switch (k) {
            case JOINT_PICK -> 1;
            case PICK -> t == VoxelType.OBSIDIAN || t == VoxelType.BASALT ? 0.17f : 0.34f;
            case HAMMER, NAIL -> 0.2f;
            case AXE -> wood ? 0.5f : 0.05f;
            case SAW, CLEAVER -> wood ? 0.25f : 0;
            case HOE -> t == VoxelType.DIRT || t == VoxelType.GRASS || t == VoxelType.SAND ? 0.4f : 0;
            default -> 0;
        };
    }

    /** Whether something lies or stands in a block, so that nothing may grow there. */
    public boolean occupies(int x, int y, int z) {
        for (Loose l : lying.all()) {
            if (l.intersectsBlock(x, y, z)) {
                return true;
            }
        }
        for (Device d : devices) {
            if (d.kind() != Kind.UPWARD_BUCKET && Math.floor(d.x) == x && Math.floor(d.z) == z && y >= Math.floor(d.kind() == Kind.ENDLESS_ROPE ? d.extent : d.y) && y <= d.y + 1) {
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
        return occupies(x, y, z);
    }

    /** Something changed at a block. */
    public void changed(int x, int y, int z) {
        lying.wake(x, y, z);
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

    /** Whether they carry a light that shows what the rock hides. */
    boolean sees() {
        return own.hand != null && own.hand.kind() == Kind.ROCKSIGHT_LANTERN;
    }

    // ------------------------------------------------------------------ keeping

    /** What is the world's: what lies about, what was taken from where it was found, what is set up. */
    public void writeWorld(DataOutput out) throws IOException {
        lying.write(out);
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
