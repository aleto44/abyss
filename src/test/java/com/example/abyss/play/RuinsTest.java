package com.example.abyss.play;

import com.example.abyss.entity.Player;
import com.example.abyss.entity.PlayerInput;
import com.example.abyss.item.Bag;
import com.example.abyss.item.Finds;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Leavings;
import com.example.abyss.life.Below;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.chunk.ChunkPos;
import com.example.abyss.world.edit.Habit;
import com.example.abyss.world.edit.Regrowth;
import com.example.abyss.world.edit.WorldEdits;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.gen.places.Place;
import com.example.abyss.world.gen.places.Places;
import com.example.abyss.world.power.Powers;
import com.example.abyss.world.voxel.FineBlocks;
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
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What somebody can do with what was left below, at real places of a real world: look into it, take it, break it, and find it so again. */
@Tag("slow")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RuinsTest {

    private static final long SEED = 42;
    private static final float TICK = 1 / 60f;

    private final ProceduralGenerator generator = new ProceduralGenerator(SEED);
    private Below below;
    private World world;
    private Air air;
    private Powers powers;
    private Regrowth regrowth;
    private Player player;
    private Play play;
    private final Set<Long> loaded = new HashSet<>();

    @BeforeAll
    void wake() {
        below = new Below(SEED);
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
        air = new Air(SEED);
        WorldEdits edits = new WorldEdits();
        world.keepEdits(edits, air::age);
        regrowth = new Regrowth(world, edits, (x, y, z) -> false, (x, y, z) -> { });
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

    // ------------------------------------------------------------------ getting there

    private void go(double x, double y, double z) throws InterruptedException {
        player.teleport(x, y, z);
        player.vx = player.vy = player.vz = 0;
        int cx = (int) Math.floor(x) >> 5;
        int cy = (int) Math.floor(y) >> 5;
        int cz = (int) Math.floor(z) >> 5;
        for (int k = 0; k < 27; k++) {
            int ax = cx + k % 3 - 1;
            int ay = cy + k / 9 - 1;
            int az = cz + k / 3 % 3 - 1;
            if (loaded.add(ChunkPos.pack(ax, ay, az))) {
                VoxelData d = generator.generateChunk(ax, ay, az);
                world.putChunk(Chunk.fromBlocks(ax, ay, az, d.getBlocks(), d.fine().finish(d.getBlocks())));
            }
        }
        below.at(x, y, z, 0);
        while (!below.near.settled()) {
            Thread.sleep(5);
        }
        below.at(x, y, z, 0);
    }

    private Place find(Layer layer, Predicate<Place> what) throws InterruptedException {
        Place p = Places.of(SEED).in(layer, generator).stream().filter(what).findFirst().orElseThrow();
        go(p.x, p.y, p.z);
        return p;
    }

    private Place find(Predicate<Place> what) throws InterruptedException {
        for (Layer layer : List.of(Layer.HANGING_GARDENS, Layer.THE_EDGE, Layer.FOREST_DEPTHS, Layer.UPSIDE_DOWN_FOREST)) {
            if (Places.of(SEED).in(layer, generator).stream().anyMatch(what)) {
                return find(layer, what);
            }
        }
        throw new AssertionError("none like that");
    }

    /** Looks at a spot from all round until they see something there that is wanted. */
    private boolean lookAt(double x, double y, double z, Predicate<Aim> wanted) {
        for (int k = 0; k < 16 * 4; k++) {
            double a = k * Math.PI / 8;
            double far = 1.3 + 0.35 * (k / 16);
            double up = 0.9 - 0.2 * (k / 16);
            player.teleport(x + far * Math.cos(a), y + up - Player.EYE_HEIGHT, z + far * Math.sin(a));
            double d = Math.hypot(far, up);
            play.look(player.x, player.y + Player.EYE_HEIGHT, player.z, (float) (-far * Math.cos(a) / d), (float) (-up / d), (float) (-far * Math.sin(a) / d));
            if (play.aim != null && wanted.test(play.aim)) {
                return true;
            }
        }
        return false;
    }

    private boolean lookInto(Place.Holder h) {
        return lookAt(h.x(), h.y() + 0.5 * h.halfHeight(), h.z(), a -> a.of() instanceof Ruins.Left l && h.equals(l.box()));
    }

    private boolean lookOver(Place.Dead d) {
        return lookAt(d.x(), d.y() + 0.3, d.z(), a -> a.of() instanceof Ruins.Left l && d.equals(l.dead()));
    }

    private List<Item> theirs() {
        return play.spread.panels.stream().filter(p -> !p.own()).findFirst().orElseThrow().bag().items();
    }

    /** Across from what is open into their own bag, or back. */
    private void across(Spread.Slot s) {
        play.point(s.u() + 0.3, s.v() + 0.3);
        play.look(player.x, player.y + 1.6, player.z, 1, 0, 0);
        play.mouse(true, true, true, true);
        play.mouse(true, false, false, true);
        play.look(player.x, player.y + 1.6, player.z, 1, 0, 0);
    }

    private Spread.Slot slot(boolean own, Kind kind) {
        return play.spread.slots.stream().filter(s -> s.own() == own && s.item().kind() == kind).findFirst().orElseThrow();
    }

    // ------------------------------------------------------------------ what one can do there

    @Test
    void whatIsInABoxComesOutOnce() throws InterruptedException {
        Place.Holder[] box = new Place.Holder[1];
        Place p = find(q -> !q.kept() && (box[0] = q.holders.stream().filter(h -> Leavings.in(q, h).items().size() > 1).findFirst().orElse(null)) != null);
        assertTrue(lookInto(box[0]), p.name + " at " + p.x + " " + p.y + " " + p.z);
        assertEquals("look inside", play.aim.does());
        play.interact();
        assertTrue(play.isOpen());
        List<Item> all = Leavings.in(p, box[0]).items();
        assertEquals(all.toString(), theirs().toString(), "nobody was here before");
        Kind first = all.getFirst().kind();
        across(slot(false, first));
        assertTrue(play.own.all().stream().anyMatch(i -> i.kind() == first && !i.stolen()));
        play.close();
        assertTrue(lookInto(box[0]));
        play.interact();
        assertEquals(all.size() - 1, theirs().size());
        across(slot(true, first));
        assertEquals(all.size(), theirs().size(), "and there it lies again");
        play.close();
    }

    @Test
    void whoDiedThereHasABag() throws InterruptedException {
        Place.Dead[] who = new Place.Dead[1];
        Place p = find(q -> q.name.equals("lone delver") && (who[0] = q.dead.stream().filter(d -> !Leavings.on(q, d).isEmpty()).findFirst().orElse(null)) != null);
        assertTrue(lookOver(who[0]), p.name + " at " + p.x + " " + p.y + " " + p.z);
        play.interact();
        assertEquals(Leavings.on(p, who[0]).items().toString(), theirs().toString());
        play.close();
        assertFalse(play.isOpen());
    }

    @Test
    void whatLiesAboutStaysWhereItIsUntilItIsTaken() throws InterruptedException, IOException {
        Place p = find(q -> !q.kept() && q.loose.stream().anyMatch(l -> Leavings.lies(q, l) != null));
        Place.Loose l = p.loose.stream().filter(o -> Leavings.lies(p, o) != null).findFirst().orElseThrow();
        Kind kind = Leavings.lies(p, l);
        go(l.x(), l.y(), l.z());
        PlayerInput still = new PlayerInput();
        for (int i = 0; i < 60; i++) {
            air.tick(TICK);
            player.tick(world, still, TICK);
            play.tick(TICK);
        }
        assertTrue(play.lying.all().isEmpty(), "it lies on something: " + p.name + " at " + l);
        assertTrue(lookAt(l.x(), l.y() + 0.1, l.z(), a -> a.of() instanceof Finds.Find f && f.kind() == kind && Math.hypot(f.x() - l.x(), f.z() - l.z()) < 0.01));
        play.interact();
        assertTrue(play.own.all().stream().anyMatch(i -> i.kind() == kind));
        play.tick(TICK);
        assertFalse(lookAt(l.x(), l.y() + 0.1, l.z(), a -> a.of() instanceof Finds.Find f && Math.hypot(f.x() - l.x(), f.z() - l.z()) < 0.01));
        // And in the same world later on.
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        play.writeWorld(new DataOutputStream(out));
        play = another();
        play.readWorld(new DataInputStream(new ByteArrayInputStream(out.toByteArray())));
        play.tick(TICK);
        assertFalse(lookAt(l.x(), l.y() + 0.1, l.z(), a -> a.of() instanceof Finds.Find f && Math.hypot(f.x() - l.x(), f.z() - l.z()) < 0.01));
    }

    @Test
    void aBrokenBoxLosesWhatWasInIt() throws InterruptedException {
        Place.Holder[] box = new Place.Holder[1];
        Place p = find(q -> !q.kept() && (box[0] = q.holders.stream().filter(h -> !Leavings.in(q, h).isEmpty()).findFirst().orElse(null)) != null);
        Place.Holder h = box[0];
        List<Item> all = Leavings.in(p, h).items();
        player.teleport(h.x() + 20, h.y() + 20, h.z());
        powers.blast((int) Math.floor(h.x()), (int) Math.floor(h.y()), (int) Math.floor(h.z()), 2.5f);
        for (int i = 0; i < 180; i++) {
            air.tick(TICK);
            powers.tick(TICK);
            play.tick(TICK);
        }
        assertEquals(all.stream().map(i -> i.kind().name() + i.count()).sorted().toList(),
                play.lying.all().stream().map(i -> i.item.kind().name() + i.item.count()).sorted().filter(s -> all.stream().anyMatch(i -> s.equals(i.kind().name() + i.count()))).toList());
        assertFalse(lookInto(h), "there is no box any more");
    }

    @Test
    void theBellOfRainHouseIsRungFromItsPost() throws InterruptedException {
        Place p = find(Layer.CLOUD_FLOOR, q -> q.name.equals("Rain House"));
        Place.Moving m = p.moving.stream().filter(o -> o.what() == Place.Works.PULL).findFirst().orElseThrow();
        assertTrue(lookAt(m.x(), m.y(), m.z(), a -> a.of() instanceof Ruins.Pull));
        play.interact();
        assertFalse(play.isOpen());
    }

    /** What they have on the pointer lies there with the rest, not in a bag that is no more. */
    @Test
    void aBoxThatBreaksWhileItIsOpenLosesNothing() throws InterruptedException {
        Place.Holder[] box = new Place.Holder[1];
        Place p = find(q -> !q.kept() && (box[0] = q.holders.stream().filter(h -> Leavings.in(q, h).items().size() > 1).findFirst().orElse(null)) != null);
        Place.Holder h = box[0];
        List<Item> all = Leavings.in(p, h).items();
        assertTrue(lookInto(h));
        play.interact();
        Spread.Slot s = slot(false, all.getFirst().kind());
        play.point(s.u() + 0.3, s.v() + 0.3);
        play.look(player.x, player.y + 1.6, player.z, 1, 0, 0);
        play.mouse(true, true, true, false);
        play.point(s.u() + 40, s.v());
        play.look(player.x, player.y + 1.6, player.z, 1, 0, 0);
        assertNotNull(play.own.lifted, "on the pointer");
        assertEquals(all.size() - 1, theirs().size());
        int r = 2;
        for (int k = 0; k < 125; k++) {
            int x = (int) Math.floor(h.x()) + k % 5 - r;
            int y = (int) Math.floor(h.y()) + k / 25 - r;
            int z = (int) Math.floor(h.z()) + k / 5 % 5 - r;
            if (world.setBlock(x, y, z, VoxelType.AIR)) {
                play.changed(x, y, z);
            }
        }
        assertFalse(play.isOpen(), "there is nothing to look into any more");
        assertNull(play.own.lifted);
        List<String> lies = new ArrayList<>(play.lying.all().stream().map(i -> i.item.kind().name() + i.item.count()).toList());
        for (Item i : all) {
            assertTrue(lies.remove(i.kind().name() + i.count()), i + " is gone; there lies " + lies);
        }
    }

    @Test
    void whatWasOpenedIsKept() throws InterruptedException, IOException {
        Place.Holder[] box = new Place.Holder[1];
        Place p = find(q -> !q.kept() && (box[0] = q.holders.stream().filter(h -> Leavings.in(q, h).items().size() > 1).findFirst().orElse(null)) != null);
        assertTrue(lookInto(box[0]));
        play.interact();
        across(play.spread.slots.stream().filter(s -> !s.own()).findFirst().orElseThrow());
        String left = theirs().toString();
        play.close();
        byte[] kept = bytes(play);
        play = another();
        play.readBelow(new DataInputStream(new ByteArrayInputStream(kept)));
        assertArrayEquals(kept, bytes(play));
        assertTrue(lookInto(box[0]));
        play.interact();
        assertEquals(left, theirs().toString(), p.name);
        play.close();
        // One where nobody has opened anything keeps next to nothing.
        assertTrue(bytes(another()).length < 8);
        assertNull(play.spread);
        // What isn't written like this is said, not taken for boxes.
        for (int at : new int[]{0, 13}) {
            byte[] wrong = kept.clone();
            wrong[at] = 99;
            assertThrows(IOException.class, () -> another().readBelow(new DataInputStream(new ByteArrayInputStream(wrong))), "byte " + at);
        }
    }

    // ------------------------------------------------------------------ what becomes of it

    /** The materials nobody but people puts there. */
    private static final Set<VoxelType> MADE = EnumSet.of(VoxelType.PLANK, VoxelType.TIMBER, VoxelType.COBBLE, VoxelType.THATCH, VoxelType.CANVAS, VoxelType.CLOTH,
            VoxelType.IRON, VoxelType.SLATE, VoxelType.GLASS);

    /** So many days go by. */
    private void wait(int days) {
        double now = air.age() + days * Habit.DAY;
        for (int i = 0; i < 300; i++) {
            regrowth.update(now + 2.01 * i);
        }
    }

    private int made(int x, int y, int z) {
        int block = world.getBlock(x, y, z);
        int n = 0;
        for (int k = 0; k < FineBlocks.CUBES; k++) {
            n += MADE.contains(VoxelType.byId(block == VoxelType.FINE.id() ? world.getCube(x, y, z, k) : block)) ? 1 : 0;
        }
        return n;
    }

    /** Breaks what somebody built round a place, and gives back which blocks. */
    private List<int[]> tear(Place p) {
        List<int[]> torn = new ArrayList<>();
        for (int y = -2; y <= 5; y++) {
            for (int z = -7; z <= 7; z++) {
                for (int x = -7; x <= 7; x++) {
                    int[] b = {(int) Math.floor(p.x) + x, (int) Math.floor(p.y) + y, (int) Math.floor(p.z) + z};
                    if (made(b[0], b[1], b[2]) > 0 && world.setBlock(b[0], b[1], b[2], VoxelType.AIR)) {
                        regrowth.changed(b[0], b[1], b[2]);
                        torn.add(b);
                    }
                }
            }
        }
        assertTrue(torn.size() > 8, p.name + ": " + torn.size());
        return torn;
    }

    /** The layer takes a hole in a ruin the way it takes any: nobody puts the boards back. */
    @Test
    void whatIsTornDownInARuinGrowsOverAndIsNotBuiltAgain() throws InterruptedException {
        Place p = find(Layer.HANGING_GARDENS, q -> q.name.equals("hut"));
        List<int[]> torn = tear(p);
        wait(60);
        int grown = 0;
        for (int[] b : torn) {
            assertEquals(0, made(b[0], b[1], b[2]), "somebody mended it");
            grown += world.getBlock(b[0], b[1], b[2]) == VoxelType.AIR.id() ? 0 : 1;
        }
        assertTrue(grown > torn.size() / 3, "of " + torn.size() + " holes, " + grown + " are grown over");
    }

    /** Where people live they cut back what grows, so a hole there stays a hole until somebody sees to it. */
    @Test
    void nothingGrowsInAShelter() throws InterruptedException {
        Place p = find(Layer.HANGING_GARDENS, Place::kept);
        List<int[]> torn = tear(p);
        wait(60);
        for (int[] b : torn) {
            assertEquals(VoxelType.AIR.id(), world.getBlock(b[0], b[1], b[2]));
        }
    }

    private static byte[] bytes(Play play) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        play.writeBelow(new DataOutputStream(out));
        return out.toByteArray();
    }

    /** What is in a shelter belongs to whoever keeps it, wherever one looks. */
    @Test
    void aShelterIsSomebodysHouse() throws InterruptedException {
        Place p = find(Layer.FOREST_DEPTHS, Place::kept);
        Place.Holder h = p.holders.stream().filter(o -> !Leavings.in(p, o).isEmpty()).findFirst().orElseThrow();
        assertTrue(lookInto(h));
        assertNotNull(play.aim);
        assertTrue(play.aim.name().endsWith("(the Low Lamp)"), play.aim.name());
        play.interact();
        assertTrue(theirs().stream().allMatch(Item::stolen));
        Bag bag = Leavings.in(p, h);
        assertEquals(bag.items().toString(), theirs().toString());
        play.close();
    }
}
