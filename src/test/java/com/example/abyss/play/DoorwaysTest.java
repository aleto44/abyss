package com.example.abyss.play;

import com.example.abyss.build.Work;
import com.example.abyss.entity.Player;
import com.example.abyss.entity.PlayerInput;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Loose;
import com.example.abyss.life.Below;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.chunk.ChunkPos;
import com.example.abyss.world.edit.Regrowth;
import com.example.abyss.world.edit.WorldEdits;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.gen.places.Elsewhere;
import com.example.abyss.world.gen.places.Place;
import com.example.abyss.world.power.Powers;
import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Somebody goes in at the old hut's doors and out again, wrecks them, and steps into the deep puddles, on foot in a real world. */
@Tag("slow")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DoorwaysTest {

    private static final long SEED = 42;
    private static final float TICK = 1 / 60f;

    private final ProceduralGenerator generator = new ProceduralGenerator(SEED);
    private Below below;
    private List<Place> huts;
    private Place puddle;
    private World world;
    private Air air;
    private Powers powers;
    private Player player;
    private Play play;
    private final PlayerInput input = new PlayerInput();
    private final Set<Long> loaded = new HashSet<>();

    @BeforeAll
    void wake() {
        below = new Below(SEED);
        huts = Elsewhere.huts(SEED, Layer.FOREST_DEPTHS, generator);
        puddle = Elsewhere.puddles(SEED, Layer.FOREST_DEPTHS, generator).getFirst();
    }

    @AfterAll
    void leave() {
        play.finds.close();
        below.close();
    }

    /** A world nobody has been in. */
    @BeforeEach
    void arrive() {
        world = new World();
        loaded.clear();
        input.clear();
        air = new Air(SEED);
        WorldEdits edits = new WorldEdits();
        world.keepEdits(edits, air::age);
        Regrowth regrowth = new Regrowth(world, edits, (x, y, z) -> false, (x, y, z) -> { });
        powers = new Powers(world, air, regrowth, (x, y, z) -> false, (x, y, z) -> {
            regrowth.changed(x, y, z);
            play.changed(x, y, z);
        });
        player = new Player(0, 0, 0);
        play = another();
    }

    private Play another() {
        if (play != null) {
            play.finds.close();
        }
        Play p = new Play(world, player, air, powers, SEED);
        p.below(below);
        return p;
    }

    // ------------------------------------------------------------------ going about

    private void load(int cx, int cy, int cz) {
        if (loaded.add(ChunkPos.pack(cx, cy, cz))) {
            VoxelData d = generator.generateChunk(cx, cy, cz);
            world.putChunk(Chunk.fromBlocks(cx, cy, cz, d.getBlocks(), d.fine().finish(d.getBlocks())));
        }
    }

    /** What the game does about a player in a frame: it loads what they need, and looks up what is near. */
    private void loads() throws InterruptedException {
        double[] m = play.ways.middle();
        below.at(player.x, player.y, player.z, 0);
        while (!below.near.settled()) {
            Thread.sleep(2);
        }
        below.at(player.x, player.y, player.z, 0);
        for (int k = 0; k < 27; k++) {
            load(((int) Math.floor(m[0]) >> 5) + k % 3 - 1, ((int) Math.floor(m[1]) >> 5) + k / 9 - 1, ((int) Math.floor(m[2]) >> 5) + k / 3 % 3 - 1);
        }
        int[] a = play.ways.also();
        if (a != null) {
            for (int cx = a[0]; cx <= a[3]; cx++) {
                for (int cy = a[1]; cy <= a[4]; cy++) {
                    for (int cz = a[2]; cz <= a[5]; cz++) {
                        load(cx, cy, cz);
                    }
                }
            }
        }
    }

    private void tick() throws InterruptedException {
        loads();
        player.tick(world, input, TICK);
        play.tick(TICK);
    }

    private void ticks(int n) throws InterruptedException {
        for (int k = 0; k < n; k++) {
            tick();
        }
    }

    /** They stand before a hut's door, looking at it. */
    private void before(Place hut) throws InterruptedException {
        Place.Moving g = Elsewhere.gate(hut);
        player.teleport(g.x() + 1.6 * Math.cos(g.facing()), g.y() + 0.3, g.z() + 1.6 * Math.sin(g.facing()));
        player.yaw = (float) Math.toDegrees(g.facing()) + 180;
        input.clear();
        ticks(30);
    }

    /** They walk on until they are inside, or outside, and a little further. */
    private void walk(boolean in) throws InterruptedException {
        input.forward = 1;
        for (int k = 0; k < 240 && play.ways.inside() != in; k++) {
            tick();
        }
        assertEquals(in, play.ways.inside(), "at " + player.x + " " + player.y + " " + player.z);
        ticks(12);
        input.clear();
    }

    private void in(Place hut) throws InterruptedException {
        before(hut);
        walk(true);
    }

    private void out() throws InterruptedException {
        // Back to the doorway, wherever they are in the room.
        Place.Moving g = Elsewhere.gate(Elsewhere.room(SEED, generator));
        player.teleport(g.x() - 1.6 * Math.cos(g.facing()), g.y() + 0.05, g.z() - 1.6 * Math.sin(g.facing()));
        player.yaw = (float) Math.toDegrees(g.facing());
        ticks(5);
        walk(false);
    }

    private Work chest() {
        List<Work> all = play.works.all().stream().filter(w -> w.sort == Work.Sort.CHEST).toList();
        assertEquals(1, all.size());
        return all.getFirst();
    }

    private static double far(Player p, Place to) {
        return Math.hypot(p.x - to.x, p.z - to.z) + Math.abs(p.y - to.y);
    }

    /** All that a hut is of, blown away. */
    private void wreck(Place hut) {
        Place.Moving g = Elsewhere.gate(hut);
        for (int x = -4; x <= 4; x++) {
            for (int y = 0; y <= 5; y++) {
                for (int z = -4; z <= 4; z++) {
                    world.setBlock((int) Math.floor(g.x() - 1.5 * Math.cos(g.facing())) + x, (int) Math.floor(g.y() + 0.3) + y, (int) Math.floor(g.z() - 1.5 * Math.sin(g.facing())) + z,
                            VoxelType.AIR);
                }
            }
        }
    }

    // ------------------------------------------------------------------ the hut

    @Test
    void oneRoomIsBehindEveryDoor() throws InterruptedException {
        for (Place hut : huts) {
            in(hut);
            assertTrue(player.onGround);
            int own = play.works.all().size();
            assertEquals(1, own, "the chest, and no other");
            play.lying.drop(new Item(Kind.COIL), player.x, player.y + 0.5, player.z, 0, 0, 0, 0, 0);
            out();
            assertTrue(far(player, hut) < 6, "they come out where they went in");
        }
        assertEquals(2, play.lying.all().stream().filter(l -> Elsewhere.in(l.x)).count(), "both lie in the same room");
    }

    @Test
    void everyHutOfTheWorldLetsThemInAndOut() throws InterruptedException {
        for (Layer layer : Layer.values()) {
            for (Place hut : Elsewhere.huts(SEED, layer, generator)) {
                in(hut);
                out();
                assertTrue(far(player, hut) < 6, layer + ": they come out where they went in");
            }
        }
    }

    @Test
    void theyKeepTheirSpeedAndWhereTheyLook() throws InterruptedException {
        before(huts.getFirst());
        input.forward = 1;
        input.sprint = true;
        double speed = 0;
        for (int k = 0; k < 200 && !play.ways.inside(); k++) {
            speed = Math.hypot(player.vx, player.vz);
            tick();
        }
        assertTrue(play.ways.inside());
        assertEquals(speed, Math.hypot(player.vx, player.vz), 1);
        Place.Moving g = Elsewhere.gate(Elsewhere.room(SEED, generator));
        assertEquals(180, Math.abs(Math.IEEEremainder(player.yaw - Math.toDegrees(g.facing()), 360)), 1);
        assertTrue(Math.hypot(player.x - player.prevX, player.z - player.prevZ) < 0.3, "nothing is drawn halfway between the two");
    }

    @Test
    void whatIsPutInTheChestIsThereFromTheOtherDoor() throws InterruptedException {
        in(huts.getFirst());
        ticks(20);
        Work chest = chest();
        chest.bag.put(new Item(Kind.LAMP));
        out();
        in(huts.getLast());
        assertEquals(chest, chest());
        assertEquals(1, chest().bag.items().size());
    }

    @Test
    void aWreckedHutHasNoDoorAndNothingInIt() throws InterruptedException {
        Place hut = huts.getFirst();
        in(hut);
        ticks(20);
        chest().bag.put(new Item(Kind.LAMP));
        out();
        assertFalse(play.ways.ruined(hut.key));
        int lie = play.lying.all().size();
        wreck(hut);
        ticks(60);
        assertTrue(play.ways.ruined(hut.key));
        assertEquals(lie, play.lying.all().size(), "nothing falls out");
        before(hut);
        input.forward = 1;
        ticks(120);
        assertFalse(play.ways.inside());
        in(huts.getLast());
        assertEquals(1, chest().bag.items().size(), "nor is anything lost, or there twice");
    }

    @Test
    void aFewCutsDontMakeItARuin() throws InterruptedException {
        Place hut = huts.getFirst();
        before(hut);
        Place.Moving g = Elsewhere.gate(hut);
        // A hole in one side of it.
        world.setBlock((int) Math.floor(g.x() - 2 * Math.cos(g.facing()) + 2 * Math.sin(g.facing())), (int) Math.floor(g.y() + 1),
                (int) Math.floor(g.z() - 2 * Math.sin(g.facing()) - 2 * Math.cos(g.facing())), VoxelType.AIR);
        ticks(60);
        assertFalse(play.ways.ruined(hut.key));
    }

    @Test
    void whoIsInsideComesOutByAnotherDoor() throws InterruptedException {
        in(huts.getFirst());
        wreck(huts.getFirst());
        ticks(60);
        assertTrue(play.ways.ruined(huts.getFirst().key));
        for (int k = 0; k < 600 && play.ways.middle()[1] == Elsewhere.gate(huts.getFirst()).y(); k++) {
            tick();
            Thread.sleep(20); // it takes a while to find another
        }
        out();
        double[] at = {player.x, player.y, player.z};
        assertTrue(far(player, huts.getFirst()) > 20, "not where the ruin is, but at " + List.of(at[0], at[1], at[2]));
    }

    @Test
    void withNoOtherDoorLeftTheyComeOutAtTheRuin() throws InterruptedException, IOException {
        Place last = huts.getFirst();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bytes);
        List<Long> others = new ArrayList<>();
        for (Layer layer : Layer.values()) {
            Elsewhere.huts(SEED, layer, generator).stream().filter(h -> h.key != last.key).forEach(h -> others.add(h.key));
        }
        out.writeByte(1);
        out.writeBoolean(false);
        out.writeInt(others.size());
        for (long key : others) {
            out.writeLong(key);
        }
        out.writeBoolean(false);
        play.ways.read(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray())));
        in(last);
        wreck(last);
        ticks(60);
        assertTrue(play.ways.ruined(last.key));
        Place.Moving g = Elsewhere.gate(Elsewhere.room(SEED, generator));
        player.teleport(g.x() - 1.6 * Math.cos(g.facing()), g.y() + 0.05, g.z() - 1.6 * Math.sin(g.facing()));
        player.yaw = (float) Math.toDegrees(g.facing());
        input.forward = 1;
        for (int k = 0; k < 1500 && play.ways.inside(); k++) {
            tick();
            Thread.sleep(5); // until it is known that there is no other
        }
        assertFalse(play.ways.inside());
        assertTrue(far(player, last) < 12);
    }

    @Test
    void theSaveKeepsAllOfIt() throws InterruptedException, IOException {
        wreckedAndInside();
        ByteArrayOutputStream ways = new ByteArrayOutputStream();
        play.ways.write(new DataOutputStream(ways));
        ByteArrayOutputStream works = new ByteArrayOutputStream();
        play.writeWorks(new DataOutputStream(works));
        play = another();
        play.readWorks(new DataInputStream(new ByteArrayInputStream(works.toByteArray())));
        play.ways.read(new DataInputStream(new ByteArrayInputStream(ways.toByteArray())));
        assertTrue(play.ways.ruined(huts.getLast().key));
        ticks(30);
        assertEquals(1, chest().bag.items().size(), "and no second chest is put in");
        out();
        assertTrue(far(player, huts.getFirst()) < 6, "they come out by the door they came in by before");
    }

    private void wreckedAndInside() throws InterruptedException {
        before(huts.getLast());
        wreck(huts.getLast());
        ticks(60);
        in(huts.getFirst());
        ticks(20);
        chest().bag.put(new Item(Kind.LAMP));
    }

    // ------------------------------------------------------------------ the puddle

    private void beside() throws InterruptedException {
        Place.Moving g = Elsewhere.gate(puddle);
        player.teleport(g.x() + 1.6 * Math.cos(puddle.facing), g.y() + 0.6, g.z() + 1.6 * Math.sin(puddle.facing));
        player.yaw = (float) Math.toDegrees(puddle.facing) + 180;
        input.clear();
        ticks(30);
    }

    @Test
    void everyPuddleOfTheWorldLetsThemInAndOut() throws InterruptedException {
        for (Layer layer : Layer.values()) {
            for (Place p : Elsewhere.puddles(SEED, layer, generator)) {
                puddle = p;
                whoStepsInSinksAndGetsOutTheWayTheyCame();
            }
        }
    }

    @Test
    void whoStepsInSinksAndGetsOutTheWayTheyCame() throws InterruptedException {
        beside();
        // They walk on, as over any other ground.
        input.forward = 1;
        for (int k = 0; k < 300 && !play.ways.inside(); k++) {
            tick();
        }
        assertTrue(play.ways.inside(), "at " + player.x + " " + player.y + " " + player.z);
        input.clear();
        ticks(210);
        Place.Moving g = Elsewhere.gate(Elsewhere.pool(SEED, Elsewhere.behind(Elsewhere.gate(puddle)), generator));
        assertTrue(player.y < g.y() - 10, "it draws them down, to " + (player.y - g.y()));
        // Up again, and over the edge.
        input.jump = true;
        for (int k = 0; k < 900 && play.ways.inside(); k++) {
            tick();
        }
        assertFalse(play.ways.inside(), "still " + (player.y - g.y()) + " under it");
        input.forward = 1;
        for (int k = 0; k < 200 && !player.onGround; k++) {
            tick();
        }
        assertTrue(player.onGround && player.submerged < 0.1, "out of the water, at " + (player.y - Elsewhere.gate(puddle).y()));
        assertTrue(far(player, puddle) < 6);
    }

    @Test
    void whoeverRunsOverItIsInItAndWhoeverJumpsOverItIsNot() throws InterruptedException {
        beside();
        input.forward = 1;
        input.sprint = true;
        for (int k = 0; k < 120 && !play.ways.inside(); k++) {
            tick();
        }
        assertTrue(play.ways.inside(), "at " + player.x + " " + player.y + " " + player.z);
        beside();
        input.forward = 1;
        input.sprint = true;
        input.jump = true;
        Place.Moving g = Elsewhere.gate(puddle);
        for (int k = 0; k < 24; k++) {
            tick();
            input.jump = false;
        }
        input.clear();
        ticks(60);
        assertFalse(play.ways.inside());
        assertTrue(Math.hypot(player.x - g.x(), player.z - g.z()) > 0.6);
    }

    @Test
    void whatFallsInLiesAtTheBottom() throws InterruptedException {
        beside();
        Place.Moving g = Elsewhere.gate(puddle);
        Loose l = play.lying.drop(new Item(Kind.COIL), g.x(), g.y() + 0.5, g.z(), 0, 0, 0, 0, 0);
        ticks(60);
        assertTrue(Elsewhere.in(l.x));
        // What is far from them waits: it goes on falling once they come after it.
        player.teleport(g.x(), g.y() - 1, g.z());
        for (int k = 0; k < 1800 && !(play.ways.inside() && l.rests()); k++) {
            tick();
        }
        assertTrue(l.rests() && l.y < Elsewhere.gate(Elsewhere.pool(SEED, (int) g.size(), generator)).y() - 20, "it came to rest at " + l.y);
    }
}
