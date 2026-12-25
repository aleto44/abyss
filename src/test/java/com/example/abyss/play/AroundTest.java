package com.example.abyss.play;

import com.example.abyss.entity.Gifts;
import com.example.abyss.entity.Player;
import com.example.abyss.entity.PlayerInput;
import com.example.abyss.item.Device;
import com.example.abyss.item.Injuries;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Loose;
import com.example.abyss.life.Shots;
import com.example.abyss.sound.Noises;
import com.example.abyss.mob.Pit;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.edit.Regrowth;
import com.example.abyss.world.edit.WorldEdits;
import com.example.abyss.world.power.Powers;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The Breath Anchor in the air, what an arrow takes along, and water that falls up, with nobody else about. Whom The Nail holds is in {@link NailTest}. */
class AroundTest {

    private static final float TICK = 1 / 60f;
    /** Rock up to here on one side of x = 0, and thirty blocks lower on the other; a wall of planks beyond that. */
    private static final int TOP = 32;
    private static final int WALL = 32;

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
                for (int cy = -2; cy <= 4; cy++) {
                    world.putChunk(Chunk.uniform(cx, cy, cz, cy < 0 || cy < 1 && cx < 0 ? VoxelType.STONE : cx == 1 && cy < 3 ? VoxelType.PLANK : VoxelType.AIR));
                }
            }
        }
        player = new Player(-4.5, TOP, 0.5);
        play = new Play(world, player, air, powers, 42);
        play.meets(new Pit(42, new Noises()));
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

    private void use() {
        play.use(true, true, player.x, player.y + Player.EYE_HEIGHT, player.z, 1, 0, 0, TICK);
        play.use(false, false, player.x, player.y + Player.EYE_HEIGHT, player.z, 1, 0, 0, TICK);
    }

    private void has(Kind k) {
        play.own.hand = k == null ? null : new Item(k);
    }

    // ------------------------------------------------------------------ the anchor

    @Test
    void pulledOutInAFallItHoldsThemThereUntilItIsPutAway() {
        player.teleport(6, TOP + 20, 0.5);
        run(0.4);
        double from = player.y;
        assertTrue(from < TOP + 19 && player.vy < -10);
        has(Kind.BREATH_ANCHOR);
        run(2);
        assertEquals(from, player.y, 0.6);
        assertEquals(Gifts.Way.HELD, player.gifts.way);
        assertEquals(0, player.vy);
        assertEquals("", hurts(), "a short fall hurts nobody");
        // Nothing moves them there: no blast, no wind, no water.
        double x = player.x;
        play.blown(player.x - 1, player.y, player.z, 4);
        player.vx += 20;
        run(1);
        assertEquals(x, player.x, 1e-3);
        has(null);
        run(0.3);
        assertTrue(player.y < from - 0.8);
    }

    /** So one gets down a cliff in steps; and who waits too long is hurt by stopping as by the ground. */
    @Test
    void aLongDropInStepsDoesNoHarmAndALongOneAtOnceDoes() {
        player.teleport(6, TOP + 60, 0.5);
        while (player.y > 4) {
            has(null);
            run(0.35);
            has(Kind.BREATH_ANCHOR);
            run(0.1);
        }
        assertEquals("", hurts());
        has(null);
        player.teleport(6, TOP + 60, 0.5);
        run(1.7);
        double fell = TOP + 60 - player.y;
        assertTrue(fell > 25 && fell < 60, "fell " + fell);
        has(Kind.BREATH_ANCHOR);
        run(0.1);
        assertTrue(!hurts().isEmpty() || play.down(), "stopped after " + fell + " blocks, and nothing hurts");
    }

    private String hurts() {
        StringBuilder out = new StringBuilder();
        for (Injuries.Part p : Injuries.Part.values()) {
            if (play.own.injuries.of(p) != Injuries.State.FINE) {
                out.append(p).append(' ');
            }
        }
        return out.toString();
    }

    @Test
    void withItOutTheyWalkAndNothingElseMovesThem() {
        has(Kind.BREATH_ANCHOR);
        player.teleport(-10, TOP, 0.5);
        run(0.3);
        assertTrue(player.onGround);
        double x = player.x;
        player.vx = 15;
        run(0.5);
        assertEquals(x, player.x, 0.3);
        input.forward = 1;
        run(1);
        assertTrue(player.x > x + 2, "their own feet still do");
        input.forward = 0;
        input.jump = true;
        run(0.1);
        input.jump = false;
        run(1);
        assertTrue(player.y > TOP + 0.9, "it catches them at the top of a leap");
        has(null);
        run(1);
        assertEquals(TOP, player.y, 0.01);
        has(Kind.BREATH_ANCHOR);
        input.forward = 1;
        run(6);
        input.forward = 0;
        assertTrue(player.x > -0.5 && player.y > TOP - 0.5, "over the edge there is nothing to walk on, and nowhere to fall: " + player.x + " " + player.y);
    }

    // ------------------------------------------------------------------ arrows

    private Shots.Shot shoots() {
        play.aiming.shoots(1);
        return play.aiming.shots.all().getLast();
    }

    @Test
    void theRightButtonTiesOneThingAfterTheOtherAndThenNothing() {
        has(Kind.BOW);
        play.own.bag.put(new Item(Kind.ARROW, 9, ""));
        play.own.bag.put(new Item(Kind.TORCH));
        play.own.hooks.add(new Item(Kind.QUICKTHORN));
        use();
        assertEquals(Kind.TORCH, play.arts.around.tied.on());
        use();
        assertEquals(Kind.QUICKTHORN, play.arts.around.tied.on());
        use();
        assertNull(play.arts.around.tied.on());
        assertEquals(1, play.own.hooks.size());
        use();
        has(Kind.KNIFE);
        run(0.1);
        assertNull(play.arts.around.tied.on(), "with the bow away it is just a torch again");
    }

    @Test
    void aTorchFliesAlongSlowerAndSetsFireToWhatBurns() {
        player.teleport(-1, TOP, 0.5);
        run(0.2);
        has(Kind.BOW);
        play.own.bag.put(new Item(Kind.ARROW, 9, ""));
        play.own.bag.put(new Item(Kind.TORCH));
        double plain = shoots().speed();
        use();
        Shots.Shot s = shoots();
        assertNotNull(s.tied);
        assertTrue(s.speed() < plain * 0.8);
        assertNull(play.arts.around.tied.on());
        assertTrue(play.own.all().stream().noneMatch(i -> i.kind() == Kind.TORCH));
        run(2.5);
        assertTrue(play.arts.fire.burns(), "planks burn");
        Loose torch = lying(Kind.TORCH);
        assertNotNull(torch);
        assertTrue(torch.x > WALL - 1, "it is in the wall where the arrow is: " + torch.x);
        assertEquals(2, play.lying.all().stream().filter(l -> l.item.kind() == Kind.ARROW).count());
    }

    private Loose lying(Kind k) {
        return play.lying.all().stream().filter(l -> l.item.kind() == k).findFirst().orElse(null);
    }

    @Test
    void aRopeHangsFromWhereItStuckAndDropsWhereItDidNot() {
        player.teleport(-1, TOP, 0.5);
        run(0.2);
        has(Kind.BOW);
        play.own.bag.put(new Item(Kind.ARROW, 9, ""));
        play.own.hooks.add(new Item(Kind.COIL));
        player.pitch = 30;
        use();
        shoots();
        run(2.5);
        Device rope = play.devices.stream().filter(d -> d.kind() == Kind.COIL).findFirst().orElse(null);
        assertNotNull(rope);
        assertTrue(rope.x > WALL - 2 && rope.x < WALL && rope.y > TOP + 2, rope.x + " " + rope.y);
        assertTrue(rope.y - rope.extent > 20, "it runs down: " + rope.extent);
        // At stone an arrow only clatters, and the rope lies there.
        play.own.hooks.add(new Item(Kind.COIL));
        player.pitch = -60;
        player.teleport(-8, TOP, 0.5);
        run(0.1);
        use();
        shoots();
        run(1.5);
        assertNotNull(lying(Kind.COIL));
    }

    @Test
    void aThornGrowsWhereItLands() {
        has(Kind.BOW);
        play.own.bag.put(new Item(Kind.ARROW, 9, ""));
        play.own.hooks.add(new Item(Kind.QUICKTHORN));
        player.teleport(-20, TOP, 0.5);
        player.pitch = -25;
        run(0.1);
        use();
        shoots();
        run(3);
        Loose l = lying(Kind.QUICKTHORN);
        assertNotNull(l);
        assertTrue(play.prey.pit.pace(l.x, l.y, l.z) < 1, "nothing gets through there quickly");
    }

    // ------------------------------------------------------------------ water that falls up

    @Test
    void whatLiesInTheWaterGoesUpAndComesDownBesideIt() {
        player.teleport(10, 0, 0.5);
        run(0.2);
        Item bucket = new Item(Kind.UPWARD_BUCKET);
        play.devices.add(new Device(bucket, 20.5, 0, 0.5, 0, air.age(), 14));
        Loose l = play.lying.drop(new Item(Kind.APPLE), 20.6, 0.1, 0.4, 0, 0, 0, 0, air.age());
        double top = 0;
        for (int i = 0; i < 60 * 8; i++) {
            run(TICK);
            top = Math.max(top, l.y);
        }
        assertTrue(top > 12, "it got up to " + top);
        assertTrue(Math.hypot(l.x - 20.5, l.z - 0.5) > 1, "and off to the side");
        assertEquals(0, l.y, 0.1);
        assertTrue(l.rests());
    }

    @Test
    void theBucketIsDrawnUpFromAbove() {
        player.teleport(10, 0, 0.5);
        run(0.2);
        Item bucket = new Item(Kind.UPWARD_BUCKET);
        play.devices.add(new Device(bucket, 11.5, 0, 0.5, 0, air.age(), 12));
        player.teleport(11.5, 9, 0.5);
        play.arts.around.draws(play.devices.getFirst());
        play.devices.remove(play.devices.getFirst());
        double had = air.age() + 6;
        java.util.function.BooleanSupplier has = () -> play.own.hand != null && play.own.hand.kind() == Kind.UPWARD_BUCKET || play.own.all().stream().anyMatch(i -> i.kind() == Kind.UPWARD_BUCKET);
        while (air.age() < had && !has.getAsBoolean()) {
            run(TICK);
        }
        assertTrue(has.getAsBoolean(), "it comes up to them");
    }

    // ------------------------------------------------------------------ the nail, without anybody on it

    @Test
    void aNailInSomebodyWhoIsNoLongerThereFalls() {
        play.devices.add(new Device(new Item(Kind.NAIL), -6, TOP + 1, 0.5, 0, air.age(), 1));
        play.devices.add(new Device(new Item(Kind.NAIL), -8, TOP + 5, 0.5, 0, air.age(), 0));
        run(2);
        assertNotNull(lying(Kind.NAIL));
        assertEquals(List.of(0.0), play.devices.stream().map(d -> d.extent).toList(), "the one that holds a rock stays");
        assertFalse(play.arts.around.pins.frees(play.devices.getFirst()));
    }
}
