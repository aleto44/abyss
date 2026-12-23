package com.example.abyss.play;

import com.example.abyss.entity.Gifts;
import com.example.abyss.entity.Player;
import com.example.abyss.entity.PlayerInput;
import com.example.abyss.item.Device;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Numbers;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.edit.Regrowth;
import com.example.abyss.world.edit.WorldEdits;
import com.example.abyss.world.power.Powers;
import com.example.abyss.world.voxel.VoxelType;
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

class PlayTest {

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

    @Test
    void whatIsDroppedLiesThereAndCanBeTakenUpAgain() {
        play.give(new Item(Kind.JOINT_PICK));
        player.pitch = -30;
        play.drop();
        assertNull(play.own.hand);
        run(3);
        assertEquals(1, play.lying.all().size());
        var l = play.lying.all().iterator().next();
        assertEquals(TOP, l.y, 0.02, "it lies on the ground");
        look((float) Math.toDegrees(Math.atan2(l.z - player.z, l.x - player.x)),
                (float) Math.toDegrees(Math.atan2(l.y + 0.1 - player.y - Player.EYE_HEIGHT, Math.hypot(l.x - player.x, l.z - player.z))));
        assertNotNull(play.aim);
        assertTrue(play.aim.name().startsWith("?"), "nobody has told them what it is");
        play.interact();
        assertEquals(Kind.JOINT_PICK, play.own.hand.kind());
        assertTrue(play.lying.all().isEmpty());
    }

    @Test
    void whatFitsInTheirHandsAndTheBagIsAllTheyTake() {
        int crates = 0;
        while (play.room(new Item(Kind.CRATE))) {
            play.own.take(new Item(Kind.CRATE));
            crates++;
        }
        assertEquals(3, crates, "one in the hands, and two in the bag beside the lamp and the knife");
        assertTrue(play.own.bag.rows() == Numbers.BAG_HIGH);
    }

    /** Puts the pointer on a point of their own bag, so many slots into it. */
    private void point(double x, double y) {
        Spread.Panel p = play.spread.panels.stream().filter(Spread.Panel::own).findFirst().orElseThrow();
        at(p.u() + x, p.v() + y);
    }

    private void at(double u, double v) {
        play.point(u, v);
        look(player.yaw, player.pitch);
    }

    /** And on a place beside it. */
    private void on(Spread.Beside what, int nr) {
        Spread.Spot s = play.spread.spots.stream().filter(i -> i.own() && i.what() == what && i.nr() == nr).findFirst().orElseThrow();
        at(s.u() + 0.5, s.v() + 0.5);
    }

    private void click(boolean left, boolean shift) {
        play.mouse(left, true, true, shift);
        play.mouse(left, false, false, shift);
        look(player.yaw, player.pitch);
    }

    private void click() {
        click(true, false);
    }

    /** Presses the button here, and lets go of it there. */
    private void drag(Runnable to) {
        play.mouse(true, true, true, false);
        to.run();
        play.mouse(true, true, false, false);
        play.mouse(true, false, false, false);
    }

    @Test
    void theBagIsPackedWithTheMouse() {
        play.own.bag.empty();
        Item rope = new Item(Kind.ENDLESS_ROPE);
        Item pick = new Item(Kind.JOINT_PICK);
        play.own.bag.add(rope, 0, 0, false);
        play.own.bag.add(pick, 4, 0, false);
        player.yaw = 40;
        play.layOut();
        point(1.2, 0.7);
        assertEquals(Aim.What.SLOT, play.aim.what());
        click();
        assertEquals(rope, play.own.lifted);
        assertNull(play.own.hand, "it isn't in their hands for that");
        // Down in the corner: it is laid with its middle under the pointer, and no further out than the edge.
        point(7.9, 9.9);
        click();
        assertNull(play.own.lifted);
        assertEquals(6, play.own.bag.where(rope).x());
        assertEquals(8, play.own.bag.where(rope).y());
        // The pick lies down when it is turned, and the rope makes way for it.
        point(4.5, 2);
        click();
        play.turn();
        point(6, 8.5);
        click();
        assertEquals(rope, play.own.lifted);
        assertTrue(play.own.bag.where(pick).turned());
        // On a hook by hand, and by the right button.
        on(Spread.Beside.HOOK, 0);
        click();
        assertTrue(play.own.lifted == null && play.own.hooks.contains(rope));
        point(play.own.bag.where(pick).x() + 0.5, play.own.bag.where(pick).y() + 0.5);
        click(false, false);
        assertTrue(play.own.hooks.contains(pick) && play.own.bag.isEmpty());
        // Into the hands, and off the pointer again when it closes.
        on(Spread.Beside.HOOK, 1);
        click();
        on(Spread.Beside.HANDS, 0);
        click();
        assertEquals(pick, play.own.hand);
        on(Spread.Beside.HOOK, 0);
        click();
        play.layOut();
        assertFalse(play.isOpen());
        assertEquals(java.util.List.of(rope), play.own.hooks);
        assertEquals(40, player.yaw, "and all the while they look where they looked");
    }

    @Test
    void aThingIsDraggedToItsPlaceOrOutOfTheBag() {
        play.own.bag.empty();
        Item rope = new Item(Kind.ENDLESS_ROPE);
        play.own.bag.add(rope, 0, 0, false);
        play.layOut();
        point(1, 1);
        drag(() -> point(5, 5));
        assertEquals(4, play.own.bag.where(rope).x());
        assertEquals(4, play.own.bag.where(rope).y());
        point(5, 5);
        drag(() -> on(Spread.Beside.HEAD, 0));
        assertEquals(4, play.own.bag.where(rope).x(), "it isn't worn there: back it goes");
        point(5, 5);
        drag(() -> point(5, 13));
        assertTrue(play.own.lifted == null && play.own.bag.isEmpty());
        assertEquals(rope, play.lying.all().iterator().next().item);
    }

    @Test
    void stacksAreTakenApartAndPutTogether() {
        play.own.bag.empty();
        play.own.bag.add(new Item(Kind.ARROW, 9, Item.NOBODY), 0, 0, false);
        play.layOut();
        point(0.5, 1);
        click(false, false);
        assertEquals(5, play.own.lifted.count(), "half of it, and the odd one");
        point(3.5, 1);
        click(false, false);
        click(false, false);
        assertEquals(3, play.own.lifted.count(), "one at a time");
        assertEquals(2, play.own.bag.at(3, 0).item().count());
        point(0.5, 1);
        click();
        assertNull(play.own.lifted);
        assertEquals(7, play.own.bag.at(0, 0).item().count());
        play.drop();
        assertEquals(2, play.own.bag.count(Kind.ARROW));
        assertEquals("Arrow x7", play.lying.all().iterator().next().item.name(true));
    }

    @Test
    void theyWalkWithTheBagOpen() {
        play.layOut();
        input.forward = 1;
        double from = player.x;
        run(0.7);
        assertTrue(player.x > from + 2 && play.isOpen());
    }

    @Test
    void clothesGoOnWithTheRightButtonAndComeOffByHand() {
        play.own.bag.empty();
        play.own.bag.put(new Item(Kind.GREATCOAT));
        play.layOut();
        point(1, 1);
        click(false, false);
        assertEquals(Kind.GREATCOAT, play.own.clothed(Kind.Part.BODY).kind());
        on(Spread.Beside.BODY, 0);
        click();
        assertNull(play.own.clothed(Kind.Part.BODY));
        assertEquals(Kind.GREATCOAT, play.own.lifted.kind());
        point(1, 1);
        click();
        point(1, 1);
        click(true, true);
        assertEquals(Kind.GREATCOAT, play.own.clothed(Kind.Part.BODY).kind(), "with Shift too");
    }

    @Test
    void nobodyEats() {
        play.give(new Item(Kind.BREAD));
        play.own.health = 50;
        look(0, -60);
        use();
        run(1);
        assertEquals(50, play.own.health);
        assertNull(play.own.hand);
        assertEquals(Kind.BREAD, play.lying.all().iterator().next().item.kind(), "it is set down");
    }

    @Test
    void theWheelGoesThroughWhatTheyHaveAndBack() {
        var seen = new java.util.HashSet<Kind>();
        int has = play.own.all().size();
        for (int i = 0; i < 8; i++) {
            play.cycle(1);
            if (play.own.hand != null) {
                seen.add(play.own.hand.kind());
            }
            assertEquals(has, play.own.all().size());
        }
        assertTrue(seen.contains(Kind.LAMP) && seen.contains(Kind.KNIFE), seen.toString());
        assertFalse(seen.contains(Kind.COINS));
    }

    @Test
    void aRopeOverTheEdgeLetsThemDownAndUp() {
        player.teleport(-1.2, TOP, 0.5);
        play.give(new Item(Kind.ENDLESS_ROPE));
        look(0, -20);
        use();
        assertEquals(1, play.devices.size());
        Device rope = play.devices.getFirst();
        run(1);
        assertEquals(0, rope.extent, 0.01, "it hangs down to the ground below");
        input.forward = 1;
        run(0.6);
        input.forward = 0;
        run(0.5);
        assertEquals(Gifts.Way.CLIMB, player.gifts.way);
        assertTrue(player.y > TOP - 6, "they hold on: " + player.y);
        input.descend = true;
        run(2);
        input.descend = false;
        double down = player.y;
        assertTrue(down < TOP - 5, "down to " + down);
        input.jump = true;
        run(1);
        assertTrue(player.y > down + 2, "up again to " + player.y);
    }

    @Test
    void anAugmentTakesASlowHoldAndGrowsIn() {
        play.give(new Item(Kind.GLIDER_MEMBRANE));
        play.use(true, true, 0, 0, 0, 1, 0, 0, 1f);
        play.use(false, false, 0, 0, 0, 1, 0, 0, TICK);
        assertFalse(play.own.wears(Kind.GLIDER_MEMBRANE), "letting go stops it");
        for (int i = 0; i < 4; i++) {
            play.use(true, i == 0, 0, 0, 0, 1, 0, 0, 1f);
        }
        assertTrue(play.own.wears(Kind.GLIDER_MEMBRANE));
        assertNull(play.own.hand);
        assertTrue(play.own.knows(Kind.GLIDER_MEMBRANE));
        float first = play.own.growth(Kind.GLIDER_MEMBRANE, air.age());
        float later = play.own.growth(Kind.GLIDER_MEMBRANE, air.age() + 1e6);
        assertTrue(first < 0.35f && later == 1, first + " then " + later);
    }

    @Test
    void aGrownMembraneCarriesThemFurtherAndSlower() {
        double[] fell = new double[2];
        for (int k = 0; k < 2; k++) {
            player.teleport(2, TOP + 40, 0.5);
            player.vy = 0;
            if (k == 1) {
                play.own.putOn(Kind.GLIDER_MEMBRANE, air.age() - 1e6);
            }
            input.clear();
            input.forward = 1;
            run(0.4);
            input.jump = true;
            run(1.2);
            fell[k] = TOP + 40 - player.y;
        }
        assertTrue(fell[1] < fell[0] * 0.6, "fell " + fell[1] + " gliding, " + fell[0] + " without");
    }

    @Test
    void halfADoorLeadsToTheOther() {
        play.give(new Item(Kind.HALF_DOOR));
        player.teleport(-3.5, TOP, 0.5);
        look(180, -35);
        use();
        player.teleport(-20.5, TOP, 9.5);
        look(180, -35);
        use();
        assertNull(play.own.hand);
        assertEquals(2, play.devices.size());
        run(1.5);
        input.forward = 1;
        double from = player.x;
        for (int i = 0; i < 120 && Math.abs(player.x - from) < 5; i++) {
            run(TICK);
        }
        assertTrue(player.x > -10 && Math.abs(player.z - 0.5) < 2, "came out at " + player.x + " " + player.z);
    }

    @Test
    void theirThingsAndTheWorldsAreKeptApart() throws Exception {
        play.give(new Item(Kind.JOINT_PICK));
        play.own.learn(Kind.JOINT_PICK);
        play.own.putOn(Kind.FLOATER_SACS, 5);
        play.lying.drop(new Item(Kind.APPLE), -4, TOP, 1, 0, 0, 0, 0, 0);
        ByteArrayOutputStream world = new ByteArrayOutputStream();
        ByteArrayOutputStream own = new ByteArrayOutputStream();
        play.writeWorld(new DataOutputStream(world));
        play.writePlayer(new DataOutputStream(own));
        int had = play.own.all().size();
        make();
        play.readWorld(new DataInputStream(new ByteArrayInputStream(world.toByteArray())));
        play.readPlayer(new DataInputStream(new ByteArrayInputStream(own.toByteArray())));
        assertEquals(had, play.own.all().size());
        assertEquals(Kind.JOINT_PICK, play.own.hand.kind());
        assertTrue(play.own.knows(Kind.JOINT_PICK) && play.own.wears(Kind.FLOATER_SACS));
        assertEquals(1, play.lying.all().size());
    }

    @Test
    void aClickThatPutsSomethingAwayIsNotABlowAsWell() {
        play.layOut();
        run(1);
        play.mouse(true, true, true, false);
        play.layOut();
        run(0.2);
        play.press(true); // the button is still down
        assertTrue(play.swung > play.swing);
        play.press(false);
        play.press(true);
        assertEquals(0, play.swung);
    }

    @Test
    void rockIsHewnBlowByBlow() {
        play.give(new Item(Kind.PICK));
        player.pitch = -89;
        int bx = (int) Math.floor(player.x);
        for (int i = 0; i < 60 && world.getBlock(bx, TOP - 1, 0) != VoxelType.AIR.id(); i++) {
            play.strike();
            run(0.2);
            if (i == 1) {
                assertEquals(VoxelType.STONE.id(), world.getBlock(bx, TOP - 1, 0), "not at the first blow");
            }
        }
        assertEquals(VoxelType.AIR.id(), world.getBlock(bx, TOP - 1, 0));
    }
}
