package com.example.abyss.play;

import com.example.abyss.entity.Body;
import com.example.abyss.entity.Player;
import com.example.abyss.entity.PlayerInput;
import com.example.abyss.item.Bag;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Numbers;
import com.example.abyss.life.Folk;
import com.example.abyss.life.Heap;
import com.example.abyss.life.Life;
import com.example.abyss.life.Person;
import com.example.abyss.life.Standing.Mood;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.chunk.ChunkPos;
import com.example.abyss.world.edit.Regrowth;
import com.example.abyss.world.edit.WorldEdits;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.gen.island.Buildings.Store;
import com.example.abyss.world.gen.island.TownMap.Building;
import com.example.abyss.world.gen.island.TownMap.Fixture;
import com.example.abyss.world.gen.island.TownPlan;
import com.example.abyss.world.power.Powers;
import com.example.abyss.world.voxel.VoxelData;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What somebody can do in the town and what it does about it, in a real one with everybody in it. One town for all of them, in order. */
@Order(1)
@Tag("slow")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@Execution(ExecutionMode.SAME_THREAD)
class TownTest {

    private static final long SEED = 7;
    private static final float TICK = 1 / 60f;

    private final World world = new World();
    private final Air air = new Air(SEED);
    private final WorldEdits edits = new WorldEdits();
    private final PlayerInput input = new PlayerInput();
    private final ProceduralGenerator generator = new ProceduralGenerator(SEED);
    private final Set<Long> loaded = new HashSet<>();
    private Life life;
    private Powers powers;
    private Player player;
    private Play play;
    private Town town;
    private Folk folk;

    @BeforeAll
    void wake() throws InterruptedException {
        world.keepEdits(edits, air::age);
        Regrowth regrowth = new Regrowth(world, edits, (x, y, z) -> false, (x, y, z) -> { });
        powers = new Powers(world, air, regrowth, (x, y, z) -> false, (x, y, z) -> {
            regrowth.changed(x, y, z);
            play.changed(x, y, z);
        });
        life = new Life(SEED);
        while (!life.ready()) {
            Thread.sleep(20);
        }
        folk = life.folk(world);
        folk.patient = true;
        for (int i = 0; i < 1800; i++) {
            air.tick(0.5f); // well into the morning
        }
    }

    /** Somebody new, whom nobody has heard of: only what was done to the town stays. */
    @BeforeEach
    void arrive() {
        if (town != null) {
            folk.leave(town);
        }
        player = new Player(0, 0, 0);
        play = new Play(world, player, air, powers, SEED);
        play.arrive(folk, SEED);
        town = play.town;
        town.standing().settle();
    }

    private void load() {
        int cx = (int) Math.floor(player.x) >> 5;
        int cy = (int) Math.floor(player.y) >> 5;
        int cz = (int) Math.floor(player.z) >> 5;
        loaded.removeIf(at -> {
            boolean far = Math.abs(ChunkPos.x(at) - cx) > 5 || Math.abs(ChunkPos.z(at) - cz) > 5;
            if (far) {
                world.removeChunk(at);
            }
            return far;
        });
        for (int x = cx - 2; x <= cx + 2; x++) {
            for (int z = cz - 2; z <= cz + 2; z++) {
                for (int y = cy - 1; y <= cy + 1; y++) {
                    if (loaded.add(ChunkPos.pack(x, y, z))) {
                        VoxelData d = generator.generateChunk(x, y, z);
                        world.putChunk(Chunk.fromBlocks(x, y, z, d.getBlocks(), d.fine().finish(d.getBlocks())));
                    }
                }
            }
        }
    }

    private void run(double seconds) {
        for (int i = 0; i < seconds * 60; i++) {
            if (i % 30 == 0) {
                load();
            }
            air.tick(TICK);
            player.tick(world, input, TICK);
            play.tick(TICK);
        }
    }

    private Person find(String role) {
        for (int i = 0; life.whereIs(role, i, folk.time()) != null; i++) {
            double[] at = life.whereIs(role, i, folk.time());
            go(at[0], at[1], at[2], at[0] + 1, at[2]);
            run(0.5);
            String id = role + " " + i;
            Person p = folk.near().stream().filter(q -> q.id().equals(id) && !q.dead()).findFirst().orElse(null);
            if (p != null) {
                return p;
            }
        }
        throw new AssertionError("no " + role);
    }

    private void go(double x, double y, double z, double toX, double toZ) {
        player.teleport(x, y, z);
        player.vx = player.vy = player.vz = 0;
        player.yaw = (float) Math.toDegrees(Math.atan2(toZ - z, toX - x));
        load();
    }

    /** Stands them near somebody, where there is room. */
    private void beside(Person p, double off) {
        for (int k = 0; k < 16; k++) {
            double x = p.x() + Math.cos(k * Math.PI / 8) * off;
            double z = p.z() + Math.sin(k * Math.PI / 8) * off;
            double y = p.y();
            if (!Body.overlapsSolid(world, x - 0.3, y + 0.05, z - 0.3, x + 0.3, y + 1.8, z + 0.3) && Body.overlapsSolid(world, x - 0.3, y - 0.6, z - 0.3, x + 0.3, y, z + 0.3)) {
                go(x, y + 0.02, z, p.x(), p.z());
                return;
            }
        }
        go(p.x() + off, p.y(), p.z(), p.x(), p.z());
    }

    private void lookAt(Person p) {
        double dx = p.x() - player.x;
        double dy = p.y() + 1.1 - player.y - Player.EYE_HEIGHT;
        double dz = p.z() - player.z;
        double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
        play.look(player.x, player.y + Player.EYE_HEIGHT, player.z, (float) (dx / d), (float) (dy / d), (float) (dz / d));
    }

    private long count(Kind what) {
        return play.own.all().stream().filter(i -> i.kind() == what).mapToLong(Item::count).sum();
    }

    private void choose(String begins) {
        for (int i = 0; i < town.talk.choices.size(); i++) {
            if (town.talk.choices.get(i).label().startsWith(begins)) {
                town.choose(i);
                return;
            }
        }
        throw new AssertionError("no \"" + begins + "\" among " + town.talk.choices);
    }

    /** Clicks on something of what is open. */
    private void click(Spread.Slot s, boolean shift) {
        play.point(s.u() + 0.3, s.v() + 0.3);
        play.look(player.x, player.y + 1.6, player.z, 1, 0, 0);
        play.mouse(true, true, true, shift);
        play.mouse(true, false, false, shift);
        play.look(player.x, player.y + 1.6, player.z, 1, 0, 0);
    }

    @Test
    @Order(1)
    void peopleTalkAndSell() {
        Person p = find("smith");
        beside(p, 1.6);
        run(0.3);
        town.meet(p);
        assertFalse(town.talk.says.isEmpty());
        choose("What do you do");
        assertFalse(town.talk.says.isEmpty());
        choose("What have you got?");
        assertEquals(Spread.Of.SHOP, play.spread.of);
        play.own.bag.put(Item.coins(500));
        int coins = play.own.bag.coins();
        Spread.Slot slot = play.spread.slots.getFirst();
        Kind what = slot.item().kind();
        long had = count(what);
        click(slot, false);
        assertTrue(count(what) > had);
        assertEquals(coins - slot.price(), play.own.bag.coins());
        // What they buy is gone: it doesn't lie with their own afterwards.
        play.layOut();
        Item bars = new Item(Kind.BARS);
        play.own.bag.put(bars);
        play.relay();
        int lay = town.heaps().stream().filter(h -> h.kind() == Kind.BARS).mapToInt(Heap::left).sum();
        click(play.spread.slots.stream().filter(s -> s.item() == bars).findFirst().orElseThrow(), false);
        assertFalse(play.own.all().contains(bars));
        assertTrue(play.own.bag.coins() > coins - slot.price());
        assertEquals(lay, town.heaps().stream().filter(h -> h.kind() == Kind.BARS).mapToInt(Heap::left).sum());
        assertEquals(Mood.FINE, town.standing().mood());
    }

    @Test
    @Order(2)
    void whatIsInAChestComesOutOnce() {
        Fixture chest = folk.map().fixtures.stream().filter(f -> f.what() == Store.CHEST && !Fill.of(SEED, f, 0).isEmpty()).findFirst().orElseThrow();
        assertEquals(Fill.of(SEED, chest, 0).toString(), Fill.of(SEED, chest, 0).toString());
        go(chest.x(), chest.y1() + 0.1, chest.z(), chest.x() + 1, chest.z());
        town.open(chest);
        List<Bag.Place> before = List.copyOf(town.in(chest).places());
        // Lifted off its place and let go of again, nothing has happened.
        click(play.spread.slots.getFirst(), false);
        assertNotNull(play.own.lifted);
        play.close();
        assertEquals(new HashSet<>(before), new HashSet<>(town.in(chest).places()), "each where it lay");
        assertEquals(0, town.standing().owed());
        // Straight across, and back in.
        town.open(chest);
        Item first = play.spread.slots.getFirst().item();
        click(play.spread.slots.getFirst(), true);
        assertTrue(play.own.all().stream().anyMatch(i -> i.kind() == first.kind()));
        play.close();
        town.open(chest);
        assertEquals(before.size() - 1, town.in(chest).items().size());
        click(play.spread.slots.stream().filter(s -> s.own() && s.item().kind() == first.kind()).findFirst().orElseThrow(), true);
        assertEquals(before.size(), town.in(chest).items().size());
        play.close();
    }

    @Test
    void whatIsInSomethingFitsInIt() {
        for (Fixture f : folk.map().fixtures) {
            for (int again = 0; again < 20; again++) {
                Bag b = Fill.bag(f);
                Fill.of(SEED, f, again).forEach(b::put);
                assertEquals(b.high, b.rows(), f.what() + " in " + f.in().kind() + ": " + b.items());
            }
        }
    }

    @Test
    @Order(3)
    void aThiefWhoIsSeenIsStoppedAndCanPay() {
        Person p = find("stallholder");
        beside(p, 2.4);
        run(0.5);
        Heap h = town.heaps().stream().filter(o -> o.near(p.x(), p.z(), 5) && o.left() > 0).findFirst().orElseThrow();
        town.take(h);
        assertNotNull(play.own.hand == null ? play.own.bag.items().getFirst() : play.own.hand);
        assertTrue(town.standing().owed() > 0, "somebody saw it");
        for (int i = 0; i < 60 && town.talk == null; i++) {
            run(1);
        }
        assertNotNull(town.talk, "a guard came");
        assertTrue(town.talk.arrest);
        play.own.bag.put(Item.coins(400));
        choose("Pay the fine");
        assertEquals(0, town.standing().owed());
        assertEquals(Mood.FINE, town.standing().mood());
    }

    @Test
    @Order(4)
    void whoKillsIsHuntedAndBeatenDown() {
        Person p = find("townsperson");
        beside(p, 1.4);
        play.own.hand = new Item(Kind.SWORD);
        for (int i = 0; i < 20 && !p.dead(); i++) {
            if (Math.hypot(p.x() - player.x, p.z() - player.z) > 2) {
                go(p.x() + 1.1, p.y() + 0.05, p.z(), p.x(), p.z());
            }
            lookAt(p);
            play.strike();
            run(0.7);
        }
        assertTrue(p.dead());
        // Somewhere they are seen at it, whoever was about at the first.
        for (int i = 0; i < 4 && town.standing().mood() != Mood.HUNTED; i++) {
            folk.crime(town, Folk.Crime.KILLING, 0, player.x, player.y, player.z, null);
        }
        if (town.standing().mood() != Mood.HUNTED) {
            return; // nobody about at all, and so nobody knows
        }
        for (int i = 0; i < 90 && !town.down(); i++) {
            run(1);
        }
        assertTrue(town.down(), "the guards came: " + folk.state());
        assertNull(play.own.hand);
        play.own.bag.put(new Item(Kind.BREAD));
        play.cycle(1);
        play.layOut();
        assertTrue(play.own.hand == null && !play.isOpen(), "nobody does anything who lies on the ground");
        run(6);
        assertFalse(town.down());
        assertEquals(0, town.standing().owed());
        assertTrue(play.own.health > 0);
    }

    @Test
    @Order(5)
    void nobodyStandsUpToWhoIsFarTooStrong() {
        for (Kind k : Kind.values()) {
            if (k.sort == Kind.Sort.AUGMENT) {
                play.own.putOn(k, -1e6);
            }
        }
        play.own.health = 100;
        assertTrue(town.might() > Numbers.YIELD);
        // A coat over it changes nothing: they know.
        float bare = town.might();
        Item coat = new Item(Kind.GREATCOAT);
        play.own.bag.put(coat);
        assertTrue(play.own.dress(coat));
        assertEquals(bare, town.might());
        Person p = find("smith");
        beside(p, 1.6);
        run(0.3);
        town.meet(p);
        choose("Hand over");
        run(1);
        assertTrue(folk.near().stream().noneMatch(q -> q.guard() >= 0 && q.busy() && !q.yields()), "no guard goes for them");
    }

    @Test
    @Order(6)
    void whatIsBrokenIsPutBack() {
        Building b = folk.map().all(TownPlan.Kind.SMALL_HOUSE).getFirst();
        go(b.x() - 5, b.y() + 14, b.z() - 5, b.x(), b.z());
        player.flying = true;
        run(0.5);
        powers.blast(b.x() + 1, b.y() + 5, b.z() + 1, 2);
        run(8);
        int broken = folk.broken();
        assertTrue(broken > 10, "only " + broken);
        assertEquals(broken, edits.size());
        for (int i = 0; i < 600 && folk.broken() > 0; i++) {
            run(1);
        }
        assertEquals(0, folk.broken(), folk.state());
        assertEquals(0, edits.size());
    }

    @Test
    @Order(7)
    void whatHappenedIsKept() throws IOException {
        byte[] first = bytes();
        play.readTown(new DataInputStream(new ByteArrayInputStream(first)));
        assertArrayEquals(first, bytes());
        assertTrue(first.length > 40);
    }

    private byte[] bytes() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        play.writeTown(new DataOutputStream(out));
        return out.toByteArray();
    }

    @Test
    @Order(8)
    void thingsLieAboutByTheirPlaceAlone() {
        List<Fixture> all = folk.map().fixtures;
        assertTrue(all.stream().anyMatch(f -> f.what() == Store.TABLE && !Fill.on(SEED, f, 0).isEmpty()));
        assertTrue(all.stream().filter(f -> f.what() == Store.HOARD).anyMatch(f -> Fill.of(SEED, f, 0).stream().anyMatch(i -> i.kind().artifact())));
        assertTrue(all.stream().allMatch(f -> java.util.stream.IntStream.range(0, 8).allMatch(n -> Fill.of(SEED, f, n).stream().noneMatch(i -> i.kind().rarity == com.example.abyss.item.Rarity.LEGENDARY))), "there is only one of those, and it lies in the abyss");
        assertEquals(all.size(), all.stream().map(Fixture::key).distinct().count());
    }
}
