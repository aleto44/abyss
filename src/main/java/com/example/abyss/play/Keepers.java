package com.example.abyss.play;

import com.example.abyss.item.Bag;
import com.example.abyss.item.Device;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Ledger;
import com.example.abyss.item.Numbers;
import com.example.abyss.life.Person;
import com.example.abyss.life.Stranger;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Breath;
import com.example.abyss.world.air.Day;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.gen.places.Place;
import com.example.abyss.world.gen.places.Places;
import com.example.abyss.world.edit.WorldEdits;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.VoxelType;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CompletableFuture;

/**
 * Those who live in the shelters below ({@link Household}): who of them is there, what the player has done to them, and what becomes of their lamp. They come to be there when somebody
 * is near, each where they are by that time of the day; what one of them does while somebody is there is in {@link Keeper}. Main thread only.
 */
public final class Keepers {

    /** From how near on they are there, along the ground and up or down; and from how far off on nobody has to be. */
    private static final double COMES = 85;
    private static final double HIGH = 70;
    private static final double GOES = 125;
    /** So long after they died they step out of their relic, in seconds. */
    private static final double MADE = 50;
    /** So long it takes until what somebody did is known at the other lamps, in days. */
    private static final double WORD = 2;
    /** How far a keeper's light goes for whoever would draw a blade, in blocks. */
    private static final double LIGHT = 16;
    /** What the camps give for a find, of what the hall would; and what they ask, of what the town does. */
    static final double GIVES = 0.7;
    static final double ASKS = 1.5;
    /** What is left of what the hall pays when the mule has taken something up; and how many days that takes. */
    static final double MULE = 7 / 8.0;
    static final double TRIP = 2;

    /** What was between one of a household and the player. */
    static final class Past {
        boolean dead;
        double died;
        /** How often they have died: whoever steps out of a relic is not who lies there. */
        int times;
        boolean met;
        /** How much of what they have to tell they have told. */
        int told;
        Bag bag;
        /** When that was filled. */
        double filled = -1e9;
    }

    /** What has become of a household. */
    static final class Kept {
        final Household of;
        final Past[] people;
        /** Where their relic stands: x, y, z and which way it faces; null as long as nobody was there to see it. */
        double[] relic;
        /** The relic is gone from there; whoever's it was has stepped out of it somewhere else once. */
        boolean gone;
        boolean came;
        /** The player's blood is in it, and they know. */
        boolean bled;
        boolean furious;
        /** The player has hurt or robbed them; has killed one of them, which can't be mended. */
        boolean wronged;
        boolean slain;
        /** Since when nobody keeps the lamp, by the calendar; below 0 while somebody does. And who has taken it up since: "" for nobody. */
        double dark = -1;
        String heir = "";
        /** How many patches of what grows there have come in already. */
        int grown;
        /** What the player has brought them; when they last gave something, had a word, looked after somebody. */
        int fond;
        double gave = -1e9;
        double news = -1e9;
        /** What the mule has taken up, in coins, and when it is back. */
        int owed;
        double back;

        Kept(Household of) {
            this.of = of;
            people = new Past[of.people().size()];
            for (int i = 0; i < people.length; i++) {
                people[i] = new Past();
            }
        }

        boolean empty() {
            for (Past p : people) {
                if (!p.dead) {
                    return false;
                }
            }
            return true;
        }
    }

    private static final int VERSION = 1;

    private final Play play;
    private final Map<Layer, Kept> kept = new EnumMap<>(Layer.class);
    private final Map<String, CompletableFuture<Stranger.Made>> made = new java.util.HashMap<>();
    final List<Keeper> near = new ArrayList<>();
    private int ticks;
    /** When word went out of what the player did to one of them; below 0 for never. */
    private double word = -1;
    /** Where the shelters are, once somebody has asked. */
    private final Map<Layer, CompletableFuture<Place>> where = new EnumMap<>(Layer.class);

    Keepers(Play play) {
        this.play = play;
        for (Household h : Household.all()) {
            kept.put(h.layer(), new Kept(h));
        }
    }

    Kept of(Layer l) {
        return kept.get(l);
    }

    private double now() {
        return play.air.now();
    }

    private static double days(double seconds) {
        return seconds / (24 * Day.HOUR);
    }

    // ------------------------------------------------------------------ what others ask

    /** Whether somebody keeps the lamp of a shelter. */
    public boolean burns(Place p) {
        Kept k = kept.get(p.layer);
        return !p.kept() || k == null || k.dark < 0 || !k.heir.isEmpty();
    }

    /** The shelter somebody is in some room of, if its lamp burns; or null. */
    private Place house(double x, double y, double z) {
        Place at = play.ruins == null ? null : play.ruins.refuge(x, y, z);
        return at != null && at.kept() && burns(at) ? at : null;
    }

    /** Whether the player gets well where they are because somebody has let them in. */
    boolean restful() {
        Place at = house(play.player.x, play.player.y, play.player.z);
        return at != null && welcome(kept.get(at.layer));
    }

    /** Whether they have nothing against somebody staying. */
    boolean welcome(Kept k) {
        return k == null || !k.heir.isEmpty() || !k.wronged && !k.furious && (k.of.camp() || !shunned());
    }

    /** Whether somebody can sleep there, for all that whoever lives there thinks of them. */
    boolean stays(Place p) {
        return !p.kept() || !burns(p) || welcome(kept.get(p.layer));
    }

    /** Whether the keepers have heard by now what was done to one of them. */
    boolean shunned() {
        return word >= 0 && days(now() - word) > WORD;
    }

    /** What was done to somebody is known from now on to whoever comes by there. */
    void tells() {
        word = word < 0 ? now() : word;
    }

    /** Whether nobody draws a blade there: it is in the light somebody keeps. */
    boolean truce(double x, double y, double z) {
        if (play.ruins == null) {
            return false;
        }
        for (Place p : play.ruins.near()) {
            if (p.kept() && burns(p) && (Math.hypot(Math.hypot(p.x - x, p.z - z), p.y - y) < LIGHT || p.refuges.stream().anyMatch(r -> r.has(x, y + 0.5, z)))) {
                return true;
            }
        }
        return false;
    }

    private Keeper of(Person p) {
        for (Keeper k : near) {
            if (k.self.person() == p) {
                return k;
            }
        }
        return null;
    }

    /** Which of a household somebody is, from 0; -1 for anybody else. */
    public int lives(Person p) {
        Keeper k = of(p);
        return k == null ? -1 : k.nr;
    }

    String greets(Person p) {
        Keeper k = of(p);
        return k == null ? null : k.greets();
    }

    boolean menu(Town.Talk t) {
        Keeper k = of(t.who);
        return k != null && k.menu(t);
    }

    /** Whether somebody sells in one of the camps: who that is in the town's words, or null. */
    String trade(Person p) {
        Keeper k = of(p);
        return k == null || !k.house.of.camp() ? null : k.house.of.layer() == Layer.THE_EDGE ? "stovepipe" : "low lamp";
    }

    /** How well supplied a camp is, from 0 to 1: once nobody carries anything down any more, the shelves empty within a few days. */
    double supplied(Person p) {
        Keeper k = of(p);
        if (k == null) {
            return 0;
        }
        Past carries = k.house.people[k.house.people.length - 1];
        return carries.dead ? Math.clamp(1 - days(now() - carries.died) / 4, 0, 1) : 1;
    }

    // ------------------------------------------------------------------ their relics

    /** Whose relic something is that stands somewhere, if one of them gave it their blood; or null. */
    Kept whose(Item i) {
        if (i.kind() != Kind.BLOOD_RELIC) {
            return null;
        }
        for (Kept k : kept.values()) {
            if (k.of.relic() && i.knows(k.of.blood())) {
                return k;
            }
        }
        return null;
    }

    private static boolean home(Kept k, Device d) {
        return k.relic != null && Math.abs(d.x - k.relic[0]) + Math.abs(d.y - k.relic[1]) + Math.abs(d.z - k.relic[2]) < 4;
    }

    /** Where it stands in their house, or null. */
    Device relic(Kept k) {
        for (Device d : play.devices) {
            if (d.kind() == Kind.BLOOD_RELIC && home(k, d) && d.item.knows(k.of.blood())) {
                return d;
            }
        }
        return null;
    }

    /** The player gave blood to something that stood there. */
    void bled(Device d) {
        Kept k = whose(d.item);
        if (k == null || !home(k, d)) {
            return;
        }
        k.bled = true;
        for (Keeper o : near) {
            if (o.house == k && o.sees()) {
                o.finds("I SAID not that one. ...What have you done? You're in it now. You're in it for good.");
            }
        }
    }

    /** The player took something up that stood there. */
    void taken(Device d) {
        Kept k = whose(d.item);
        if (k == null || !home(k, d)) {
            return;
        }
        k.gone = true;
        k.came = false;
        if (k.empty()) {
            ends(k);
        }
        for (Keeper o : near) {
            if (o.house == k && !o.self.person().dead() && (o.sees() || o.away() < 9)) {
                o.robbed();
            }
        }
    }

    /** They have it again. */
    void brings(Kept k, Item relic, double x, double y, double z, double yaw) {
        play.devices.add(new Device(relic, x, y, z, (float) yaw, play.air.age(), 0));
        k.gone = false;
        k.came = false;
    }

    /** The one of all that the player carries which is theirs, or null. */
    Item carried(Kept k) {
        return k.of.relic() ? play.own.all().stream().filter(i -> i.kind() == Kind.BLOOD_RELIC && i.knows(k.of.blood())).findFirst().orElse(null) : null;
    }

    /** The player has been made again there: whoever lives there finds out where they came from. */
    private void steps() {
        boolean away = play.body.away();
        if (was && !away) {
            Condition.Place town = play.fate.hard() ? null : play.town.relic();
            if (town != null && Math.hypot(town.x() - play.player.x, town.z() - play.player.z) < 5 && Math.abs(town.y() - play.player.y) < 4) {
                marvel();
            }
            for (Kept k : kept.values()) {
                if (k.bled && k.relic != null && !k.furious && Math.hypot(k.relic[0] - play.player.x, k.relic[2] - play.player.z) < 5 && Math.abs(k.relic[1] - play.player.y) < 4) {
                    k.furious = true;
                }
            }
        }
        was = away;
    }

    private boolean was;
    /** How often the town's relic has given the player back. */
    private int again;

    /** It doesn't give everybody back, and nobody knows beforehand: the first times, whoever is there says something. */
    private void marvel() {
        again++;
        String[] says = again == 1 ? new String[]{"It gave you back. ...It gave you back! Do you know how many bled on that?", "Fetch somebody. Fetch anybody. It let one out."}
                : again == 2 ? new String[]{"Twice. It likes you. I don't know that I'd want it to.", "There you are again."} : new String[0];
        List<Person> about = play.town.folk.near().stream().filter(p -> !p.dead() && !p.asleep() && Math.hypot(p.x() - play.player.x, p.z() - play.player.z) < 16 && Math.abs(p.y() - play.player.y) < 5)
                .sorted(java.util.Comparator.comparingDouble(p -> Math.hypot(p.x() - play.player.x, p.z() - play.player.z))).limit(says.length).toList();
        for (int i = 0; i < about.size(); i++) {
            play.town.folk.calls(about.get(i), says[i]);
        }
    }

    /** What somebody in the town says first to one the relic has given back: until everybody has got used to it. */
    String marvels(Person p) {
        if (again < 1 || again > 2 || marvelled.size() > 5 || !marvelled.add(p.name())) {
            return null;
        }
        String[] of = {"You're the one it gave back. Forgive me. I wanted to see if you were warm.", "My brother bled on it. He's in the wall, across the falls. ...Why you?", "They say it goes by something. Nobody's ever found out what. What did you do?",
                "Does it hurt? No. Don't tell me.", "It isn't the good ones, you know. We thought it was, once. Then it gave back somebody who wasn't."};
        return of[marvelled.size() - 1 < of.length ? marvelled.size() - 1 : 0];
    }

    private final java.util.Set<String> marvelled = new java.util.HashSet<>();

    // ------------------------------------------------------------------ who is there

    void tick(float dt) {
        if (play.ruins == null || play.town == null) {
            return;
        }
        steps();
        if (ticks++ % 20 == 0) {
            writes();
            looks();
            relit();
        }
        List.copyOf(near).forEach(k -> k.tick(dt));
    }

    private void looks() {
        for (Keeper k : List.copyOf(near)) {
            if (k.away() > GOES) {
                goes(k);
            }
        }
        for (Place p : play.ruins.near()) {
            Kept k = p.kept() ? kept.get(p.layer) : null;
            if (k == null || Math.hypot(p.x - play.player.x, p.z - play.player.z) > COMES || Math.abs(p.y - play.player.y) > HIGH
                    || play.world.getBlock((int) Math.floor(p.x), (int) Math.floor(p.y), (int) Math.floor(p.z)) == World.UNLOADED) {
                continue;
            }
            stands(p, k);
            again(p, k);
            if (!burns(p)) {
                falls(p, k);
                continue;
            }
            if (k.dark >= 0) {
                k.grown = 0;
                lights(p);
                heir(p, k);
                continue;
            }
            for (int i = 0; i < k.people.length; i++) {
                int nr = i;
                if (!k.people[i].dead && at(k.of.people().get(i), i) && near.stream().noneMatch(o -> o.house == k && o.nr == nr && !o.self.person().dead())) {
                    comes(p, k, i, null);
                }
            }
        }
        for (Kept k : kept.values()) {
            follows(k);
        }
    }

    /** Whether somebody is at home that day. */
    private boolean at(Household.Member m, int nr) {
        if (m.away() == 0) {
            return true;
        }
        boolean waits = m.look().startsWith("bell") && Breath.untilEruption((float) play.air.time()) < 70; // they get in there like everybody
        return waits || Math.floorMod(Day.dayOf(now()) + nr, m.away()) != 0;
    }

    /** Their relic has always stood there. */
    private void stands(Place p, Kept k) {
        if (!k.of.relic() || k.relic != null || play.fate.hard()) {
            return;
        }
        p.posts.stream().filter(o -> o.task() == Place.Task.RELIC).findFirst().ifPresent(o -> {
            k.relic = new double[]{o.x(), o.y(), o.z(), o.facing()};
            play.devices.add(new Device(new Item(Kind.BLOOD_RELIC).given(k.of.blood()), o.x(), o.y(), o.z(), (float) o.facing(), play.air.age() - 9000, 0));
        });
    }

    /** Whoever died and has a relic there is made again at it, and knows whose doing it was. */
    private void again(Place p, Kept k) {
        Past past = k.people[0];
        if (!k.of.relic() || !past.dead || k.dark >= 0 || play.fate.hard() || Math.abs(now() - past.died) < MADE) {
            return;
        }
        Device d = relic(k);
        double[] at = d == null ? null : play.before(d);
        if (at != null) {
            past.dead = false;
            comes(p, k, 0, at).says(k.slain ? "...Again. You. That was you." : "...Again. I hate that.");
        }
    }

    /** Somebody has set down and let root what they stole from the dead: whose blood it is comes out of it, once. */
    private void follows(Kept k) {
        if (!k.gone || k.came || !k.people[0].dead || play.fate.hard()) {
            return;
        }
        for (Device d : play.devices) {
            if (d.kind() != Kind.BLOOD_RELIC || !d.item.knows(k.of.blood()) || play.rooted(d) < 1 || Math.hypot(d.x - play.player.x, d.z - play.player.z) > 60 || Math.abs(d.y - play.player.y) > 40
                    || play.world.getBlock((int) Math.floor(d.x), (int) Math.floor(d.y), (int) Math.floor(d.z)) == World.UNLOADED) {
                continue;
            }
            double[] at = play.before(d);
            if (at != null) {
                k.came = true;
                k.people[0].dead = false;
                Keeper o = comes(null, k, 0, at);
                if (o != null) {
                    o.stolen = d;
                    o.robbed();
                }
                return;
            }
        }
    }

    private CompletableFuture<Stranger.Made> looks(Household.Member m) {
        return made.computeIfAbsent(m.look(), l -> CompletableFuture.supplyAsync(() -> Stranger.keeper(l, m.role())));
    }

    /** One of a household is there from now on. @param at where, or null for wherever they are at that hour. Null if it isn't known yet how they look. */
    private Keeper comes(Place p, Kept k, int nr, double[] at) {
        Household.Member m = k.of.people().get(nr);
        var looks = looks(m);
        if (at == null && !looks.isDone()) {
            return null;
        }
        Keeper o = new Keeper(play, p, k, nr, looks.join(), at);
        near.add(o);
        return o;
    }

    void goes(Keeper o) {
        near.remove(o);
        o.leaves();
        play.town.folk.goes(o.self);
    }

    /** One of them is dead. */
    void died(Keeper o, boolean yours) {
        Kept k = o.house;
        Past past = k.people[o.nr];
        past.dead = true;
        past.died = now();
        past.times++;
        past.bag = null;
        if (yours) {
            k.slain = k.wronged = true;
            if (near.stream().anyMatch(w -> w != o && w.sees() && !w.self.person().dead())) {
                tells();
            }
        }
        if (k.empty() && (!k.of.relic() || play.fate.hard() || relic(k) == null)) {
            ends(k);
        }
    }

    /** Nobody keeps their lamp any more. */
    private void ends(Kept k) {
        if (k.dark < 0) {
            k.dark = now();
        }
    }

    // ------------------------------------------------------------------ a lamp that has burnt down

    /** Every flame in it is out, and what grows there grows in, more with every day. */
    private void falls(Place p, Kept k) {
        for (Place.Lit l : p.lit) {
            flame(l, VoxelType.LAMP, VoxelType.AIR);
        }
        VoxelType[] grows = switch (p.layer) {
            case THE_EDGE, FOREST_DEPTHS, CLOUD_FLOOR -> new VoxelType[]{VoxelType.MOSS, VoxelType.MOSS, VoxelType.LEAVES};
            case HANGING_GARDENS, UPSIDE_DOWN_FOREST -> new VoxelType[]{VoxelType.LEAVES, VoxelType.VINE, VoxelType.MOSS};
            case THE_THROAT -> new VoxelType[]{VoxelType.SHELL};
            case THE_SPLINTERS -> new VoxelType[]{VoxelType.FUNGUS, VoxelType.CAP};
            case OCEANIA -> new VoxelType[]{VoxelType.CORAL, VoxelType.SHELL};
            default -> new VoxelType[]{VoxelType.CRYSTAL};
        };
        int many = (int) Math.min(90, days(now() - k.dark) * 10);
        if (many <= k.grown || Math.hypot(p.x - play.player.x, p.z - play.player.z) > 40) { // all of it has to be loaded
            return;
        }
        k.grown = many;
        Map<List<Integer>, byte[]> cubes = new HashMap<>();
        for (int i = 0; i < many; i++) {
            Random r = new Random(p.key * 31 + i);
            // It comes in patches, through whatever room somebody lived in, thick in the middle and thin at the edge.
            Place.Post by = p.posts.get(r.nextInt(p.posts.size()));
            double mx = by.x() + r.nextGaussian() * 2.2;
            double mz = by.z() + r.nextGaussian() * 2.2;
            VoxelType what = grows[r.nextInt(grows.length)];
            double wide = 0.5 + r.nextDouble() * 1.1;
            double high = 0.3 + r.nextDouble() * 0.6;
            for (double dx = -wide; dx <= wide; dx += 0.25) {
                for (double dz = -wide; dz <= wide; dz += 0.25) {
                    double thick = 1 - Math.hypot(dx, dz) / wide + r.nextGaussian() * 0.22;
                    if (thick > 0.1) {
                        grows(cubes, mx + dx, by.y() + 1.1, mz + dz, what, thick * high > 0.5 ? 3 : thick * high > 0.25 ? 2 : 1);
                    }
                }
            }
        }
        World w = play.world;
        cubes.forEach((at, c) -> w.change(at.get(0), at.get(1), at.get(2), VoxelType.FINE, c, WorldEdits.BY_HAND, w.age()));
    }

    /** Something low grows on the first thing there is under a spot, so many cubes high: on a floor, a table, a bed. */
    private void grows(Map<List<Integer>, byte[]> cubes, double x, double y, double z, VoxelType what, int high) {
        int cx = (int) Math.floor(x * 4);
        int cz = (int) Math.floor(z * 4);
        int cy = (int) Math.floor(y * 4);
        if (cube(cubes, cx, cy, cz) != VoxelType.AIR.id()) {
            return;
        }
        for (int k = 0; k < 16; k++, cy--) {
            int under = cube(cubes, cx, cy - 1, cz);
            if (under == VoxelType.AIR.id()) {
                continue;
            }
            // Not on water, and not on itself, or it would climb with every patch that meets another.
            for (int h = 0; h < high && under != World.UNLOADED && VoxelType.isSolid(under) && under != what.id() && cube(cubes, cx, cy + h, cz) == VoxelType.AIR.id(); h++) {
                List<Integer> at = List.of(cx >> 2, cy + h >> 2, cz >> 2);
                byte[] c = cubes.get(at);
                if (c == null) {
                    c = new byte[FineBlocks.CUBES];
                    for (int s = 0; s < c.length; s++) {
                        c[s] = (byte) play.world.getCube(at.get(0), at.get(1), at.get(2), s);
                    }
                    cubes.put(at, c);
                }
                c[FineBlocks.sub(cx & 3, cy + h & 3, cz & 3)] = what.id();
            }
            return;
        }
    }

    private int cube(Map<List<Integer>, byte[]> cubes, int cx, int cy, int cz) {
        byte[] c = cubes.get(List.of(cx >> 2, cy >> 2, cz >> 2));
        int s = FineBlocks.sub(cx & 3, cy & 3, cz & 3);
        return c != null ? c[s] : play.world.getCube(cx >> 2, cy >> 2, cz >> 2, s);
    }

    /** Changes what is of one sort about a flame into another. */
    private void flame(Place.Lit l, VoxelType from, VoxelType to) {
        World w = play.world;
        for (int y = (int) Math.floor(l.y() - 1.2); y <= l.y() + 1.2; y++) {
            for (int z = (int) Math.floor(l.z() - 1.2); z <= l.z() + 1.2; z++) {
                for (int x = (int) Math.floor(l.x() - 1.2); x <= l.x() + 1.2; x++) {
                    int id = w.getBlock(x, y, z);
                    if (id == from.id()) {
                        w.setBlock(x, y, z, to);
                    } else if (id == VoxelType.FINE.id()) {
                        byte[] cubes = new byte[FineBlocks.CUBES];
                        boolean any = false;
                        for (int s = 0; s < cubes.length; s++) {
                            cubes[s] = (byte) w.getCube(x, y, z, s);
                            if (cubes[s] == from.id()) {
                                cubes[s] = to.id();
                                any = true;
                            }
                        }
                        if (any) {
                            w.change(x, y, z, VoxelType.FINE, cubes, WorldEdits.BY_HAND, w.age());
                        }
                    }
                }
            }
        }
    }

    /** Somebody has lit it again: a small flame where each was. */
    private void lights(Place p) {
        World w = play.world;
        for (Place.Lit l : p.lit) {
            int x = (int) Math.floor(l.x());
            int y = (int) Math.floor(l.y());
            int z = (int) Math.floor(l.z());
            int id = w.getBlock(x, y, z);
            if (id != VoxelType.AIR.id() && id != VoxelType.FINE.id()) {
                continue;
            }
            byte[] cubes = new byte[FineBlocks.CUBES];
            for (int s = 0; s < cubes.length; s++) {
                cubes[s] = (byte) w.getCube(x, y, z, s);
            }
            // As near the middle of where the old one was as there is room: a wick is in the way, or the glass.
            int s = -1;
            double least = 9;
            for (int k = 0; k < cubes.length; k++) {
                double off = Math.abs((k & 3) - ((l.x() - x) * 4 - 0.5)) + Math.abs((k >> 4) - ((l.y() - y) * 4 - 0.5)) + Math.abs((k >> 2 & 3) - ((l.z() - z) * 4 - 0.5));
                if (cubes[k] == VoxelType.AIR.id() && off < least) {
                    least = off;
                    s = k;
                }
            }
            if (s >= 0) {
                cubes[s] = VoxelType.LAMP.id();
                w.change(x, y, z, VoxelType.FINE, cubes, WorldEdits.BY_HAND, w.age());
            }
        }
    }

    // ------------------------------------------------------------------ whoever takes it up again

    /** The dark house the player is in, or null. */
    Kept dark() {
        Place at = play.ruins == null ? null : play.ruins.refuge(play.player.x, play.player.y, play.player.z);
        Kept k = at == null || !at.kept() ? null : kept.get(at.layer);
        return k != null && k.dark >= 0 && k.heir.isEmpty() ? k : null;
    }

    /** One of those that stand dark, the highest up: for whoever might take it. Null if there is none. */
    Kept orphan() {
        return kept.values().stream().filter(k -> k.dark >= 0 && k.heir.isEmpty()).findFirst().orElse(null);
    }

    /** Whoever sets a lamp of their own down in a house that stands dark has taken it up. */
    private void relit() {
        Kept k = dark();
        Place at = k == null ? null : play.ruins.refuge(play.player.x, play.player.y, play.player.z);
        if (at == null || play.lying.all().stream().noneMatch(l -> l.item.kind() == Kind.LAMP && l.rests() && at.refuges.stream().anyMatch(r -> r.has(l.x, l.y + 0.5, l.z)))) {
            return;
        }
        takesUp(k, Play.ME);
        play.say("There is a light in " + k.of.lamp() + " again. It can be seen from outside.");
    }

    /** Somebody has set a lamp down in a house nobody keeps: it is theirs. */
    void takesUp(Kept k, String who) {
        k.heir = who;
        k.wronged = k.furious = k.slain = false;
    }

    /** Whoever took it up is there, unless that is the player. */
    private void heir(Place p, Kept k) {
        if (k.heir.equals(Play.ME) || near.stream().anyMatch(o -> o.house == k)) {
            return;
        }
        double[] at = p.posts.stream().filter(o -> o.task() != Place.Task.SLEEPS && o.task() != Place.Task.SITS && o.task() != Place.Task.RELIC).findFirst().map(o -> new double[]{o.x(), o.y(), o.z(), o.facing()}).orElse(null);
        if (at == null) {
            return;
        }
        int dice = k.heir.hashCode();
        String look = "heir " + k.heir;
        var looks = made.computeIfAbsent(look, l -> CompletableFuture.supplyAsync(() -> Stranger.make(dice, 2)));
        if (looks.isDone()) {
            near.add(new Keeper(play, p, k, 0, looks.join(), at));
        }
    }

    // ------------------------------------------------------------------ where the next one is

    /** A place for a guest in the town's camp of a layer: where it is, or null if there is no such camp, or nobody keeps it. */
    double[] guest(Layer l, int dice) {
        Kept k = kept.get(l);
        Place p = k == null || !k.of.camp() || k.dark >= 0 ? null : where(l);
        List<Place.Post> free = p == null ? List.of() : p.posts.stream().filter(o -> o.who() < 0 && o.task() != Place.Task.WAY).toList();
        Place.Post o = free.isEmpty() ? null : free.get(Math.floorMod(dice, free.size()));
        return o == null ? null : new double[]{o.x(), o.y(), o.z()};
    }

    /** Finds out where a layer's shelter is; until then null. */
    Place where(Layer l) {
        long seed = play.town.seed();
        var asked = where.computeIfAbsent(l, k -> CompletableFuture.supplyAsync(() -> Places.of(seed).shelter(k, new ProceduralGenerator(seed))));
        return asked.isDone() && !asked.isCompletedExceptionally() ? asked.join() : null;
    }

    /** Whether the town's ledger says where its camps are, in this world. */
    private boolean written;

    /** A new world: its camps are somewhere else. */
    void begins() {
        written = false;
        where.clear();
    }

    /** Puts in the ledger where the two camps are, and how one gets there from the lifts. */
    private void writes() {
        if (written || play.town.map() == null) {
            return;
        }
        Place edge = where(Layer.THE_EDGE);
        Place depths = where(Layer.FOREST_DEPTHS);
        if (edge == null || depths == null) {
            return;
        }
        written = true;
        Ledger.camps(play.master, fromLift(edge), fromCamp(edge, depths));
    }

    private String fromLift(Place p) {
        return play.town.map().lifts.stream().min(java.util.Comparator.comparingDouble(l -> Math.hypot(l.footX - p.x, l.footZ - p.z)))
                .map(l -> "The Stovepipe's ours. " + tens(l.footY - p.y) + " under the " + SIDES[quarter(l.footX, l.footZ)] + " lift, " + TO[quarter(p.x - l.footX, p.z - l.footZ)] + ". Red rags.").orElse(null);
    }

    static String fromCamp(Place edge, Place low) {
        return "The Low Lamp. " + tens(edge.y - low.y) + " under the Stovepipe, " + TO[quarter(low.x - edge.x, low.z - edge.z)] + ". Beds, and a mule.";
    }

    private static long tens(double d) {
        return Math.round(d / 10) * 10;
    }

    private static final String[] SIDES = {"sundown", "noon", "sunrise", "night"};
    private static final String[] TO = {"to sundown", "to noon", "to sunrise", "to the dark side"};

    private static int quarter(double dx, double dz) {
        return Math.floorMod((int) Math.round(Math.atan2(dz, dx) / (Math.PI / 2)), 4);
    }

    /** Which way something is from somewhere, as people say it who have no compass. */
    static String side(double dx, double dz) {
        double a = Math.atan2(dz, dx);
        int k = Math.floorMod((int) Math.round(a / (Math.PI / 2)), 4);
        return new String[]{"where the sun goes down", "the noon side", "where the sun comes up", "the dark side, where it never stands"}[k];
    }

    // ------------------------------------------------------------------ nights

    /** The player has slept: in Bracket camp something may be missing in the morning. */
    void slept() {
        Place at = house(play.player.x, play.player.y, play.player.z);
        if (at == null || at.layer != Layer.THE_SPLINTERS) {
            return;
        }
        Kept k = kept.get(at.layer);
        List<Item> light = play.own.bag.items().stream().filter(i -> i.kind() != Kind.COINS && i.kind() != Kind.BLOOD_RELIC && Numbers.worth(i.kind()) < 400).toList();
        if (k.people[1].dead || k.fond > 1 || light.isEmpty() || new Random(Day.dayOf(now()) * 31 + k.people[1].told).nextInt(3) == 0) {
            return;
        }
        Item i = light.get(new Random(Day.dayOf(now())).nextInt(light.size()));
        Item one = play.own.part(i, 1);
        if (one != null) {
            k.people[1].bag = k.people[1].bag == null ? new Bag(Numbers.BAG_WIDE, Numbers.BAG_HIGH, true) : k.people[1].bag;
            k.people[1].bag.put(one);
            near.stream().filter(o -> o.house == k && o.nr == 1).forEach(o -> o.self.bag().put(one));
            took = one.kind();
        }
    }

    /** What has gone out of the player's bag there, until they ask after it. */
    Kind took;

    // ------------------------------------------------------------------ for commands, clips and checks

    /** Where they are and what they are at. */
    public List<String> state() {
        return near.stream().map(Keeper::state).toList();
    }

    /** The other delvers' fires that burn. */
    public List<String> fires() {
        return play.fires.state();
    }

    /** They talk with one of those who are near. */
    public void meets(int nr) {
        if (nr < near.size()) {
            play.town.meet(near.get(nr).self.person());
        }
    }

    /** One of those who are near shows what they sell, or what they would give. */
    public void trades(int nr, boolean buys) {
        if (nr < near.size()) {
            play.town.shop(near.get(nr).self.person(), buys);
        }
    }

    /** Has the ledger say where the camps are, however long it takes to find that out: for pictures and checks. */
    public void writesNow() {
        long seed = play.town.seed();
        for (Layer l : List.of(Layer.THE_EDGE, Layer.FOREST_DEPTHS)) {
            where.computeIfAbsent(l, k -> CompletableFuture.supplyAsync(() -> Places.of(seed).shelter(k, new ProceduralGenerator(seed)))).join();
        }
        writes();
    }

    /** One of a layer's household is gone for good, or all of them for -1, so many days ago. */
    public void dies(Layer l, double days) {
        Kept k = kept.get(l);
        if (k == null) {
            return;
        }
        near.stream().filter(o -> o.house == k).toList().forEach(this::goes);
        for (Past p : k.people) {
            p.dead = true;
            p.died = now() - days * 24 * Day.HOUR;
        }
        k.dark = Math.max(0, now() - days * 24 * Day.HOUR);
        k.heir = "";
    }

    /** All is as it was in the beginning. */
    public void anew() {
        List.copyOf(near).forEach(this::goes);
        word = -1;
        for (Household h : Household.all()) {
            Kept was = kept.put(h.layer(), new Kept(h));
            kept.get(h.layer()).relic = was.relic != null && relic(was) != null ? was.relic : null;
        }
    }

    // ------------------------------------------------------------------ kept with the world

    public void write(DataOutput out) throws IOException {
        near.forEach(Keeper::leaves);
        out.writeByte(VERSION);
        out.writeDouble(word);
        out.writeUTF(took == null ? "" : took.name());
        play.fires.write(out);
        out.writeInt(again);
        out.writeByte(kept.size());
        for (Kept k : kept.values()) {
            out.writeUTF(k.of.layer().name());
            out.writeByte((k.gone ? 1 : 0) | (k.came ? 2 : 0) | (k.bled ? 4 : 0) | (k.furious ? 8 : 0) | (k.wronged ? 16 : 0) | (k.slain ? 32 : 0) | (k.relic != null ? 64 : 0));
            if (k.relic != null) {
                for (double d : k.relic) {
                    out.writeDouble(d);
                }
            }
            out.writeDouble(k.dark);
            out.writeUTF(k.heir);
            out.writeInt(k.fond);
            out.writeDouble(k.gave);
            out.writeDouble(k.news);
            out.writeInt(k.owed);
            out.writeDouble(k.back);
            out.writeByte(k.people.length);
            for (Past p : k.people) {
                out.writeByte((p.dead ? 1 : 0) | (p.met ? 2 : 0) | (p.bag != null ? 4 : 0));
                out.writeDouble(p.died);
                out.writeInt(p.times);
                out.writeInt(p.told);
                out.writeDouble(p.filled);
                if (p.bag != null) {
                    p.bag.write(out);
                }
            }
        }
    }

    public void read(DataInput in) throws IOException {
        if (in.readByte() != VERSION) {
            return;
        }
        word = in.readDouble();
        String t = in.readUTF();
        took = t.isEmpty() ? null : Kind.valueOf(t);
        play.fires.read(in);
        again = in.readInt();
        for (int n = in.readByte(); n > 0; n--) {
            Kept k = kept.get(Layer.valueOf(in.readUTF()));
            int f = in.readByte();
            k.gone = (f & 1) != 0;
            k.came = (f & 2) != 0;
            k.bled = (f & 4) != 0;
            k.furious = (f & 8) != 0;
            k.wronged = (f & 16) != 0;
            k.slain = (f & 32) != 0;
            if ((f & 64) != 0) {
                k.relic = new double[]{in.readDouble(), in.readDouble(), in.readDouble(), in.readDouble()};
            }
            k.dark = in.readDouble();
            k.heir = in.readUTF();
            k.fond = in.readInt();
            k.gave = in.readDouble();
            k.news = in.readDouble();
            k.owed = in.readInt();
            k.back = in.readDouble();
            int many = in.readByte();
            for (int i = 0; i < many; i++) {
                Past p = i < k.people.length ? k.people[i] : new Past();
                int g = in.readByte();
                p.dead = (g & 1) != 0;
                p.met = (g & 2) != 0;
                p.died = in.readDouble();
                p.times = in.readInt();
                p.told = in.readInt();
                p.filled = in.readDouble();
                if ((g & 4) != 0) {
                    p.bag = new Bag(Numbers.BAG_WIDE, Numbers.BAG_HIGH, true);
                    p.bag.read(in);
                }
            }
        }
    }
}
