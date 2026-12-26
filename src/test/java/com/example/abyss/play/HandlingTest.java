package com.example.abyss.play;

import com.example.abyss.entity.Gifts;
import com.example.abyss.entity.Player;
import com.example.abyss.entity.PlayerInput;
import com.example.abyss.item.Device;
import com.example.abyss.item.Injuries;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.sound.Sound;
import com.example.abyss.item.Numbers;
import com.example.abyss.world.World;
import java.util.ArrayList;
import java.util.List;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.edit.Regrowth;
import com.example.abyss.world.edit.WorldEdits;
import com.example.abyss.world.power.Powers;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What a player does with their things is heard: once, when it happens, and as what it is. */
class HandlingTest {

    private static final float TICK = 1 / 60f;
    /** Rock up to here on one side of x = 4, and thirty blocks lower on the other. */
    private static final int TOP = 32;

    private World world;
    private Air air;
    private Player player;
    private Play play;
    private final PlayerInput input = new PlayerInput();

    @BeforeEach
    void make() {
        world = new World();
        air = new Air(42);
        WorldEdits edits = new WorldEdits();
        world.keepEdits(edits, air::age);
        Regrowth regrowth = new Regrowth(world, edits, (x, y, z) -> false, (x, y, z) -> { });
        Powers powers = new Powers(world, air, regrowth, (x, y, z) -> false, regrowth::changed);
        for (int cx = -2; cx <= 2; cx++) {
            for (int cz = -2; cz <= 2; cz++) {
                for (int cy = -2; cy <= 3; cy++) {
                    world.putChunk(Chunk.uniform(cx, cy, cz, cy < 0 || cy < 1 && cx < 0 ? VoxelType.STONE : VoxelType.AIR));
                }
            }
        }
        player = new Player(-4.5, TOP, 0.5);
        player.yaw = 0;
        play = new Play(world, player, air, powers, 42);
    }

    /** Nobody looks for what lies about there any more. */
    @AfterEach
    void leave() {
        play.finds.close();
    }

    private void run(double seconds) {
        for (int i = 0; i < seconds * 60; i++) {
            air.tick(TICK);
            player.tick(world, input, TICK);
            play.tick(TICK);
        }
    }

    private void look(float yaw, float pitch) {
        player.yaw = yaw;
        player.pitch = pitch;
        float[] d = dir();
        play.look(player.x, player.y + Player.EYE_HEIGHT, player.z, d[0], d[1], d[2]);
    }

    private float[] dir() {
        double y = Math.toRadians(player.yaw);
        double p = Math.toRadians(player.pitch);
        return new float[]{(float) (Math.cos(p) * Math.cos(y)), (float) Math.sin(p), (float) (Math.cos(p) * Math.sin(y))};
    }

    private void use() {
        float[] d = dir();
        play.use(true, true, player.x, player.y + Player.EYE_HEIGHT, player.z, d[0], d[1], d[2], TICK);
    }

    private final List<Sound> heard = new ArrayList<>();
    private final List<double[]> where = new ArrayList<>();

    private void listen() {
        play.ears = (s, x, y, z, loud, pitch) -> {
            assertTrue(loud > 0 && loud <= 1 && pitch > 0.5f && pitch < 2, s + " " + loud + " " + pitch);
            heard.add(s);
            where.add(new double[]{x, y, z});
        };
        run(1);
        heard.clear();
        where.clear();
    }

    /** What was heard since it was asked last, in so many seconds from now. */
    private List<Sound> after(double seconds) {
        run(seconds);
        List<Sound> out = List.copyOf(heard);
        heard.clear();
        return out;
    }

    @Test
    void whatIsLetFallIsHeardWhenItComesDownAndWhereItLies() {
        play.give(new Item(Kind.JOINT_PICK));
        listen();
        player.pitch = -30;
        play.drop();
        assertEquals(List.of(), after(0.1), "it is still in the air");
        List<Sound> s = after(3);
        assertEquals(1, s.stream().filter(k -> k == Sound.DROP_METAL).count(), s::toString);
        var l = play.lying.all().getFirst();
        double[] at = where.getFirst();
        assertTrue(Math.hypot(at[0] - l.x, at[2] - l.z) < 1.5, "it is heard where it came down");
        look((float) Math.toDegrees(Math.atan2(l.z - player.z, l.x - player.x)),
                (float) Math.toDegrees(Math.atan2(l.y + 0.1 - player.y - Player.EYE_HEIGHT, Math.hypot(l.x - player.x, l.z - player.z))));
        play.interact();
        assertEquals(List.of(Sound.TAKE_METAL), after(1));
        assertEquals(List.of(), after(5), "and nothing goes on");
    }

    @Test
    void whatIsLaidDownByHandIsHeardToo() {
        play.give(new Item(Kind.CRATE));
        listen();
        look(0, -50);
        use();
        assertNull(play.own.hand);
        List<Sound> s = after(2);
        assertTrue(s.contains(Sound.DROP_WOOD) && s.contains(Sound.HEAVY_LANDS) && s.size() == 2, s::toString);
    }

    @Test
    void goodsGoIntoThePouchAsWhatTheyAre() {
        play.give(new Item(Kind.BARS));
        listen();
        look(0, -50);
        use();
        assertNull(play.own.hand);
        assertEquals(List.of(Sound.BAG_RUSTLES, Sound.TAKE_METAL), after(2));
    }

    @Test
    void theBagRustlesWhenSomethingGoesIn() {
        listen();
        play.own.bag.put(new Item(Kind.DRESSING));
        List<Sound> s = after(1);
        assertTrue(s.contains(Sound.BAG_RUSTLES), s::toString);
        play.own.bag.put(Item.coins(5));
        s = after(1);
        assertTrue(s.contains(Sound.COINS), s::toString);
        play.layOut();
        assertEquals(List.of(Sound.BAG_OPENS), after(1));
    }

    @Test
    void whatHalfADoorAndAKegDoIsHeard() {
        play.give(new Item(Kind.HALF_DOOR));
        listen();
        player.teleport(-3.5, TOP, 0.5);
        look(180, -35);
        use();
        assertFalse(after(0.5).isEmpty(), "one half is set down");
        List<Sound> goes = new ArrayList<>();
        player.teleport(-12.5, TOP, 0.5);
        play.give(new Item(Kind.POWDER));
        after(0.5);
        look(180, -35);
        use();
        assertTrue(after(0.2).contains(Sound.KINDLE));
        play.goesOn((s, which, x, y, z) -> goes.add(s));
        assertEquals(List.of(Sound.FUSE), goes);
    }

    /** All they had goes to the body at once: that is not a hundred things taken off, and money counted. */
    @Test
    void whoDiesDoesNotRattle() {
        play.give(new Item(Kind.JOINT_PICK));
        play.own.hooks.add(new Item(Kind.COIL));
        play.own.bag.put(Item.coins(30));
        listen();
        player.teleport(-4.5, TOP + 45, 0.5);
        for (int i = 0; i < 300 && !play.down(); i++) {
            run(TICK);
        }
        assertTrue(play.down() && play.own.all().isEmpty());
        List<Sound> rest = new ArrayList<>(after(1));
        assertTrue(rest.contains(Sound.LAND_HARD), "the ground is heard");
        rest.removeAll(List.of(Sound.LAND_HARD, Sound.HIT_FLESH, Sound.HIT_BONE));
        assertEquals(List.of(), rest);
    }

    @Test
    void whoComesToThemselvesElsewhereHearsNothingOfTheirThings() throws Exception {
        play.give(new Item(Kind.JOINT_PICK));
        play.own.bag.put(Item.coins(30));
        play.lying.drop(new Item(Kind.BARS), -3, TOP + 0.02, 1, 0, 0, 0, 0, air.age());
        run(1);
        ByteArrayOutputStream mine = new ByteArrayOutputStream();
        ByteArrayOutputStream worlds = new ByteArrayOutputStream();
        play.writePlayer(new DataOutputStream(mine));
        play.writeWorld(new DataOutputStream(worlds));
        make();
        List<Sound> all = new ArrayList<>();
        play.ears = (s, x, y, z, loud, pitch) -> all.add(s);
        play.readWorld(new DataInputStream(new ByteArrayInputStream(worlds.toByteArray())));
        play.readPlayer(new DataInputStream(new ByteArrayInputStream(mine.toByteArray())));
        run(2);
        assertEquals(List.of(), all, "a world that is opened is silent");
    }
}
