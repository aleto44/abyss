package com.example.abyss.play;

import com.example.abyss.build.Furnish;
import com.example.abyss.build.Work;
import com.example.abyss.entity.Body;
import com.example.abyss.entity.Player;
import com.example.abyss.item.Loose;
import com.example.abyss.life.Below;
import com.example.abyss.world.World;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.gen.places.Elsewhere;
import com.example.abyss.world.gen.places.Place;
import com.example.abyss.world.gen.places.Standing;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Consumer;

/**
 * Goes through the doors that lead {@link Elsewhere}: into the old hut's one room and out again by the door one came by, and down through a puddle into the
 * pool under it. Both ends of a way are so alike that whoever walks on doesn't notice where one ends and the other begins, and the world stays loaded at both.
 * <p>
 * It keeps which door they came by, and which huts are ruins: their doors are gone for good, and what was in the room is still in the room.
 */
public final class Doorways {

    /** Before the hide, and past it, they are at the other end, so far from it, in blocks; and wherever they got to past it without that. */
    private static final double AT = 0.35;
    private static final double PAST = 0.6;
    /** Nobody stands further behind a hide than this, or further to its side. */
    private static final double DEEPEST = 1.8;
    private static final double ASIDE = 0.8;
    /** Nearer to a way in than this, in blocks, what is behind it is loaded. */
    private static final double AHEAD = 48;
    /** Ticks from one look at whether the huts near by still stand to the next, and how near they are. */
    private static final int LOOKS = 30;
    private static final double LOOKED = 90;
    /** Half as wide as the hole of a puddle, for who is in it. */
    private static final double HOLE = 0.5;
    /** Eyes so far under the water outside are in the pool; so far under the pool's they are outside again. */
    private static final double UNDER = 0.25;
    private static final double OVER = 0.05;
    /** How a puddle draws in whoever steps into it, in blocks a second, and a second more; and how far down the pool it lets go. */
    private static final float SINKS = 3.2f;
    private static final float DRAWS = 30;
    private static final double LETS_GO = 13;
    /** How fast they slip to the middle of it, faster than anybody runs, in blocks a second; how much higher the ground round it may be; and who is so far off has left it. */
    private static final double SLIPS = 11;
    private static final double BANK = 1.05;
    private static final double LEFT = 0.8;
    /** How far over the water they get, to climb out onto the bank. */
    private static final double HEAVES = 0.4;
    /** How far round the place they should come out at there is looked for room. */
    private static final int ROOM = 7;

    /** A way in, seen from outside: the hut or the puddle by its key, and the middle of its door. */
    private record Way(long key, Place.Moving at) {

        double off(double x, double y, double z) {
            return Math.hypot(Math.hypot(at.x() - x, at.z() - z), at.y() - y);
        }
    }

    private final Play play;
    private final Below below;
    /** The way they came by last; null if they never went by one. */
    private Way by;
    private boolean passed;
    /** They have a foot in a puddle, and the other will follow. */
    private boolean slipping;
    /** The keys of the huts that are ruins. */
    private final Set<Long> gone = new HashSet<>();
    /** Whether the chest was put in the room. */
    private boolean furnished;

    private final Map<Long, Standing> standing = new HashMap<>();
    private int ticks;
    /** They just stepped in, and it draws them down; or they are on their way out of the water, and it doesn't. */
    private boolean sinks;
    private boolean leaves;
    /** Whether another way out is being looked for, and what was found: a list of one, or of none if there is no other. */
    private boolean asked;
    private volatile List<Way> other;
    /** What was found out for somebody, to be told on the main thread. */
    private final Queue<Runnable> told = new ConcurrentLinkedQueue<>();

    Doorways(Play play, Below below) {
        this.play = play;
        this.below = below;
        below.curtains.gone = gone::contains;
    }

    /** Whether they have gone through since this was last asked: what they see now is another place altogether. */
    public boolean passed() {
        boolean was = passed;
        passed = false;
        return was;
    }

    /** Whether they are in one of the insides. */
    public boolean inside() {
        return Elsewhere.in(play.player.x);
    }

    /** Whether the hut with this key is a ruin whose door is gone. */
    public boolean ruined(long key) {
        return gone.contains(key);
    }

    // ------------------------------------------------------------------ what is loaded

    /** Round where the world is to be loaded: round them, or while they are inside round the door they came by. */
    public double[] middle() {
        Player p = play.player;
        return inside() && by != null ? new double[]{by.at.x(), by.at.y(), by.at.z()} : new double[]{p.x, p.y, p.z};
    }

    /** The chunks that are to be there as well: the inside they are in, or the one behind the way in they are near. Null for none. */
    public int[] also() {
        Player p = play.player;
        if (inside()) {
            return Elsewhere.chunks(Elsewhere.which(p.z));
        }
        Way near = null;
        for (Place place : below.near.all()) {
            Way w = way(place);
            if (w != null && !gone.contains(w.key) && w.off(p.x, p.y, p.z) < Math.min(AHEAD, near == null ? AHEAD : near.off(p.x, p.y, p.z))) {
                near = w;
            }
        }
        return near == null ? null : Elsewhere.chunks(Elsewhere.behind(near.at));
    }

    /** The way in that a place is, or null. */
    private static Way way(Place place) {
        Place.Moving gate = Elsewhere.in(place.x) ? null : Elsewhere.gate(place);
        return gate == null ? null : new Way(place.key, gate);
    }

    /** The end of the ways that is in one of the insides, or null while it isn't known. */
    private Place.Moving end(int which) {
        for (Place p : below.near.all()) {
            if (Elsewhere.in(p.x) && Elsewhere.which(p.z) == which) {
                return Elsewhere.gate(p);
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ going through

    void tick(float dt) {
        Player p = play.player;
        boolean in = inside();
        below.near.also(in && by != null ? middle() : null);
        for (Runnable r; (r = told.poll()) != null; ) {
            r.run();
        }
        if (++ticks % LOOKS == 0) {
            looks();
        }
        if (in) {
            furnish();
            out(dt);
        } else {
            asked = false;
            other = null;
            for (Place place : below.near.all()) {
                Way w = way(place);
                if (w != null && w.off(p.x, p.y, p.z) < 8 && !gone.contains(w.key)) {
                    in(w, dt);
                }
            }
        }
    }

    private void in(Way w, float dt) {
        Player p = play.player;
        Place.Moving end = end(Elsewhere.behind(w.at));
        if (end == null) {
            return;
        }
        if (w.at.what() == Place.Works.DEEP) {
            into(w, end, dt);
            return;
        }
        double now = in(w.at, p.x, p.z);
        boolean crosses = in(w.at, p.prevX, p.prevZ) < -AT && now >= -AT || now > PAST;
        if (crosses && now < DEEPEST && beside(w.at) && pass(w.at, end)) {
            by = w;
        }
    }

    private void out(float dt) {
        Player p = play.player;
        Place.Moving end = end(Elsewhere.which(p.z));
        if (end == null) {
            return;
        }
        if (by == null || gone.contains(by.key) || Elsewhere.behind(by.at) != Elsewhere.which(p.z)) {
            another(Elsewhere.which(p.z));
        }
        if (end.what() == Place.Works.DEEP) {
            up(end, dt);
            return;
        }
        double now = in(end, p.x, p.z);
        boolean crosses = in(end, p.prevX, p.prevZ) > AT && now <= AT || now < -PAST;
        if (crosses && now > -DEEPEST && beside(end) && by != null) {
            if (!gone.contains(by.key)) {
                pass(end, by.at);
            } else if (other != null) {
                emerge(end);
            }
        }
    }

    /** How far past a hide they are, going in. */
    private static double in(Place.Moving gate, double x, double z) {
        return -((x - gate.x()) * Math.cos(gate.facing()) + (z - gate.z()) * Math.sin(gate.facing()));
    }

    /** Whether they are in the doorway, or before it or behind it, and not next to it or over it. */
    private boolean beside(Place.Moving gate) {
        Player p = play.player;
        double right = (p.x - gate.x()) * Math.sin(gate.facing()) - (p.z - gate.z()) * Math.cos(gate.facing());
        return Math.abs(right) < ASIDE && p.y > gate.y() - 0.6 && p.y < gate.y() + 1.2;
    }

    /** They are at the other end, as they were at this one: as far from the door, as fast, looking the same way. False if it isn't there yet, or no room is left. */
    private boolean pass(Place.Moving from, Place.Moving to) {
        Player p = play.player;
        double turn = to.facing() - from.facing();
        double c = Math.cos(turn);
        double s = Math.sin(turn);
        double ox = p.x - from.x();
        double oz = p.z - from.z();
        double[] at = room(to.x() + ox * c - oz * s, to.y() + p.y - from.y(), to.z() + ox * s + oz * c, 3);
        if (at == null) {
            return false;
        }
        double bx = p.prevX - p.x;
        double by = p.prevY - p.y;
        double bz = p.prevZ - p.z;
        float vx = p.vx;
        float vy = p.vy;
        float vz = p.vz;
        p.teleport(at[0], at[1], at[2]);
        p.prevX = p.x + bx * c - bz * s;
        p.prevY = p.y + by;
        p.prevZ = p.z + bx * s + bz * c;
        p.vx = (float) (vx * c - vz * s);
        p.vy = vy;
        p.vz = (float) (vx * s + vz * c);
        p.turn((float) Math.toDegrees(turn));
        passed = true;
        return true;
    }

    /** They come out where their door was, though there is none any more, and no other: wherever there is room at what is left of it. */
    private void emerge(Place.Moving end) {
        Place.Moving was = by.at;
        double out = 1.2;
        double[] at = room(was.x() + Math.cos(was.facing()) * out, was.y() + 0.05, was.z() + Math.sin(was.facing()) * out, ROOM);
        if (at != null) {
            play.player.teleport(at[0], at[1], at[2]);
            play.player.turn((float) Math.toDegrees(was.facing() - end.facing()));
        }
    }

    /**
     * Where they have room, as near as can be to a place: there, or up to so many blocks from it. Null if there is none, or while not all of it is loaded.
     */
    private double[] room(double x, double y, double z, int most) {
        World w = play.world;
        if (w.getBlock(floor(x), floor(y), floor(z)) == World.UNLOADED || w.getBlock(floor(x), floor(y) + 1, floor(z)) == World.UNLOADED) {
            return null;
        }
        double[] best = null;
        double nearest = Double.MAX_VALUE;
        for (int k = 0; k <= 4 * most; k++) {
            for (int side = 0; side < (k == 0 ? 1 : 12); side++) {
                for (int up = -2; up <= 2 * most; up++) {
                    double a = side * Math.PI / 6;
                    double qx = x + Math.cos(a) * k / 4;
                    double qy = y + up / 4.0;
                    double qz = z + Math.sin(a) * k / 4;
                    double far = k * k + 1.5 * up * up;
                    if (far < nearest && free(qx, qy, qz)) {
                        nearest = far;
                        best = new double[]{qx, qy, qz};
                    }
                }
            }
            if (k * k > nearest) {
                break;
            }
        }
        return best;
    }

    private boolean free(double x, double y, double z) {
        double half = Player.HALF_WIDTH - 0.02;
        return !Body.overlapsSolid(play.world, x - half, y + 0.02, z - half, x + half, y + play.player.height, z + half);
    }

    private static int floor(double at) {
        return (int) Math.floor(at);
    }

    // ------------------------------------------------------------------ the puddles

    /** Whether something is over a hole's water, or in it. */
    private static boolean over(Place.Moving hole, double x, double z) {
        return Math.abs(x - hole.x()) < HOLE && Math.abs(z - hole.z()) < HOLE;
    }

    /** They step into a puddle, and it is deeper than it looks. */
    private void into(Way w, Place.Moving end, float dt) {
        Player p = play.player;
        double top = w.at.y();
        falls(w.at, end);
        double off = Math.hypot(p.x - w.at.x(), p.z - w.at.z());
        if (off > LEFT || p.flying) {
            leaves = false;
            slipping = false;
        }
        if (!over(w.at, p.x, p.z) || p.flying || !play.wet(w.at.x(), top - 0.5, w.at.z())) {
            return; // or it was drained or filled in: there is no way there any more
        }
        if (p.y > top + 0.05) {
            slipping = !leaves && p.vy < 1 && (slipping || p.onGround && p.y < top + BANK);
            if (slipping) {
                slips(w.at, off, dt);
                p.vy = Math.min(p.vy, -SINKS);
            }
            return;
        }
        if (p.strokes) {
            leaves = true;
            if (p.submerged > 0) {
                // Out over the edge, in one heave: there is nothing to stand on.
                p.vy = Math.max(p.vy, (float) Math.sqrt(2 * Body.GRAVITY * Math.max(0, top + HEAVES - p.y)));
            }
            return;
        }
        if (leaves) {
            return;
        }
        slips(w.at, off, dt);
        p.vy = Math.max(Math.min(p.vy, 0) - DRAWS * dt, -SINKS);
        if (p.y + Player.EYE_HEIGHT < top - UNDER && pass(w.at, end)) {
            by = w;
            sinks = true;
        }
    }

    /**
     * Whoever puts a foot into it goes in: the hole is hardly wider than they are, and one who walks on would be over it before they fell. Whichever way they
     * were going, they slip to its middle.
     */
    private void slips(Place.Moving hole, double off, float dt) {
        Player p = play.player;
        double left = off < 1e-6 ? 0 : Math.max(0, off - SLIPS * dt) / off;
        double x = hole.x() + (p.x - hole.x()) * left;
        double z = hole.z() + (p.z - hole.z()) * left;
        if (!Body.overlapsSolid(play.world, x - Player.HALF_WIDTH, p.y + 0.01, z - Player.HALF_WIDTH, x + Player.HALF_WIDTH, p.y + Player.HEIGHT, z + Player.HALF_WIDTH)) {
            p.x = x;
            p.z = z;
        }
        p.vx = 0;
        p.vz = 0;
    }

    /** They are under it: down with them until the hole is over them, and up through it again when they want to. */
    private void up(Place.Moving end, float dt) {
        Player p = play.player;
        double top = end.y();
        if (sinks) {
            if (p.strokes || !over(end, p.x, p.z) || p.y < top - LETS_GO) {
                sinks = false;
            } else {
                p.vy = Math.max(p.vy - DRAWS * dt, -SINKS);
            }
        }
        if (!sinks && over(end, p.x, p.z) && p.y + Player.EYE_HEIGHT > top - OVER && by != null && pass(end, by.at)) {
            leaves = true;
        }
    }

    /** What falls into a puddle falls to the bottom of the pool. */
    private void falls(Place.Moving hole, Place.Moving end) {
        for (Loose l : play.lying.all()) {
            if (over(hole, l.x, l.z) && l.y < hole.y() - 0.4 && l.y > hole.y() - 8 && play.world.getBlock(floor(end.x()), floor(end.y() - 1), floor(end.z())) != World.UNLOADED) {
                float vy = l.vy;
                l.teleport(end.x() + (l.x - hole.x()) * 0.6, end.y() + l.y - hole.y(), end.z() + (l.z - hole.z()) * 0.6);
                l.vy = vy;
                l.wakes();
            }
        }
    }

    // ------------------------------------------------------------------ the room

    /** The chest that is there: put in once, and from then on it is a chest like any other. */
    private void furnish() {
        if (furnished || ticks % 10 != 0 || Elsewhere.which(play.player.z) != Elsewhere.IN_ROOM) {
            return;
        }
        double[] at = below.near.all().stream().filter(p -> Elsewhere.in(p.x)).map(Elsewhere::chest).filter(Objects::nonNull).findFirst().orElse(null);
        if (at == null || play.world.getBlock(floor(at[0]), floor(at[1]), floor(at[2])) == World.UNLOADED) {
            return;
        }
        int fx = (int) Math.round(Math.cos(at[3]));
        int fz = (int) Math.round(Math.sin(at[3]));
        for (int out = 0; out < 4; out++) {
            Work chest = Furnish.at(play.works, Work.Sort.CHEST,
                    new Furnish.Spot(floor(at[0] * 4) + out * fx, (int) Math.round(at[1] * 4), floor(at[2] * 4) + out * fz, 0, 1, 0, fx, fz), 0, new String[1]);
            if (chest != null) {
                play.works.add(chest);
                furnished = true;
                return;
            }
        }
    }

    // ------------------------------------------------------------------ ruins

    /** Looks whether the huts near by are still huts. */
    private void looks() {
        double[] m = middle();
        for (Place place : below.near.all()) {
            Way w = way(place);
            if (w == null || w.at.what() != Place.Works.HIDE || gone.contains(w.key) || w.off(m[0], m[1], m[2]) > LOOKED) {
                continue;
            }
            if (standing.computeIfAbsent(w.key, k -> Standing.of(place)).ruined(play.world)) {
                gone.add(w.key);
                standing.remove(w.key);
                if (inside() && by != null && by.key == w.key) {
                    play.say("The door you came by is gone.");
                }
            }
        }
    }

    /** The way they came by is gone, or they came by none: the nearest other that still stands is their way out now. It takes a while to know which that is. */
    private void another(int which) {
        List<Way> found = other;
        if (found != null) {
            if (!found.isEmpty()) {
                by = found.getFirst(); // and if that is a ruin by now, the next is asked for
                asked = false;
                other = null;
            }
            return;
        }
        if (asked) {
            return;
        }
        asked = true;
        Set<Long> not = Set.copyOf(gone);
        Way from = by;
        double y = from == null ? 0 : from.at.y();
        below.near.ask(ground -> {
            // The layer they were in first, and then those further and further from it: to know all of them takes long.
            List<Layer> layers = new ArrayList<>(List.of(Layer.values()));
            layers.sort(Comparator.comparingDouble(l -> Math.max(0, Math.max(y - l.getYStart(), l.getYEnd() - y))));
            Way next = null;
            for (int k = 0; k < layers.size() && next == null; k++) {
                next = ways(which == Elsewhere.IN_ROOM, layers.get(k), ground).stream().filter(w -> !not.contains(w.key) && Elsewhere.behind(w.at) == which)
                        .min(Comparator.comparingDouble(w -> from == null ? 0 : w.off(from.at.x(), y, from.at.z()))).orElse(null);
            }
            other = next == null ? List.of() : List.of(next);
        });
    }

    /** The huts of a layer, or its puddles. */
    private List<Way> ways(boolean huts, Layer layer, ProceduralGenerator ground) {
        return (huts ? Elsewhere.huts(below.near.seed(), layer, ground) : Elsewhere.puddles(below.near.seed(), layer, ground)).stream().map(Doorways::way).toList();
    }

    /** Every hut there is, or every puddle, from the top down. */
    private List<Way> all(boolean huts, ProceduralGenerator ground) {
        List<Way> ways = new ArrayList<>();
        for (Layer l : Layer.values()) {
            ways.addAll(ways(huts, l, ground));
        }
        ways.sort(Comparator.comparingDouble(w -> -w.at.y()));
        return ways;
    }

    /**
     * Finds the nearest hut that isn't a ruin, or the nearest puddle, or the one that is so many from the top. It takes a moment, and is told in a tick then.
     *
     * @param number 1 for the highest, or 0 for the nearest
     * @param then   told where one stands before it, x, y and z, and which way one looks at it, in degrees; null if there is none
     */
    public void find(boolean hut, int number, Consumer<double[]> then) {
        double[] here = middle();
        Set<Long> not = Set.copyOf(gone);
        below.near.ask(ground -> {
            List<Way> ways = all(hut, ground);
            ways.removeIf(w -> not.contains(w.key));
            Way found = number > 0 ? number <= ways.size() ? ways.get(number - 1) : null
                    : ways.stream().min(Comparator.comparingDouble(w -> w.off(here[0], here[1], here[2]))).orElse(null);
            double before = hut ? 2.4 : 1.6;
            double[] spot = found == null ? null : new double[]{found.at.x() + Math.cos(found.at.facing()) * before, found.at.y() + 0.35,
                    found.at.z() + Math.sin(found.at.facing()) * before, Math.toDegrees(found.at.facing()) + 180};
            told.add(() -> then.accept(spot));
        });
    }

    // ------------------------------------------------------------------ what is kept

    public void write(DataOutput out) throws IOException {
        out.writeByte(1);
        out.writeBoolean(furnished);
        out.writeInt(gone.size());
        for (long key : gone) {
            out.writeLong(key);
        }
        out.writeBoolean(by != null);
        if (by != null) {
            out.writeLong(by.key);
            out.writeByte(by.at.what() == Place.Works.HIDE ? 0 : 1);
            for (double v : new double[]{by.at.x(), by.at.y(), by.at.z(), by.at.facing(), by.at.size()}) {
                out.writeDouble(v);
            }
        }
    }

    public void read(DataInput in) throws IOException {
        in.readByte();
        furnished = in.readBoolean();
        gone.clear();
        for (int n = in.readInt(); n > 0; n--) {
            gone.add(in.readLong());
        }
        by = null;
        if (in.readBoolean()) {
            long key = in.readLong();
            Place.Works what = in.readByte() == 0 ? Place.Works.HIDE : Place.Works.DEEP;
            by = new Way(key, new Place.Moving(what, in.readDouble(), in.readDouble(), in.readDouble(), in.readDouble(), in.readDouble()));
        }
    }
}
