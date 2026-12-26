package com.example.abyss.play;

import com.badlogic.gdx.math.Vector3;
import com.example.abyss.build.Cubes;
import com.example.abyss.build.Shapes;
import com.example.abyss.build.Work;
import com.example.abyss.entity.Body;
import com.example.abyss.entity.Player;
import com.example.abyss.entity.PlayerInput;
import com.example.abyss.item.Bag;
import com.example.abyss.item.Injuries;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Numbers;
import com.example.abyss.life.Cut;
import com.example.abyss.life.Touch;
import com.example.abyss.life.Doors;
import com.example.abyss.life.Folk;
import com.example.abyss.life.Heap;
import com.example.abyss.life.Life;
import com.example.abyss.life.Person;
import com.example.abyss.life.Standing.Mood;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.MovingGround;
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
import com.example.abyss.world.gen.island.TownMap;
import com.example.abyss.world.gen.island.TownPlan;
import com.example.abyss.world.voxel.VoxelType;
import com.example.abyss.world.power.Powers;
import com.example.abyss.world.voxel.VoxelData;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestMethodOrder;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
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
@ResourceLock("life/Puppet") // whoever is drawn is worked out in one place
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

    /** Nobody looks for what lies about there any more. */
    @AfterEach
    void leave() {
        play.finds.close();
    }

    @AfterAll
    void sleep() {
        life.close();
    }

    /** Who is too far off to be drawn isn't worked out for every picture; whoever has come near is there all the same, as if everybody were looked for each time. */
    @Test
    @Order(-3)
    void nobodyIsMissedWhoHasComeNear() {
        Building home = folk.map().headquarters();
        // In over the town and out again on the other side while people go about, and now and then it is suddenly another hour.
        int most = 0;
        for (int i = 0; i < 1200; i++) {
            most = Math.max(most, seen(new Vector3(home.x() - 480 + i * 0.8f, home.y() + 12, home.z() + 20), 10 * 3600 + i / 60.0 + i / 200 * 3600));
        }
        assertTrue(most > 100, "only " + most + " were ever near");
        // From one place, so far from the square that people come into sight and go out of it on their ways.
        int changes = 0;
        for (int hour = 7; hour < 19; hour += 4) {
            int before = -1;
            for (int i = 0; i < 900; i++) {
                int now = seen(new Vector3(home.x() - 210, home.y() + 30, home.z()), hour * 3600 + i / 10.0);
                changes += before >= 0 && now != before ? 1 : 0;
                before = now;
            }
        }
        assertTrue(changes > 20, "only " + changes + " came or went");
    }

    /** How many figures are drawn, which has to be as many as when everybody is looked for. */
    private int seen(Vector3 eye, double t) {
        int there = drawn(eye, t);
        drawn(new Vector3(eye.x + 50_000, eye.y, eye.z), t); // from there everybody has to be looked for again
        assertEquals(drawn(eye, t), there, "from " + eye + " at " + t);
        return there;
    }

    private int drawn(Vector3 eye, double t) {
        life.frame(world, eye, new ArrayList<>(), t, t, 0, 0, -1000, 0);
        return life.stage().batches().stream().mapToInt(b -> b.count).sum();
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
            if (!Body.overlapsSolid(world, x - 0.3, y + 0.05, z - 0.3, x + 0.3, y + 1.8, z + 0.3) && Body.overlapsSolid(world, x - 0.3, y - 0.6, z - 0.3, x + 0.3, y, z + 0.3) && !walled(x, y + 1.1, z, p)) {
                go(x, y + 0.02, z, p.x(), p.z());
                return;
            }
        }
        go(p.x() + off, p.y(), p.z(), p.x(), p.z());
    }

    /** Whether there is a wall between there and somebody. */
    private boolean walled(double x, double y, double z, Person p) {
        for (double t = 0; t < 1; t += 0.1) {
            double qx = x + (p.x() - x) * t;
            double qz = z + (p.z() - z) * t;
            if (Body.overlapsSolid(world, qx - 0.05, y - 0.05, qz - 0.05, qx + 0.05, y + 0.05, qz + 0.05)) {
                return true;
            }
        }
        return false;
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
        // And then nothing has happened.
        for (int i = 0; i < 4 && town.standing().mood() == Mood.FINE; i++) {
            folk.crime(town, Folk.Crime.HOLD_UP, 40, player.x, player.y, player.z, null);
        }
        assertEquals("The town is afraid of you", town.status());
        town.calm();
        run(1);
        assertEquals("", town.status());
        assertEquals(Mood.FINE, town.standing().mood());
        assertTrue(folk.near().stream().noneMatch(q -> q.dead() || q.yields()), folk.state());
    }

    /** A guard's arrow or a blow that hits somebody it wasn't meant for sets nobody on anybody. */
    @Test
    @Order(5)
    void nobodyIsAngryAboutAStrayBlow() {
        town.calm();
        Person p = find("quarryman");
        beside(p, 1.4);
        run(0.3);
        for (int i = 0; i < 3; i++) {
            folk.strike(null, p, 2, 1, 0);
            run(1);
        }
        assertTrue(p.health() < 1);
        assertEquals(com.example.abyss.life.Standing.Mood.FINE, town.standing().mood());
        assertTrue(folk.near().stream().noneMatch(Person::busy), "nobody comes for anybody: " + folk.state());
    }

    /** Whoever is strong enough and near comes to help, two of them at most. */
    @Test
    @Order(5)
    void whoIsBeatenIsHelped() {
        Person p = find("quarryman");
        beside(p, 1.4);
        run(0.3);
        long could = folk.near().stream().filter(q -> q != p && (q.role().equals("quarryman") || q.role().equals("stone cutter")) && Math.hypot(q.x() - p.x(), q.z() - p.z()) < 20).count();
        assertTrue(could > 0, "nobody of their trade is near");
        java.util.Set<String> said = new java.util.HashSet<>();
        for (int i = 0; i < 3; i++) {
            folk.strike(town, p, 3, 1, 0);
            run(0.5);
            said.addAll(town.spoken());
        }
        long come = folk.near().stream().filter(q -> q != p && q.guard() < 0 && q.busy() && Math.hypot(q.x() - player.x, q.z() - player.z) < 6).count();
        run(4);
        come = Math.max(come, folk.near().stream().filter(q -> q != p && q.guard() < 0 && q.busy() && Math.hypot(q.x() - player.x, q.z() - player.z) < 4).count());
        assertTrue(come > 0 && come < 3, come + " came: " + said + folk.state());
        town.calm();
        play.own.injuries.clear();
    }

    /** Whoever is beaten badly enough gives up or runs, and it is worse to go for them after that than before. Nobody does it for somebody who kills those who did. */
    @Test
    @Order(5)
    void whoHasGivenUpIsBelievedAndWhoKillsThemIsNot() {
        Person p = find("smith");
        beside(p, 1.4);
        play.own.hand = new Item(Kind.SWORD);
        run(0.3);
        folk.strike(town, p, 6, 1, 0);
        run(2);
        assertTrue(p.busy(), "a smith hits back: " + folk.state());
        for (int i = 0; i < 12 && !p.yields(); i++) {
            beside(p, 1.4);
            folk.strike(town, p, p.health() > 0.4f ? 12 : 1, 1, 0);
            run(1);
        }
        assertTrue(p.yields(), "at " + p.health() + " " + folk.state());
        run(8);
        assertTrue(p.yields(), "as long as somebody stands there with a sword");
        folk.crime(town, Folk.Crime.BLOW, 0, p.x(), p.y(), p.z(), p); // the town knows now
        int slain = town.standing().slain();
        assertTrue(p.yields());
        folk.strike(town, p, 1e4f, 1, 0);
        assertTrue(p.dead());
        if (town.standing().killed() > 0) {
            assertEquals(slain + 1, town.standing().slain());
            Person q = find("lumberjack");
            beside(q, 1.4);
            run(0.3);
            for (int i = 0; i < 12 && !q.dead(); i++) {
                folk.strike(town, q, q.health() > 0.4f ? 12 : 1, 1, 0);
                assertFalse(q.yields(), "not to them");
                run(0.4);
            }
        }
        town.calm();
        assertEquals(0, town.standing().slain());
    }

    /** Nothing that moves besides what the town has. */
    private static final MovingGround STILL = new MovingGround() {
        @Override
        public boolean floor(double x, double z, double halfWidth, double minTop, double maxTop, float seconds, Contact out) {
            return false;
        }

        @Override
        public double top(Object piece, double x, double z, double halfWidth, float seconds) {
            return Double.NaN;
        }

        @Override
        public boolean pushOut(double x, double y, double z, double halfWidth, double height, Object standing, float seconds, double[] out) {
            return false;
        }
    };

    @Test
    @Order(-7)
    void aShutDoorStopsThemUntilTheyOpenIt() {
        player.ground = life.ground(STILL);
        player.air = air;
        Doors.Door door = folk.doors.all().stream().filter(d -> !d.where().trade() && !d.where().locked()).findFirst().orElseThrow();
        TownMap.Door w = door.where();
        double midX = w.x() + w.alongX() * 0.625;
        double midZ = w.z() + w.alongZ() * 0.625;
        go(midX + w.outX() * 1.8, w.y() + 0.02, midZ + w.outZ() * 1.8, midX, midZ);
        run(1);
        assertFalse(door.open());
        input.forward = 1;
        run(1);
        input.clear();
        double out = (player.x - w.x()) * w.outX() + (player.z - w.z()) * w.outZ();
        assertTrue(out > 0.4 && out < 1, "before it: " + out);
        float dx = (float) -w.outX();
        float dz = (float) -w.outZ();
        play.look(player.x, player.y + 1.6, player.z, dx, 0, dz);
        assertEquals(Aim.What.DOOR, play.aim.what());
        assertEquals("open it", play.aim.does());
        play.interact();
        run(0.7);
        assertEquals(1, door.swing());
        run(3);
        assertEquals(1, door.swing(), "it stays as they set it");
        input.forward = 1;
        run(0.7);
        input.clear();
        out = (player.x - w.x()) * w.outX() + (player.z - w.z()) * w.outZ();
        assertTrue(out < -0.8, "inside: " + out);
        // Shut behind them, nobody sees in.
        go(midX - w.outX() * 2.2, w.y() + 0.02, midZ - w.outZ() * 2.2, midX, midZ);
        run(0.1);
        play.look(player.x, player.y + 1.6, player.z, -dx, 0, -dz);
        assertEquals("close it", play.aim.does());
        play.interact();
        run(0.8);
        assertEquals(0, door.swing());
    }

    @Test
    @Order(-6)
    void peopleOpenDoorsAndShutThemBehindThem() {
        air.day.set(17.9, air.age()); // on their way home
        Building home = folk.map().all(TownPlan.Kind.HOUSE).getFirst();
        double[] at = home.door();
        go(at[0], home.y() + 12, at[1], home.x(), home.z());
        player.flying = true;
        Set<Doors.Door> opened = new HashSet<>();
        int shut = 0;
        for (int i = 0; i < 240 && shut < 2; i++) {
            run(0.5);
            for (Doors.Door d : folk.doors.all()) {
                if (!d.where().trade() && !d.where().locked() && d.swing() == 1) {
                    opened.add(d);
                } else if (d.swing() == 0 && opened.remove(d)) {
                    shut++;
                }
            }
        }
        assertTrue(shut >= 2, shut + " shut again, " + opened.size() + " open");
    }

    /** A hut of rock on level ground near somebody, with a wall of planks and a door in its side to the west; the door. */
    private Work hut(Person near) {
        for (int k = 0; k < 400; k++) {
            int x = (int) Math.floor(near.x() + Math.cos(k * 2.4) * (4 + k * 0.05));
            int z = (int) Math.floor(near.z() + Math.sin(k * 2.4) * (4 + k * 0.05));
            int y = (int) Math.round(near.y());
            boolean level = true;
            for (int i = -4; i < 6 && level; i++) {
                for (int j = 0; j < 6 && level; j++) {
                    level = Body.overlapsSolid(world, x + i + 0.1, y - 0.2, z + j + 0.1, x + i + 0.9, y - 0.05, z + j + 0.9)
                            && !Body.overlapsSolid(world, x + i + 0.05, y + 0.3, z + j + 0.05, x + i + 0.95, y + 4, z + j + 0.95);
                }
            }
            if (!level) {
                continue;
            }
            for (int i = 0; i < 6; i++) {
                for (int j = 0; j < 6; j++) {
                    world.setBlock(x + i, y - 1, z + j, VoxelType.STONE);
                    for (int h = 0; h < 4; h++) {
                        boolean rock = h == 3 || i == 0 && (j < 1 || j > 4) || i == 5 || j == 0 || j == 5;
                        world.setBlock(x + i, y + h, z + j, rock ? VoxelType.STONE : VoxelType.AIR);
                    }
                }
            }
            play.works.add(Shapes.beam(play.works, x + 0.5, y + 0.25, z + 3, x + 0.5, y + 2.75, z + 3));
            Shapes.Gap other = Shapes.fill(play.works, Work.Sort.PLANKS, x - 2, y + 1.5, z + 4.2, 1, 0, 0);
            assertNull(other.not());
            play.works.add(other.fill());
            Shapes.Gap gap = Shapes.fill(play.works, Work.Sort.PLANKS, x - 2, y + 1.5, z + 1.8, 1, 0, 0);
            assertNull(gap.not());
            Work wall = play.works.add(gap.fill());
            String[] not = new String[1];
            Work door = Shapes.cut(play.works, Work.Sort.DOOR, wall, Shapes.cell(wall, x - 2, y + 0.1, z + 1.3, 1, 0, 0), Shapes.cell(wall, x - 2, y + 2.3, z + 2.4, 1, 0, 0), not);
            assertNull(not[0]);
            hut = new double[]{x, y, z + 1.9};
            return Shapes.open(play.works, wall, door);
        }
        throw new AssertionError("no level ground");
    }

    /** The middle of the hut's side with the door. */
    private double[] hut;

    @Test
    @Order(9) // the hut stays
    void guardsOpenADoorThatAPlayerBuilt() {
        Person guard = find("guard");
        beside(guard, 4);
        run(0.3);
        Work door = hut(guard);
        // Where its leaf comes to when it opens.
        play.works.swing(door);
        play.works.still();
        double leafX = 0;
        double leafZ = 0;
        for (int i = 0; i < door.cubes().size(); i++) {
            leafX += (Cubes.x(door.cubes().at(i)) + 0.5) / 4 / door.cubes().size();
            leafZ += (Cubes.z(door.cubes().at(i)) + 0.5) / 4 / door.cubes().size();
        }
        play.works.swing(door);
        play.works.still();
        assertTrue(leafX > hut[0] + 0.7, "it opens inwards: " + (leafX - hut[0]));
        go(hut[0] + 4, hut[1] + 0.02, hut[2] + 2, hut[0], hut[2]);
        run(1);
        assertFalse(door.open());
        assertEquals(0, door.ajar());
        for (int i = 0; i < 4 && town.standing().mood() != Mood.HUNTED; i++) {
            folk.crime(town, Folk.Crime.KILLING, 0, player.x, player.y, player.z, null);
        }
        assertEquals(Mood.HUNTED, town.standing().mood());
        boolean opened = false;
        boolean through = false;
        for (int i = 0; i < 60 * 40 && !through; i++) {
            run(1 / 60.0);
            opened |= door.ajar() == 1;
            boolean in = folk.near().stream().anyMatch(q -> !q.dead() && q.x() > hut[0] + 1 && q.x() < hut[0] + 5 && q.z() > hut[2] - 1 && q.z() < hut[2] + 3 && Math.abs(q.y() - hut[1]) < 1.5);
            assertTrue(opened || !in, "nobody gets in by a shut door");
            assertTrue(opened || !town.down() && !play.own.injuries.any(), "nor hits through it");
            through = in;
        }
        assertTrue(through, "somebody came in: " + opened + " " + folk.state());
        town.calm();
        play.own.injuries.clear();
        go(hut[0] - 9, hut[1] + 0.02, hut[2], hut[0], hut[2]);
        for (int i = 0; i < 30 && door.open(); i++) {
            run(1);
        }
        run(1);
        assertEquals(0, door.ajar(), "it fell to behind them");
        // Stood against, it holds for a while.
        go(leafX + 0.2, hut[1] + 0.02, leafZ + 0.1, hut[0], hut[2]);
        for (int i = 0; i < 4 && town.standing().mood() != Mood.HUNTED; i++) {
            folk.crime(town, Folk.Crime.KILLING, 0, player.x, player.y, player.z, null);
        }
        assertEquals(Mood.HUNTED, town.standing().mood());
        for (int i = 0; i < 60 * 40 && !door.open(); i++) {
            run(1 / 60.0);
        }
        assertTrue(door.open(), "somebody tries it: " + folk.state());
        run(1.5);
        assertTrue(door.ajar() < 1, "it is held");
        town.calm();
        play.own.injuries.clear();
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
    @Order(-4)
    void theLeaderIsHeardFromWhereverHeCanBeSpokenTo() {
        Person p = find("leader");
        for (double off : new double[]{3, 4.4, 4.9, 5.2}) {
            go(p.x() + Math.cos(p.yaw()) * off, p.y() - 2, p.z() + Math.sin(p.yaw()) * off, p.x(), p.z());
            run(0.1);
            town.meet(p);
            run(0.5);
            assertTrue(town.talk != null && town.talk.who == p, "he talks to nobody from " + off);
            town.leave();
        }
    }

    @Test
    @Order(-4)
    void theDoorBehindTheLeaderOpensOnlyWithTheKey() {
        Doors.Door door = folk.doors.all().stream().filter(d -> d.where().locked()).findFirst().orElseThrow();
        TownMap.Door w = door.where();
        double midX = w.x() + w.alongX() * 0.625;
        double midZ = w.z() + w.alongZ() * 0.625;
        go(midX + w.outX() * 1.6, w.y() + 0.3, midZ + w.outZ() * 1.6, midX, midZ);
        run(1);
        for (int i = 0; i < 60 && door.swing() > 0; i++) {
            run(0.5); // one of the servants may be on their way through
        }
        play.look(player.x, player.y + 1.6, player.z, (float) -w.outX(), 0, (float) -w.outZ());
        assertEquals(Aim.What.DOOR, play.aim.what());
        assertEquals("try it", play.aim.does());
        play.interact();
        assertFalse(door.open(), "it is locked");
        play.own.bag.put(new Item(Kind.KEY));
        play.look(player.x, player.y + 1.6, player.z, (float) -w.outX(), 0, (float) -w.outZ());
        assertEquals("unlock it", play.aim.does());
        play.interact();
        assertTrue(door.open());
        play.own.bag.take(Kind.KEY);
        assertTrue(folk.pockets(find("servant")).has(Kind.KEY), "a servant has the key");
        assertEquals(List.of(), life.lost().stream().filter(l -> l.startsWith("servant")).toList(), "one of them gets in there and out again");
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
        assertTrue(all.contains(Kind.MENDING_THREAD), all.toString());
        assertEquals(3, all.stream().filter(k -> k.artifact() && k != Kind.MENDING_THREAD).count());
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

    /** Somebody to practise on, before them, whose left side is at their right hand. */
    private Person partner() {
        if (town.sparring() == null) {
            double[] field = life.whereIs("farmer", 0, folk.time());
            go(field[0], field[1], field[2], field[0] + 1, field[2]);
            run(0.5);
            double[] site = {player.x, player.y, player.z};
            boolean came = false;
            for (int k = 0; k < 40 && !came; k++) {
                go(site[0] + Math.cos(k * 0.8) * k * 0.6, site[1], site[2] + Math.sin(k * 0.8) * k * 0.6, site[0], site[2]);
                double y = com.example.abyss.life.Footing.ground(world, player.x, player.y, player.z, 2, 4);
                if (!Double.isNaN(y)) {
                    player.y = y;
                    came = play.spar("person", false) == null;
                }
            }
            assertTrue(came, "nobody came");
        } else {
            assertNull(play.spar("person", false));
        }
        play.own.hand = new com.example.abyss.item.Item(Kind.SWORD);
        return town.sparring();
    }

    /** A blow at a height on somebody, so far to their left. */
    private com.example.abyss.life.Cut cuts(Person p, double left, double up, boolean heavy, boolean stab) {
        double lx = Math.sin(p.yaw());
        double lz = -Math.cos(p.yaw());
        float dx = (float) -Math.cos(p.yaw());
        float dz = (float) -Math.sin(p.yaw());
        double x = p.x() + lx * left - dx * 1.5;
        double y = p.y() + up;
        double z = p.z() + lz * left - dz * 1.5;
        com.example.abyss.life.Touch.Spot at = folk.touch(p, x, y, z, dx, 0, dz, 3);
        assertNotNull(at, "nothing there");
        float[] looks = {dx, 0, dz};
        com.example.abyss.life.Cut c = new com.example.abyss.life.Cut(Kind.SWORD, heavy, stab, 1, stab ? looks : new float[]{(float) lx, 0, (float) lz}, looks,
                x + dx * at.far(), y, z + dz * at.far(), at, play.blade.strewn);
        folk.cut(town, p, c);
        return c;
    }

    @Test
    @Order(9)
    void aBladeDoesToSomebodyWhatItWouldWhereItGoes() {
        Person p = partner();
        assertFalse(cuts(p, 0.13, 0.3, false, false).severed, "a quick one only cuts");
        assertTrue(p.wound(Injuries.Part.LEFT_LEG) > 0);
        assertTrue(cuts(p, 0.13, 0.3, true, false).severed, "a heavy one goes through");
        assertEquals(3, p.wound(Injuries.Part.LEFT_LEG));
        assertFalse(p.dead(), "nobody falls dead of a leg");
        assertEquals(0, p.wound(Injuries.Part.RIGHT_LEG));

        p = partner();
        assertEquals(0, p.wound(Injuries.Part.LEFT_LEG), "somebody fresh");
        for (int i = 0; i < 6; i++) {
            assertFalse(cuts(p, 0.13, 0.3, true, true).severed, "a stab goes in, not through");
        }
        assertFalse(p.dead());

        p = partner();
        for (int i = 0; i < 6 && !p.dead(); i++) {
            cuts(p, 0, 1.1, true, false);
        }
        assertTrue(p.dead(), "but of the body they do");
        partner();
        play.spar("none", false);
        assertNull(town.sparring());
    }

    @Test
    @Order(9)
    void theSwordGoesWhereTheMouseDoes() {
        Person p = partner();
        assertEquals(Kind.SWORD, play.own.hand.kind());
        float yaw = player.yaw;
        player.pitch = -18; // at their chest
        float before = town.standing().anger();
        for (int blow = 0; blow < 2; blow++) {
            for (int i = 0; i < 60; i++) {
                frame(0);
            }
            player.yaw = yaw + 3;
            for (int i = 0; i < 40; i++) {
                frame(i < 3 || i > 12 ? 0 : -1.2f);
                if (i == 5) {
                    play.press(true);
                } else if (i == 8) {
                    play.press(false);
                }
                if (play.blade.swing().cuts()) {
                    assertFalse(play.blade.swing().stabs());
                }
            }
        }
        assertTrue(p.health() < 1 && java.util.Arrays.stream(Injuries.Part.values()).anyMatch(q -> p.wound(q) > 0), "it met them");
        assertEquals(before, town.standing().anger(), 1e-3f, "they came for this");
        play.spar("none", false);
    }

    /** A blow with anything on one place of somebody, as {@link Touch} would have it. */
    private Cut lands(Person p, Kind with, int joint, float[] at, boolean heavy) {
        folk.touch(p, p.x() - 1.5, p.y() + 1, p.z(), 1, 0, 0, 3); // so that it is known how they stand
        Cut c = new Cut(with, heavy, false, 1, new float[]{1, 0, 0}, new float[]{0, 0, 1}, p.x(), p.y() + 1, p.z(), new Touch.Spot(joint, 1, at[0], at[1], at[2]), play.blade.strewn);
        folk.cut(town, p, c);
        return c;
    }

    private static final int NECK = 2, WAIST = 1, SHOULDER_L = 3, KNEE_R = 10;

    @Test
    @Order(9)
    void platesThrowABladeBackAndCoverOnlyWhatTheyCover() {
        partner();
        assertNull(play.spar("guard", false));
        Person p = town.sparring();
        assertTrue(p.guard() >= 1, "in plates");
        float before = p.health();
        assertTrue(lands(p, Kind.SWORD, WAIST, new float[]{0, 38, 5}, true).glanced);
        assertTrue(before - p.health() < 0.1f, "hardly felt");
        assertEquals(0, p.wound(Injuries.Part.BODY));
        float edge = p.health();
        Cut weight = lands(p, Kind.HAMMER, WAIST, new float[]{0, 38, 5}, false);
        assertTrue(weight.glanced, "it bounces as well");
        assertEquals(com.example.abyss.life.Hide.Trace.DENT, weight.answer.trace(), "and leaves a dent, and they feel it");
        assertTrue(edge - p.health() > 1.4f * (before - edge), "a quick one with a hammer more than a heavy one with a blade");
        Cut leg = lands(p, Kind.SWORD, KNEE_R, new float[]{-3, 9, 1}, false);
        assertFalse(leg.glanced, "the legs are bare");
        assertTrue(p.wound(Injuries.Part.RIGHT_LEG) > 0);
        play.spar("none", false);
    }

    @Test
    @Order(9)
    void aBlowStopsAtTheWeaponInItsWay() {
        Person p = partner();
        for (Kind k : new Kind[]{Kind.SWORD, Kind.AXE, Kind.SPEAR, Kind.HAMMER}) {
            p = partner();
            play.own.hand = new com.example.abyss.item.Item(k);
            double[] steel = folk.steel(p);
            assertNotNull(steel, "they hold a sword out");
            double x = (steel[0] + steel[3]) / 2;
            double y = (steel[1] + steel[4]) / 2;
            double z = (steel[2] + steel[5]) / 2;
            double dx = p.x() - player.x;
            double dz = p.z() - player.z;
            double n = Math.hypot(dx, dz);
            Town.Clash c = town.clash(x - dx / n, y, z - dz / n, (float) (dx / n), 0, (float) (dz / n), 3, 0.09);
            assertNotNull(c, "in the way of a " + k);
            assertEquals(1, c.far(), 0.15);
            assertNull(town.clash(x - dx / n, y + 0.5, z - dz / n, (float) (dx / n), 0, (float) (dz / n), 3, 0.09), "over it there is nothing");
        }
        float before = p.health();
        town.parried(p, 1, 0, true);
        assertEquals(before, p.health(), 1e-6f, "that doesn't hurt");
        // And theirs at what the player holds.
        player.pitch = 0;
        play.own.hand = new com.example.abyss.item.Item(Kind.SWORD);
        double[] mine = play.steel();
        assertNotNull(mine);
        assertTrue(Math.hypot(mine[3] - player.x, mine[5] - player.z) > 0.6, "held out ahead");
        play.own.hand = null;
        assertNull(play.steel(), "bare hands stop nothing");
        play.spar("none", false);
    }

    @Test
    @Order(9)
    void theDeadComeApart() {
        Person p = partner();
        for (int i = 0; i < 9 && !p.dead(); i++) {
            lands(p, Kind.SWORD, WAIST, new float[]{0, 38, 4}, true);
        }
        assertTrue(p.dead());
        float anger = town.standing().anger();
        assertTrue(lands(p, Kind.AXE, SHOULDER_L, new float[]{7.5f, 39, 0}, false).severed, "an arm at the shoulder");
        assertTrue(lands(p, Kind.SWORD, NECK, new float[]{0, 48, 0}, true).severed, "the head");
        assertEquals(3, p.wound(Injuries.Part.HEAD));
        assertFalse(lands(p, Kind.HAMMER, KNEE_R, new float[]{-3, 9, 1}, true).severed, "a hammer takes nothing off");
        assertEquals(2, play.blade.strewn.pieces());
        assertEquals(anger, town.standing().anger(), 1e-3f);
        p = partner();
        assertFalse(p.dead());
        assertEquals(0, p.wound(Injuries.Part.HEAD), "somebody new, whole");
        play.spar("none", false);
    }

    /** One picture and one tick, with the look moved so far to the right. */
    private void frame(float right) {
        player.yaw += right;
        play.looks(TICK);
        air.tick(TICK);
        player.tick(world, input, TICK);
        play.tick(TICK);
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
