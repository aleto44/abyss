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
import com.example.abyss.sound.Sound;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.chunk.ChunkPos;
import com.example.abyss.world.edit.Regrowth;
import com.example.abyss.world.edit.WorldEdits;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.gen.island.Buildings;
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
        life = new Life(SEED, air.day);
        while (!life.ready()) {
            Thread.sleep(20);
        }
        folk = life.folk(world);
        folk.patient = true;
    }

    /** Somebody new, whom nobody has heard of: only what was done to the town stays. */
    @BeforeEach
    void arrive() {
        if (town != null) {
            folk.leave(town);
        }
        air.day.set(10, air.age()); // everybody is at work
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

    /** The money is counted out before the goods come over the counter; and the other way round when they sell. */
    @Test
    @Order(1)
    void aTradeIsHeard() {
        java.util.List<Sound> heard = new java.util.ArrayList<>();
        Person p = find("smith");
        beside(p, 1.6);
        run(0.3);
        town.meet(p);
        choose("What have you got?");
        play.own.bag.put(Item.coins(500));
        play.ears = (s, x, y, z, loud, pitch) -> {
            if (Math.abs(x - player.x) + Math.abs(z - player.z) < 4) {
                heard.add(s);
            }
        };
        run(1.5);
        heard.clear();
        click(play.spread.slots.getFirst(), false);
        run(2.5);
        assertEquals(java.util.List.of(Sound.COINS), heard, "one sound to a deal, bought");
        play.layOut();
        Item bars = new Item(Kind.BARS);
        play.own.bag.put(bars);
        play.relay();
        run(1.5);
        heard.clear();
        click(play.spread.slots.stream().filter(s -> s.item() == bars).findFirst().orElseThrow(), false);
        run(2);
        assertEquals(java.util.List.of(Sound.COINS), heard, "and sold");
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
                beside(p, 1.1);
            }
            lookAt(p);
            play.strike();
            run(0.7);
        }
        assertTrue(p.dead(), p.role() + " " + p.x() + " " + p.y() + " " + p.z() + " asleep " + p.asleep() + " " + folk.state());
        // Where there is a guard: only what is near is loaded here, and they walk through nothing else.
        beside(find("guard"), 6);
        run(0.3);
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
        assertFalse(play.body.away(), "guards kill nobody");
        assertTrue(play.own.injuries.any(), "but it hurt");
        play.own.injuries.clear();
    }

    @Test
    @Order(5)
    void nobodyStandsUpToWhoIsFarTooStrong() {
        for (Kind k : Kind.values()) {
            if (k.sort == Kind.Sort.AUGMENT) {
                play.own.putOn(k, -1e6);
            }
        }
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
    @Order(6)
    void whoDiesWakesAtTheTownsRelicAndTheRelicStandsFree() {
        Condition.Place relic = town.relic();
        player.teleport(relic.x() + 3, relic.y(), relic.z());
        load();
        run(0.5);
        assertFalse(Body.overlapsSolid(world, relic.x() - 0.5, relic.y() + 0.02, relic.z() - 0.5, relic.x() + 0.5, relic.y() + 1.9, relic.z() + 0.5), "nothing stands where it does");
        assertTrue(Body.overlapsSolid(world, relic.x() - 0.2, relic.y() - 0.2, relic.z() - 0.2, relic.x() + 0.2, relic.y(), relic.z() + 0.2), "on the ground");
        play.own.injuries.harm(com.example.abyss.item.Injuries.Part.LEFT_LEG, 1);
        int coins = play.own.bag.coins();
        play.body.die("You fell.");
        play.wake();
        assertFalse(play.choosing(), "not before they are dead");
        run(4);
        assertTrue(play.choosing());
        play.wake();
        run(Condition.MADE + 1.5);
        assertFalse(play.down());
        double off = Math.hypot(player.x - relic.x(), player.z - relic.z());
        assertTrue(off > 0.8 && off < 5, "they stepped out of it: " + off);
        assertFalse(play.own.injuries.any());
        assertTrue(play.own.all().isEmpty() && play.own.bag.coins() == 0);
        assertEquals(coins, play.fallen.getFirst().bag.coins());
        assertTrue(play.restful(), "in town one can rest");
        play.own.injuries.harm(com.example.abyss.item.Injuries.Part.LEFT_LEG, 1);
        run(Numbers.REST + 12);
        assertFalse(play.own.injuries.any(), "and does");
    }

    @Test
    @Order(7)
    void whatHappenedIsKept() throws IOException {
        byte[] first = bytes();
        play.readTown(new DataInputStream(new ByteArrayInputStream(first)));
        assertArrayEquals(first, bytes());
        assertTrue(first.length > 40);
    }

    /** Lays something on the counter that is theirs. */
    private void sell(Item i) {
        play.own.bag.put(i);
        play.relay();
        click(play.spread.slots.stream().filter(s -> s.item() == i).findFirst().orElseThrow(), false);
    }

    @Test
    @Order(-5)
    void theLedgerInTheDelversHouseIsForEveryone() {
        Building home = play.folk().map().headquarters();
        double[] at = home.at(55.5, 34);
        double[] book = home.at(Buildings.LEDGER[0], Buildings.LEDGER[1]);
        Runnable write = () -> {
            player.teleport(at[0], home.y() + 0.05, at[1]);
            run(0.3);
            double dy = home.y() + Buildings.LEDGER[2] / 4 + 0.1 - player.y - Player.EYE_HEIGHT;
            double far = Math.sqrt(Math.pow(book[0] - player.x, 2) + dy * dy + Math.pow(book[1] - player.z, 2));
            play.look(player.x, player.y + Player.EYE_HEIGHT, player.z, (float) ((book[0] - player.x) / far), (float) (dy / far), (float) ((book[1] - player.z) / far));
            assertEquals(Aim.What.LEDGER, play.aim.what());
            play.interact();
        };
        write.run();
        assertTrue(play.book.artifacts().isEmpty(), "nobody has written in it yet");
        assertEquals(5, play.book.lights().size(), "but what everybody knows is in it");
        assertFalse(play.book.notes(com.example.abyss.item.Journal.TOWN).isEmpty());
        play.book.met(Kind.HEARTWOOD);
        play.book.note("tools", "buy rope");
        write.run();
        play.book.clear();
        write.run();
        assertEquals(List.of(Kind.HEARTWOOD), play.book.artifacts());
        assertEquals(1, play.book.notes("tools").size());
        assertTrue(play.own.knows(Kind.HEARTWOOD));
        play.book.clear();
        play.master.clear();
    }

    @Test
    @Order(-4) // while the town has nothing against anybody
    void theLeaderEatsWhatHeBuysAndCannotBeHurt() {
        Person p = find("leader");
        go(p.x() + Math.cos(p.yaw()) * 2.4, p.y() - 1, p.z() + Math.sin(p.yaw()) * 2.4, p.x(), p.z());
        run(0.4);
        town.meet(p);
        assertEquals("The leader", p.called());
        choose("What do you do with them?");
        assertFalse(town.talk.says.isEmpty());
        choose("I brought you something.");
        int coins = play.own.bag.coins();
        Item relic = new Item(Kind.BREATH_ANCHOR);
        int first = play.dealings.hall(relic, false);
        sell(relic);
        assertEquals(coins + first, play.own.bag.coins());
        assertEquals(1, play.dealings.eaten(Kind.BREATH_ANCHOR));
        assertTrue(play.spread == null && town.talk != null, "they watch him");
        assertEquals(Numbers.leaderPays(relic, false), play.dealings.hall(relic, false), "from now on they all fetch the same");
        play.dealings.joins("Bo");
        play.dealings.toHall(new Item(Kind.DEPTH_METER), "Bo");
        coins = play.own.bag.coins();
        town.leave();
        town.meet(p);
        assertEquals(coins + Numbers.newToHim(new Item(Kind.DEPTH_METER)), play.own.bag.coins(), "what a friend sold was new to him, and that is paid to all of them");
        run(3);
        assertTrue(folk.strike(town, p, 500, 1, 0));
        assertFalse(p.dead());
        run(1);
        assertFalse(p.busy() || p.yields(), "nothing gets him off his seat");
    }

    @Test
    @Order(-3)
    void theStoreSellsWhatADelverNeedsAndTheClerkKeepsCoins() {
        Person p = find("scribe");
        beside(p, 1.4);
        run(0.3);
        town.meet(p);
        play.own.bag.put(Item.coins(9000));
        choose("What's in the store?");
        List<Kind> all = play.spread.slots.stream().map(s -> s.item().kind()).toList();
        assertTrue(all.containsAll(List.of(Kind.COIL, Kind.PEG, Kind.LAMP, Kind.DRESSING, Kind.BARS, Kind.BLOOD_RELIC)), all.toString());
        assertEquals(3, all.stream().filter(Kind::artifact).count());
        assertTrue(all.stream().filter(Kind::artifact).allMatch(k -> k.rarity.ordinal() <= com.example.abyss.item.Rarity.UNIQUE.ordinal()));
        Spread.Slot relic = play.spread.slots.stream().filter(s -> s.item().kind() == Kind.BLOOD_RELIC).findFirst().orElseThrow();
        click(relic, false);
        assertTrue(count(Kind.BLOOD_RELIC) > 0);
        assertTrue(play.spread.slots.stream().noneMatch(s -> s.price() > 0 && s.item().kind() == Kind.BLOOD_RELIC), "there was one, for today");
        play.close();
        town.meet(p);
        int has = play.own.bag.coins();
        choose("About my coins.");
        choose("Keep all of it.");
        assertEquals(0, play.own.bag.coins());
        assertEquals(has, play.dealings.kept());
        choose("I'll have it back.");
        assertEquals(has, play.own.bag.coins());
        town.leave();
    }

    @Test
    @Order(-2)
    void theSmugglerComesRoundAndTellsOfTheirFriend() {
        air.day.set(18, air.age()); // by day he sleeps
        Person p = find(Folk.SMUGGLER);
        assertEquals(p.name() + ", pedlar", p.called(), "called like anybody else");
        go(p.x() + Math.cos(p.yaw()) * 1.4, p.y(), p.z() + Math.sin(p.yaw()) * 1.4, p.x(), p.z());
        run(0.3);
        town.meet(p);
        choose("I've something from below.");
        int coins = play.own.bag.coins();
        Item relic = new Item(Kind.BREATH_ANCHOR);
        int hall = play.dealings.hall(relic, false);
        sell(relic);
        assertTrue(play.own.bag.coins() - coins > hall);
        assertEquals(0, play.dealings.eaten(Kind.BREATH_ANCHOR), "he hears nothing of it");
        play.dealings.unseen((int) Numbers.TRUST[2]);
        town.leave();
        run(1);
        Person friend = find(Folk.CONTACT);
        town.meet(friend);
        assertTrue(town.talk.choices.stream().noneMatch(c -> c.label().contains("empty crate")), "nobody has told them yet");
        town.leave();
        p = find(Folk.SMUGGLER);
        town.meet(p);
        assertTrue(town.talk.says.contains("ropeway"), town.talk.says);
        town.leave();
        friend = find(Folk.CONTACT);
        town.meet(friend);
        choose("I've something for an empty crate.");
        coins = play.own.bag.coins();
        Item other = new Item(Kind.DEPTH_METER);
        sell(other);
        assertTrue(play.own.bag.coins() - coins > play.dealings.hall(other, false));
        town.leave();
    }

    @Test
    @Order(-1)
    void theGuardsDontMindWhoBuysIt() {
        play.dealings.unseen((int) Numbers.TRUST[2]);
        play.dealings.told();
        Person friend = find(Folk.CONTACT);
        Person guard = find("guard");
        go(guard.x() + Math.cos(guard.yaw()) * 3, guard.y(), guard.z() + Math.sin(guard.yaw()) * 3, guard.x(), guard.z());
        run(0.2);
        town.meet(friend);
        choose("I've something for an empty crate.");
        int coins = play.own.bag.coins();
        sell(new Item(Kind.DEPTH_METER));
        assertTrue(play.own.bag.coins() > coins);
        run(1);
        assertEquals(Mood.FINE, town.standing().mood());
        assertEquals(0, town.standing().owed());
        town.leave();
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
        assertTrue(all.stream().allMatch(f -> java.util.stream.IntStream.range(0, 8).allMatch(n -> Fill.of(SEED, f, n).stream().noneMatch(i -> i.kind().rarity == com.example.abyss.item.Rarity.LEGENDARY))), "those lie in the abyss");
        assertEquals(all.size(), all.stream().map(Fixture::key).distinct().count());
    }
}
