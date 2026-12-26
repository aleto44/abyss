package com.example.abyss.play;

import com.example.abyss.entity.Player;
import com.example.abyss.entity.PlayerInput;
import com.example.abyss.item.Device;
import com.example.abyss.item.Haven;
import com.example.abyss.item.Injuries;
import com.example.abyss.item.Item;
import com.example.abyss.item.Journal;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Ledger;
import com.example.abyss.item.Numbers;
import com.example.abyss.life.Below;
import com.example.abyss.life.Folk;
import com.example.abyss.life.Life;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.chunk.ChunkPos;
import com.example.abyss.world.edit.Regrowth;
import com.example.abyss.world.edit.WorldEdits;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.gen.places.Place;
import com.example.abyss.world.gen.places.Places;
import com.example.abyss.world.power.Powers;
import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Those who live in the shelters, at the real houses of a real world: that they are there, what they do for somebody, and what comes of robbing or killing them. */
@Tag("slow")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@Execution(ExecutionMode.SAME_THREAD)
class KeepersTest {

    private static final long SEED = 42;
    private static final float TICK = 1 / 60f;

    private final ProceduralGenerator generator = new ProceduralGenerator(SEED);
    private final Map<Long, VoxelData> ground = new HashMap<>();
    private final Set<Long> loaded = new HashSet<>();
    private final PlayerInput input = new PlayerInput();
    private Below below;
    private Life life;
    private World world;
    private Air air;
    private Powers powers;
    private Player player;
    private Play play;
    private Place place;

    @BeforeAll
    void wake() throws InterruptedException {
        below = new Below(SEED);
        air = new Air(SEED);
        life = new Life(SEED, air.day);
        while (!life.ready()) {
            Thread.sleep(20);
        }
    }

    @AfterAll
    void close() {
        below.close();
        life.close();
    }

    @BeforeEach
    void arrive() {
        world = new World();
        loaded.clear();
        WorldEdits edits = new WorldEdits();
        world.keepEdits(edits, air::age);
        Regrowth regrowth = new Regrowth(world, edits, (x, y, z) -> false, (x, y, z) -> { });
        powers = new Powers(world, air, regrowth, (x, y, z) -> false, (x, y, z) -> play.changed(x, y, z));
        player = new Player(0, 0, 0);
        Folk folk = life.folk(world);
        folk.patient = true;
        play = new Play(world, player, air, powers, SEED);
        play.arrive(folk, SEED);
        play.below(below);
        air.day.set(11, air.age());
    }

    @AfterEach
    void leave() {
        play.finds.close();
    }

    // ------------------------------------------------------------------ getting there

    private void run(double seconds) {
        for (int i = 0; i < seconds * 60; i++) {
            play.looks(TICK);
            air.tick(TICK);
            player.tick(world, input, TICK);
            play.tick(TICK);
            powers.tick(TICK);
        }
    }

    private boolean until(double seconds, BooleanSupplier so) {
        for (int i = 0; i < seconds * 10 && !so.getAsBoolean(); i++) {
            run(0.1);
        }
        return so.getAsBoolean();
    }

    /** Into the first room of a layer's shelter, with the world there about them. */
    private Keepers.Kept go(Layer layer) throws InterruptedException {
        place = Places.of(SEED).shelter(layer, generator);
        assertNotNull(place, layer + " has a shelter on seed " + SEED);
        Place.Refuge r = place.refuges.getFirst();
        go(r.x(), r.y() + 0.05, r.z());
        return play.keepers.of(layer);
    }

    private void go(double x, double y, double z) throws InterruptedException {
        player.teleport(x, y, z);
        for (int k = 0; k < 45; k++) {
            int ax = ((int) Math.floor(x) >> 5) + k % 3 - 1;
            int ay = ((int) Math.floor(y) >> 5) + k / 9 - 2;
            int az = ((int) Math.floor(z) >> 5) + k / 3 % 3 - 1;
            if (loaded.add(ChunkPos.pack(ax, ay, az))) {
                VoxelData d = ground.computeIfAbsent(ChunkPos.pack(ax, ay, az), p -> generator.generateChunk(ax, ay, az));
                world.putChunk(Chunk.fromBlocks(ax, ay, az, d.getBlocks().clone(), d.fine().finish(d.getBlocks())));
            }
        }
        below.at(x, y, z, 0);
        while (!below.near.settled()) {
            Thread.sleep(5);
        }
        below.at(x, y, z, 0);
    }

    /** Waits until somebody of the house is there: how they look is worked out meanwhile. */
    private Keeper somebody() throws InterruptedException {
        // By the clock, since that is on other threads and takes as long as the computer lets it.
        for (long until = System.nanoTime() + 120_000_000_000L; play.keepers.near.isEmpty() && System.nanoTime() < until; ) {
            Thread.sleep(10);
            run(TICK);
        }
        assertFalse(play.keepers.near.isEmpty(), "nobody is at home");
        return play.keepers.near.stream().filter(k -> k.nr == 0).findFirst().orElse(play.keepers.near.getFirst());
    }

    private void kills(Keeper k) {
        play.town.folk.strike(play.town, k.self.person(), 1e4f, 1, 0);
        run(0.2);
        assertTrue(k.self.person().dead());
    }

    /** As if they had it in their bag already. */
    private Item steals(Keepers.Kept k) {
        Device d = play.keepers.relic(k);
        assertNotNull(d, "their relic stands there");
        play.devices.remove(d);
        play.own.bag.put(d.item);
        play.keepers.taken(d);
        return d.item;
    }

    private void picks(String part) {
        Town.Choice found = play.town.talk.choices.stream().filter(c -> c.label().contains(part)).findFirst().orElse(null);
        assertNotNull(found, () -> part + " isn't there: " + play.town.talk.choices.stream().map(Town.Choice::label).toList());
        found.act().run();
    }

    private void talks(Keeper k) {
        double[] at = com.example.abyss.delve.Legs.stand(world, k.self.person().x() + 1.2, k.self.person().y() + 0.2, k.self.person().z());
        player.teleport(at[0], at[1], at[2]);
        play.town.meet(k.self.person());
        assertNotNull(play.town.talk, k::state);
    }

    /** What is written of a household, read by another one. */
    private Keepers again() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        play.keepers.write(new DataOutputStream(out));
        Keepers k = new Keepers(play);
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(out.toByteArray()));
        k.read(in);
        assertEquals(0, in.available(), "all of it is read");
        return k;
    }

    // ------------------------------------------------------------------ what they do for somebody

    @Test
    void everyShelterHasSomebodyInItsHousehold() {
        for (Layer l : Layer.values()) {
            boolean kept = Places.of(SEED).shelter(l, generator) != null;
            assertEquals(kept, Household.in(l) != null, l.name());
        }
        assertEquals(3, Household.all().stream().filter(Household::relic).count());
        assertEquals(List.of(Layer.THE_EDGE, Layer.FOREST_DEPTHS), Household.all().stream().filter(Household::camp).map(Household::layer).toList());
    }

    /** The world within a few blocks of the door and the first room of every shelter, worked out side by side. */
    private void doorsteps() {
        ThreadLocal<ProceduralGenerator> own = ThreadLocal.withInitial(() -> new ProceduralGenerator(SEED));
        Set<Long> all = new HashSet<>();
        for (Haven h : Haven.values()) {
            Place p = Places.of(SEED).shelter(h.layer, generator);
            Place.Refuge r = p.refuges.getFirst();
            for (double[] at : new double[][]{{p.x, p.y, p.z}, {r.x(), r.y(), r.z()}}) {
                for (int k = 0; k < 8; k++) {
                    all.add(ChunkPos.pack((int) Math.floor(at[0] - 5 + 10 * (k & 1)) >> 5, (int) Math.floor(at[1] - 3 + 6 * (k >> 1 & 1)) >> 5, (int) Math.floor(at[2] - 5 + 10 * (k >> 2)) >> 5));
                }
            }
        }
        Map<Long, VoxelData> made = new java.util.concurrent.ConcurrentHashMap<>();
        all.parallelStream().forEach(c -> made.put(c, own.get().generateChunk(ChunkPos.x(c), ChunkPos.y(c), ChunkPos.z(c))));
        made.forEach((c, d) -> world.putChunk(Chunk.fromBlocks(ChunkPos.x(c), ChunkPos.y(c), ChunkPos.z(c), d.getBlocks().clone(), d.fine().finish(d.getBlocks()))));
    }

    private void stands(double x, double y, double z) throws InterruptedException {
        player.teleport(x, y, z);
        below.at(x, y, z, 0);
        while (!below.near.settled()) {
            Thread.sleep(5);
        }
        below.at(x, y, z, 0);
        run(0.6);
    }

    /** At the door the book gets its name, in a room its note; and it is called there what it is called in the world. */
    @Test
    void everyShelterGoesIntoTheBook() throws InterruptedException {
        doorsteps();
        for (Haven h : Haven.values()) {
            place = Places.of(SEED).shelter(h.layer, generator);
            assertEquals(place.name, h.label);
            play.book.clear();
            player.flying = true;
            player.pitch = -85; // the middle of the doorway is right under their eyes
            stands(place.x, place.y + 0.05, place.z);
            assertEquals(h, play.book.haven(h.layer), h + " from its door");
            if (play.ruins.refuge(player.x, player.y, player.z) == null) {
                assertTrue(play.book.line(Journal.key(h)).isEmpty(), h + " says nothing from out there");
            }
            Place.Refuge r = place.refuges.getFirst();
            stands(r.x(), r.y() + 0.05, r.z());
            assertFalse(play.book.line(Journal.key(h)).isEmpty(), h + " from inside");
        }
    }

    @Test
    void whoComesInRestsAsInTheirOwnRoom() throws InterruptedException {
        Keepers.Kept k = go(Layer.HANGING_GARDENS);
        Keeper ilse = somebody();
        assertEquals("Ilse", ilse.self.person().name());
        assertTrue(play.keepers.restful());
        play.own.injuries.harm(Injuries.Part.LEFT_LEG, 1);
        assertTrue(play.own.injuries.any());
        assertTrue(until(Numbers.REST * 1.2 + 5, () -> !play.own.injuries.any()), "a step a minute");
        k.wronged = true;
        assertFalse(play.keepers.restful(), "not with whoever hurt them");
    }

    @Test
    void theMenderIsSlowerButMendsAnywhereInTheHouse() throws InterruptedException {
        go(Layer.UPSIDE_DOWN_FOREST);
        Keeper linde = somebody();
        play.own.injuries.harm(Injuries.Part.RIGHT_ARM, 2);
        talks(linde);
        picks("mend");
        float was = play.own.injuries.mended(Injuries.Part.RIGHT_ARM);
        run(9);
        assertTrue(play.own.injuries.mended(Injuries.Part.RIGHT_ARM) > was + 0.05f, linde::state);
    }

    @Test
    void nobodyDrawsABladeWhereALampIsKept() throws InterruptedException {
        go(Layer.CLOUD_FLOOR);
        assertTrue(play.keepers.truce(player.x, player.y, player.z));
        assertFalse(play.keepers.truce(player.x + 60, player.y, player.z));
        play.keepers.dies(Layer.CLOUD_FLOOR, 3);
        assertFalse(play.keepers.truce(player.x, player.y, player.z), "but only as long as it burns");
    }

    @Test
    void theCampsBuyForLessThanTheHallAndSellForMoreThanTheTown() throws InterruptedException {
        go(Layer.THE_EDGE);
        Keeper jorun = somebody();
        assertEquals("stovepipe", play.keepers.trade(jorun.self.person()));
        assertTrue(Keepers.GIVES < 1 && Keepers.ASKS > 1);
        talks(jorun);
        picks("What have you got?");
        assertTrue(play.isOpen(), "a shop is open");
        play.keepers.of(Layer.THE_EDGE).people[2].dead = true;
        play.keepers.of(Layer.THE_EDGE).people[2].died = air.now() - 9 * 24 * com.example.abyss.world.air.Day.HOUR;
        assertEquals(0, play.keepers.supplied(jorun.self.person()), "nobody carries anything down any more");
    }

    @Test
    void theLedgerSaysWhereTheCampsAre() {
        play.keepers.writesNow();
        List<String> notes = play.master.notes(Journal.TOWN);
        assertTrue(notes.containsAll(List.of(Ledger.STOVEPIPE, Ledger.LOW_LAMP)), notes.toString());
        for (String key : List.of(Ledger.STOVEPIPE, Ledger.LOW_LAMP)) {
            String s = play.master.line(key).stream().map(Journal.Word::text).collect(java.util.stream.Collectors.joining(" "));
            assertTrue(s.length() < Journal.NOTE, s);
            assertTrue(s.matches(".*[1-9]\\d+ under the .*"), s);
        }
    }

    // ------------------------------------------------------------------ their relics

    @Test
    void whoStealsTheirRelicIsAfterwardsNoFriendUntilItIsBack() throws InterruptedException {
        Keepers.Kept k = go(Layer.THE_THROAT);
        Keeper brock = somebody();
        run(1);
        Item relic = steals(k);
        run(0.3);
        assertTrue(k.gone && k.wronged);
        assertFalse(play.keepers.restful());
        assertTrue(until(12, () -> brock.self.fights()), brock::state);
        brock.self.stops();
        talks(brock);
        picks("It's yours");
        assertFalse(k.gone || k.wronged, "that can be made good");
        assertNotNull(play.keepers.relic(k));
        assertFalse(play.own.all().contains(relic));
    }

    @Test
    void whoKillsThemAndLeavesItIsKnownWhenTheyAreMadeAgain() throws InterruptedException {
        Keepers.Kept k = go(Layer.OCEANIA);
        kills(somebody());
        assertTrue(play.keepers.burns(place), "the lamp is only waiting for them");
        assertTrue(until(70, () -> !k.people[0].dead), "made again");
        assertEquals(1, k.people[0].times);
        assertTrue(k.slain && k.wronged);
        assertTrue(play.keepers.near.stream().anyMatch(o -> o.nr == 0 && !o.self.person().dead()));
    }

    @Test
    void whoKillsThemAndTakesItHasThemStepOutWhereverItRootsOnce() throws InterruptedException {
        Keepers.Kept k = go(Layer.THE_BOILER);
        kills(somebody());
        Item relic = steals(k);
        run(0.5);
        assertTrue(k.dark >= 0, "nobody keeps the lamp");
        assertFalse(play.keepers.burns(place));
        run(60);
        assertTrue(k.people[0].dead, "not there: it is gone");
        assertTrue(play.own.lose(relic));
        Device d = new Device(relic, player.x + 2, player.y, player.z, 0, air.age(), 0);
        play.devices.add(d);
        run(2);
        assertTrue(k.people[0].dead, "it hasn't rooted yet");
        play.devices.remove(d);
        play.devices.add(new Device(relic, d.x, d.y, d.z, 0, air.age() - Numbers.ROOTS - 1, 0));
        assertTrue(until(3, () -> !k.people[0].dead), "they step out of it");
        Keeper wick = play.keepers.near.stream().filter(o -> !o.self.person().dead()).findFirst().orElseThrow();
        assertTrue(until(15, () -> wick.self.fights()), wick::state);
        kills(wick);
        run(5);
        assertTrue(k.people[0].dead && k.came, "once for each time it was taken");
    }

    @Test
    void whoHasNoRelicStaysDeadAndTheirLampGoesOutUntilSomebodyTakesItUp() throws InterruptedException {
        Keepers.Kept k = go(Layer.CLOUD_FLOOR);
        assertNull(play.keepers.relic(k));
        kills(somebody());
        run(60);
        assertTrue(k.people[0].dead && k.dark >= 0);
        assertFalse(play.keepers.restful());
        Place.Lit l = place.lit.getFirst();
        assertFalse(burning(l), "its flames are out");
        play.lying.drop(new Item(Kind.LAMP), player.x, player.y + 0.4, player.z, 0, 0, 0, 0, air.age());
        assertTrue(until(6, () -> play.keepers.burns(place)), "somebody has lit it again");
        run(1);
        assertTrue(burning(l));
        assertTrue(play.keepers.restful());
    }

    private boolean burning(Place.Lit l) {
        for (int x = (int) Math.floor(l.x() - 1); x <= l.x() + 1; x++) {
            for (int y = (int) Math.floor(l.y() - 1); y <= l.y() + 1; y++) {
                for (int z = (int) Math.floor(l.z() - 1); z <= l.z() + 1; z++) {
                    if (world.getBlock(x, y, z) == VoxelType.LAMP.id()) {
                        return true;
                    }
                    for (int s = 0; s < 64; s++) {
                        if (world.getBlock(x, y, z) == VoxelType.FINE.id() && (byte) world.getCube(x, y, z, s) == VoxelType.LAMP.id()) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    @Test
    void nobodyHasOneInAHardWorld() throws InterruptedException {
        play.fate.begins(true);
        Keepers.Kept k = go(Layer.THE_THROAT);
        kills(somebody());
        assertNull(play.keepers.relic(k));
        assertTrue(k.dark >= 0);
    }

    @Test
    void allOfItIsKept() throws InterruptedException, IOException {
        Keepers.Kept k = go(Layer.THE_THROAT);
        somebody();
        k.bled = k.furious = true;
        k.fond = 4;
        k.people[0].met = true;
        k.people[0].told = 3;
        play.keepers.dies(Layer.HANGING_GARDENS, 2);
        play.keepers.takesUp(play.keepers.of(Layer.HANGING_GARDENS), "Elke");
        Keepers a = again();
        Keepers.Kept b = a.of(Layer.THE_THROAT);
        assertTrue(b.bled && b.furious && !b.gone && !b.slain);
        assertEquals(4, b.fond);
        assertEquals(3, b.people[0].told);
        assertNotNull(b.relic);
        assertEquals("Elke", a.of(Layer.HANGING_GARDENS).heir);
        assertTrue(a.of(Layer.HANGING_GARDENS).people[0].dead);
    }
}
