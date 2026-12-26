package com.example.abyss.play;

import com.example.abyss.entity.Gifts;
import com.example.abyss.entity.Player;
import com.example.abyss.entity.PlayerInput;
import com.example.abyss.item.Device;
import com.example.abyss.item.Injuries;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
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
    void aRoomThatIsClosedSaysSoOnceAndGlowsForAsLongAsItIsClosed() {
        play.own.pouch.put(com.example.abyss.item.Stuff.WOOD, 20);
        click(com.example.abyss.build.Work.Sort.SHELF, 0, -40);
        assertEquals(1, play.works.all().size(), play.said());
        play.pouch();
        run(1.5);
        assertTrue(play.homes().rooms().isEmpty(), "there are no walls yet");
        for (int x = -8; x <= 0; x++) {
            for (int z = -4; z <= 4; z++) {
                for (int y = TOP; y < TOP + 5; y++) {
                    if (x == -8 || x == 0 || z == -4 || z == 4 || y == TOP + 4) {
                        world.setBlock(x, y, z, VoxelType.STONE);
                    }
                }
            }
        }
        while (!play.own.injuries.any()) {
            play.own.injuries.harm(Injuries.Part.BODY, 1);
        }
        run(1);
        assertTrue(play.said().contains("Closed all round"), play.said());
        assertTrue(play.restful());
        Homes.Room r = play.homes().rooms().getFirst();
        assertEquals(7 * 7, r.floor.length);
        run(9);
        assertEquals(1, play.homes().rooms().getFirst().glow, 0.01);
        assertFalse(play.said().contains("Closed"), "it is only said once");
        assertTrue(play.mends(), "what is hurt gets well there");
        world.setBlock(0, TOP + 1, 0, VoxelType.AIR);
        run(4);
        assertEquals(0, play.homes().rooms().getFirst().glow, 0.01, "it is open");
        world.setBlock(0, TOP + 1, 0, VoxelType.STONE);
        run(4);
        assertEquals(1, play.homes().rooms().getFirst().glow, 0.01);
        assertFalse(play.said().contains("Closed"), play.said());
        assertTrue(play.homes().rooms().getFirst().lit > Homes.CLOSES, "it isn't new");
    }

    @Test
    void theBookFillsWithWhatTheyMeet() throws Exception {
        run(1);
        assertTrue(play.book.empty(), "nobody has met anything yet");
        play.own.hand = new Item(Kind.JOINT_PICK);
        run(1);
        assertTrue(play.book.artifacts().isEmpty(), "it is still a question mark");
        play.own.learn(Kind.JOINT_PICK);
        run(1);
        assertEquals(java.util.List.of(Kind.JOINT_PICK), play.book.artifacts());
        play.own.hand = new Item(Kind.LAMP);
        run(1);
        assertEquals(java.util.List.of(Kind.LAMP), play.book.tools());
        assertTrue(play.book.layers().isEmpty());
        // Down a hole in the first layer, too deep to live.
        for (int cy = -3; cy <= -1; cy++) {
            world.putChunk(Chunk.uniform(1, cy, 0, cy == -3 ? VoxelType.STONE : VoxelType.AIR));
        }
        player.teleport(40, -3, 8);
        for (int i = 0; i < 300 && !play.down(); i++) {
            run(1 / 60.0);
        }
        assertTrue(play.book.layers().contains(com.example.abyss.world.gen.Layer.THE_EDGE));
        assertEquals(java.util.List.of(com.example.abyss.item.Hint.EDGE_FALLS), play.book.hints(com.example.abyss.world.gen.Layer.THE_EDGE));
    }

    @Test
    void theBookIsPutAwayWhenTheyDieOrOpenTheirBag() {
        play.read();
        assertTrue(play.isOpen());
        play.layOut();
        assertFalse(play.reading.open());
        assertTrue(play.isOpen(), "that is the bag now");
        play.read();
        assertTrue(play.reading.open());
        assertNull(play.spread);
        play.body.die("Something.");
        assertFalse(play.isOpen());
        play.read();
        assertFalse(play.isOpen(), "the dead don't read");
        assertTrue(play.book.empty());
    }

    @Test
    void anOldSaveFillsTheBookFromWhatTheyKnow() {
        play.own.learn(Kind.HEARTWOOD);
        play.own.been(-40);
        play.rememberBook();
        assertEquals(java.util.List.of(Kind.HEARTWOOD), play.book.artifacts());
        assertEquals(java.util.Set.of(com.example.abyss.world.gen.Layer.THE_EDGE), play.book.layers());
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

    private void drop(double blocks) {
        player.teleport(-4.5, TOP + blocks, 0.5);
        run(Math.sqrt(blocks / 10) + 0.8);
    }

    @Test
    void aFallHurtsAndWhoIsHurtIsSlower() {
        drop(3.5);
        assertFalse(play.own.injuries.any());
        drop(12);
        assertTrue(play.own.injuries.legs(Injuries.State.BROKEN) == 1 && play.own.injuries.legs(Injuries.State.HURT) == 2, "both legs, one broken");
        assertTrue(player.gifts.pace < 0.7f && player.gifts.leap == 0 && !player.gifts.runs);
        input.jump = true;
        double most = 0;
        for (int i = 0; i < 20; i++) {
            run(0.03);
            most = Math.max(most, player.y);
        }
        input.jump = false;
        assertEquals(TOP, most, 0.01, "nobody jumps on a broken leg");
        play.give(new Item(Kind.DRESSING));
        look(0, 40);
        use();
        assertNull(play.own.hand, "it is used up");
        assertTrue(play.own.injuries.legs(Injuries.State.BROKEN) == 0 && player.gifts.pace > 0);
        run(0.1);
        assertTrue(player.gifts.leap > 0.5f);
        play.give(new Item(Kind.DRESSING));
        look(0, 40);
        run(1.2);
        use();
        assertEquals(Kind.DRESSING, play.own.hand.kind(), "nothing is broken, so nothing is wasted");
    }

    @Test
    void whoFliesIsNotHurt() {
        player.flying = true;
        drop(1);
        player.vy = -60;
        run(2);
        player.flying = false;
        assertFalse(play.own.injuries.any() || play.down());
    }

    @Test
    void aBrokenArmHoldsNothingBigAndDoesNotClimb() {
        play.give(new Item(Kind.CRATE));
        play.own.injuries.harm(Injuries.Part.RIGHT_ARM, 2);
        run(0.4);
        assertNull(play.own.hand);
        assertEquals(1, play.lying.all().size(), "it fell");
        assertEquals(0, player.gifts.climb);
        play.give(new Item(Kind.KNIFE));
        run(0.4);
        assertEquals(Kind.KNIFE, play.own.hand.kind(), "the other arm holds that");
    }

    @Test
    void whoDiesLeavesTheirBodyWithAllTheyHad() throws java.io.IOException {
        play.give(new Item(Kind.JOINT_PICK));
        play.own.hooks.add(new Item(Kind.COIL));
        play.own.putOn(Kind.HEARTWOOD, -1e6);
        play.own.learn(Kind.NAIL);
        int had = play.own.all().size();
        int coins = play.own.bag.coins();
        drop(45);
        assertTrue(play.down());
        assertEquals(1, play.fallen.size());
        var body = play.fallen.getFirst();
        assertTrue(play.own.all().isEmpty() && play.own.bag.coins() == 0);
        assertEquals(coins, body.bag.coins());
        assertTrue(play.own.wears(Kind.HEARTWOOD) && play.own.knows(Kind.NAIL), "what grew into them and what they know they keep");
        assertEquals(TOP, body.y, 0.02, "it lies on the ground");
        // It is kept, and they are still dead when they come back.
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        play.writeFallen(new DataOutputStream(bytes));
        make();
        play.readFallen(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray())));
        assertTrue(play.down());
        var again = play.fallen.getFirst();
        assertTrue(again.hand.kind() == Kind.JOINT_PICK && again.hooks.getFirst().kind() == Kind.COIL && again.grown.containsKey(Kind.HEARTWOOD));
        // Alive again and back at it, they take it all.
        make();
        play.own.bag.empty();
        play.own.hooks.clear();
        play.own.hand = null;
        play.fallen.add(again);
        player.teleport(again.x + 1.6, TOP, again.z);
        run(0.3);
        double lx = again.x - Math.cos(again.yaw) * 0.6;
        double lz = again.z - Math.sin(again.yaw) * 0.6;
        look((float) Math.toDegrees(Math.atan2(lz - player.z, lx - player.x)), (float) Math.toDegrees(Math.atan2(again.y + 0.2 - player.y - Player.EYE_HEIGHT, Math.hypot(lx - player.x, lz - player.z))));
        assertEquals(Aim.What.FALLEN, play.aim.what());
        play.interact();
        assertTrue(play.overBody());
        play.takeAll();
        assertEquals(had, play.own.all().size());
        assertEquals(coins, play.own.bag.coins());
        assertEquals(Kind.JOINT_PICK, play.own.hand.kind());
        assertTrue(again.all().isEmpty());
    }

    @Test
    void underWaterTheAirRunsOutUnlessTheyHaveGills() {
        for (int cx = -2; cx <= 2; cx++) {
            for (int cz = -2; cz <= 2; cz++) {
                for (int cy = 1; cy <= 3; cy++) {
                    world.putChunk(Chunk.uniform(cx, cy, cz, VoxelType.WATER));
                }
            }
        }
        player.teleport(-4.5, TOP + 1, 0.5);
        input.descend = true;
        run(Numbers.AIR * 0.6);
        assertTrue(play.body.drowning > 0.5f && !play.down());
        play.own.putOn(Kind.BRINE_GILLS, -1e6);
        run(Numbers.AIR_BACK);
        assertEquals(0, play.body.drowning, 0.01);
        play.own.shed();
        run(Numbers.AIR + 1);
        assertTrue(play.down());
        assertEquals("You drowned.", play.fallen.getFirst().how);
    }

    /** Somebody wet and out in the wind, with walls about them or without. */
    private void inTheWind(boolean walls) {
        for (int x = -8; x <= 0 && walls; x++) {
            for (int z = -4; z <= 4; z++) {
                for (int y = TOP; y < TOP + 5; y++) {
                    if (x == -8 || x == 0 || z == -4 || z == 4 || y == TOP + 4) {
                        world.setBlock(x, y, z, VoxelType.STONE);
                    }
                }
            }
        }
        for (int i = 0; i < 6; i++) { // they stay wet for as long as this takes
            play.chills(play.cold(), 1);
            run(10);
        }
    }

    @Test
    void whoIsWetGetsColdInTheWindAndSlowerButNeverDies() {
        air.day.hold(0, false); // no sun to dry in
        inTheWind(false);
        float cold = play.cold();
        assertTrue(cold > 0.03f, "wet in the wind: " + cold);
        assertFalse(play.own.injuries.any());
        play.chills(1, 1);
        run(1);
        assertTrue(player.gifts.pace < 0.75f, "slower: " + player.gifts.pace);
        assertTrue(player.gifts.climb < 0.75f);
        for (int i = 0; i < 20; i++) {
            play.chills(1, 1);
            run(5);
        }
        assertFalse(play.down(), "cold alone kills nobody");
        assertFalse(play.own.injuries.any());
    }

    /** Somebody on a ledge of rock deep below, in air or in cloud. */
    private void ledge(int y, VoxelType about) {
        int at = Math.floorDiv(y, 32);
        for (int cx = -2; cx <= 1; cx++) {
            for (int cz = -2; cz <= 1; cz++) {
                for (int cy = at - 1; cy <= at + 1; cy++) {
                    world.putChunk(Chunk.uniform(cx, cy, cz, cy < at ? VoxelType.STONE : about));
                }
            }
        }
        player.teleport(-4.5, at * 32, 0.5);
    }

    @Test
    void theCloudFloorIsColdInsideItsDeckAndTheThroatOnlyAtNightAsItBreathesIn() {
        ledge(-4362, VoxelType.CLOUD);
        run(Numbers.COLD_COMES * 1.5);
        assertTrue(play.cold() > 0.7f, "in the deck: " + play.cold());
        assertTrue(play.body.feels().stream().anyMatch(w -> w.contains("freezing")), play.body.feels().toString());
        assertTrue(play.wet() > 0, "fog leaves one damp");
        ledge(-4362, VoxelType.AIR);
        run(Numbers.COLD_GOES * 1.5);
        assertTrue(play.cold() < 0.2f, "it isn't the depth, but the cloud: " + play.cold());

        ledge(-3200, VoxelType.AIR);
        play.chills(0, 0);
        float in = 0;
        for (float t = 0; t < 600; t++) {
            in = com.example.abyss.world.air.Breath.flow(t) < com.example.abyss.world.air.Breath.flow(in) ? t : in;
        }
        for (double hour : new double[]{0, 13}) {
            air.day.hold(hour, false);
            air.setTime(in);
            play.chills(0, 0);
            run(2);
            assertEquals(hour == 0, play.cold() > 0, "cold at " + air.hour());
        }
        ledge(-11000, VoxelType.CLOUD);
        play.chills(0, 1);
        run(5);
        assertEquals(0, play.cold(), "never from the Drain down");
    }

    @Test
    void wallsKeepTheWindOffAndDryOnesDontFreeze() {
        air.day.hold(0, false);
        run(60);
        assertEquals(0, play.cold(), "dry, the wind does nothing");
        inTheWind(true);
        assertEquals(0, play.cold(), "no wind gets in there");
    }

    @Test
    void aFireATorchAndAnEmberHeartWarmAndWarmthDries() {
        air.day.hold(0, false);
        play.chills(1, 1);
        run(15);
        float cold = play.cold();
        float wet = play.wet();
        assertTrue(cold < 1 && wet < 1, "out of the cold it goes by itself");
        play.chills(1, 1);
        play.give(new Item(Kind.TORCH));
        run(15);
        assertTrue(play.wet() < wet, "a torch dries a little");
        assertTrue(play.cold() < cold, "and warms: " + play.cold() + " against " + cold);
        play.own.hand = null;
        play.own.putOn(Kind.EMBER_HEART, -1e6);
        play.chills(1, 1);
        run(15);
        assertTrue(play.cold() < cold);
        inTheWind(false);
        play.chills(0, 1);
        run(20);
        assertEquals(0, play.cold(), "whoever carries an ember isn't cold");
    }

    @Test
    void aGreatcoatKeepsMostOfTheColdOffAndLessOfItWhenItIsSoaked() {
        ledge(-4362, VoxelType.CLOUD);
        play.give(new Item(Kind.GREATCOAT));
        assertTrue(play.own.dress(play.own.hand));
        run(Numbers.COLD_COMES * 1.5);
        float dry = play.cold();
        assertTrue(dry < 0.45f, "in a coat in the deck: " + dry);
        for (int i = 0; i < 12; i++) {
            play.chills(play.cold(), 1);
            run(10);
        }
        assertTrue(play.cold() > dry + 0.1f, "soaked: " + play.cold());
    }

    @Test
    void coldLegsAreSlowToGetGoingButStopAsEver() {
        float[] gone = new float[2];
        for (int i = 0; i < 2; i++) {
            player.teleport(-30.5, TOP, 0.5);
            run(0.5);
            play.chills(i, 0);
            run(0.1);
            input.forward = 1;
            run(0.1);
            gone[i] = player.vx / player.gifts.pace;
            run(1);
            input.forward = 0;
            run(0.25);
            assertTrue(Math.abs(player.vx) < 0.2f, "they don't slide on: " + player.vx);
        }
        assertTrue(gone[1] < 0.6f * gone[0], gone[1] + " against " + gone[0]);
    }

    @Test
    void waterWetsAndTeethThatChatterAreHeard() {
        assertEquals(0, play.wet());
        world.setBlock(-5, TOP, 0, VoxelType.WATER);
        world.setBlock(-5, TOP + 1, 0, VoxelType.WATER);
        run(4);
        assertTrue(play.wet() > 0.9f, "wet through: " + play.wet());
        List<com.example.abyss.sound.Sound> heard = new ArrayList<>();
        play.ears = (s, x, y, z, loud, pitch) -> heard.add(s);
        for (int i = 0; i < 20; i++) {
            play.chills(1, 0);
            run(1);
        }
        assertTrue(heard.contains(com.example.abyss.sound.Sound.TEETH), heard.toString());
    }

    @Test
    void mendingThreadMakesTheWorstPartWholeWithinAMinuteAndIsGone() {
        play.give(new Item(Kind.MENDING_THREAD));
        use();
        assertNotNull(play.own.hand, "nothing is hurt: it stays on the spool");
        play.own.injuries.harm(Injuries.Part.HEAD, 1);
        play.own.injuries.harm(Injuries.Part.LEFT_ARM, 2);
        run(1.2);
        use();
        assertNull(play.own.hand);
        assertTrue(play.own.knows(Kind.MENDING_THREAD));
        run(Numbers.THREAD_SEWS * 0.6);
        assertTrue(play.own.injuries.of(Injuries.Part.LEFT_ARM) == Injuries.State.HURT, "half sewn");
        run(Numbers.THREAD_SEWS * 0.4 + 1);
        assertEquals(Injuries.State.FINE, play.own.injuries.of(Injuries.Part.LEFT_ARM));
        assertEquals(Injuries.State.HURT, play.own.injuries.of(Injuries.Part.HEAD), "one spool, one part");
    }

    @Test
    void mendingHandsMendWhileTheyAreHeldStillAndBonesOnlyOnceTheyHaveGrownIn() {
        double day = 86400;
        play.own.putOn(Kind.MENDING_HANDS, air.age());
        run(1);
        play.own.injuries.harm(Injuries.Part.LEFT_LEG, 2);
        lays(20);
        assertEquals(Injuries.State.BROKEN, play.own.injuries.of(Injuries.Part.LEFT_LEG));
        assertTrue(play.mender.lies == 0, "they can't do that yet");
        play.own.injuries.clear();
        play.own.injuries.harm(Injuries.Part.LEFT_LEG, 1);
        run(Numbers.HANDS_HEAL);
        assertEquals(Injuries.State.HURT, play.own.injuries.of(Injuries.Part.LEFT_LEG), "not by itself");
        lays(Numbers.HANDS_HEAL);
        assertEquals(Injuries.State.HURT, play.own.injuries.of(Injuries.Part.LEFT_LEG), "it takes twice as long on oneself");
        input.forward = 1;
        lays(1);
        assertTrue(play.mender.lies == 0, "nobody mends on the move");
        input.forward = 0;
        player.teleport(-4.5, TOP, 0.5);
        run(1);
        lays(Numbers.HANDS_HEAL * 1.2);
        assertEquals(Injuries.State.FINE, play.own.injuries.of(Injuries.Part.LEFT_LEG));
        play.own.shed();
        play.own.putOn(Kind.MENDING_HANDS, -100 * day);
        play.own.injuries.harm(Injuries.Part.BODY, 2);
        lays(Numbers.HANDS_HEAL * 2 + 2);
        assertEquals(Injuries.State.HURT, play.own.injuries.of(Injuries.Part.BODY), "grown in, they mend bones");
    }

    /** They hold the key for so long. */
    private void lays(double seconds) {
        for (int i = 0; i < seconds * 10; i++) {
            play.holds();
            run(0.1);
        }
    }

    @Test
    void aSplintIsMadeOutOfWoodAndFibre() {
        play.own.pouch.spend(new int[]{play.own.pouch.of(com.example.abyss.item.Stuff.WOOD), 0, play.own.pouch.of(com.example.abyss.item.Stuff.FIBRE), 0});
        play.makesSplint();
        assertTrue(play.own.all().stream().noneMatch(i -> i.kind() == Kind.DRESSING), "out of nothing");
        play.own.pouch.back(Numbers.SPLINT);
        play.makesSplint();
        assertEquals(1, play.own.all().stream().filter(i -> i.kind() == Kind.DRESSING).count());
        assertEquals(0, play.own.pouch.of(com.example.abyss.item.Stuff.WOOD));
        // Or right onto what is broken, in the bag.
        play.own.pouch.back(Numbers.SPLINT);
        play.own.injuries.harm(Injuries.Part.RIGHT_LEG, 2);
        play.layOut();
        on(Spread.Beside.PART, Injuries.Part.RIGHT_LEG.ordinal());
        click(false, false);
        assertEquals(Injuries.State.HURT, play.own.injuries.of(Injuries.Part.RIGHT_LEG), play.said());
        assertTrue(play.own.injuries.bound(Injuries.Part.RIGHT_LEG));
        assertEquals(0, play.own.pouch.of(com.example.abyss.item.Stuff.FIBRE));
    }

    @Test
    void lavaBurnsAndAnEmberHeartBearsBeingNearIt() {
        for (int x = -9; x < -5; x++) {
            for (int z = -2; z < 3; z++) {
                world.setBlock(x, TOP - 1, z, VoxelType.LAVA);
            }
        }
        run(4);
        float hot = play.body.heat;
        assertTrue(hot > 0.05f && !play.down());
        play.body.heat = 0;
        play.own.putOn(Kind.EMBER_HEART, -1e6);
        run(4);
        assertEquals(0, play.body.heat);
        play.own.shed();
        player.teleport(-7, TOP - 1, 0.5);
        run(3);
        assertTrue(play.down(), "nobody stands in it");
    }

    @Test
    void nobodyEats() {
        play.give(new Item(Kind.BREAD));
        play.own.injuries.harm(Injuries.Part.BODY, 1);
        look(0, -60);
        use();
        run(1);
        assertEquals(Injuries.State.HURT, play.own.injuries.of(Injuries.Part.BODY));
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

    /** The one thing set up in the world of a kind. */
    private Device up(Kind k) {
        return play.devices.stream().filter(d -> d.kind() == k).findFirst().orElse(null);
    }

    @Test
    void aRopeNeedsAPegAndAPegNeedsAHammer() throws Exception {
        player.teleport(-1.5, TOP, 0.5);
        run(0.2);
        play.give(new Item(Kind.COIL));
        look(0, -60);
        use();
        assertEquals(Kind.COIL, play.own.hand.kind(), "nothing holds it on bare rock");
        play.own.hand = new Item(Kind.PEG).times(5);
        use();
        assertNull(up(Kind.PEG), "not without a hammer");
        play.own.hooks.add(new Item(Kind.HAMMER));
        use();
        Device peg = up(Kind.PEG);
        assertNotNull(peg);
        assertEquals(TOP, peg.y, 0.05, "in the ground they look at");
        assertEquals(4, play.own.hand.count());
        run(1);
        play.own.hand = new Item(Kind.COIL);
        look(0, -60);
        assertEquals("pull it out", play.aim.does());
        use();
        Device rope = up(Kind.COIL);
        assertNotNull(rope, "tied to the peg, over the edge beside it");
        assertNull(play.own.hand);
        assertTrue(rope.x > 0 && rope.x < 1.6);
        run(1);
        assertEquals(0, rope.extent, 1.01, "as far down as there is room");

        // They climb down it.
        player.teleport(rope.x, TOP - 3, rope.z);
        player.vy = 0;
        run(0.5);
        assertEquals(Gifts.Way.CLIMB, player.gifts.way);

        // It is there when the world is loaded again.
        var bytes = new ByteArrayOutputStream();
        play.writeWorld(new DataOutputStream(bytes));
        Play again = new Play(world, player, air, new Powers(world, air, new Regrowth(world, new WorldEdits(), (x, y, z) -> false, (x, y, z) -> { }), (x, y, z) -> false, (x, y, z) -> { }), 42);
        again.readWorld(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray())));
        assertEquals(2, again.devices.size());
        assertNotNull(again.on(again.devices.stream().filter(d -> d.kind() == Kind.PEG).findFirst().orElseThrow()));

        // First the rope comes off the peg, then the peg out of the rock.
        player.teleport(-1.5, TOP, 0.5);
        look(0, -60);
        assertEquals("untie the rope", play.aim.does());
        play.interact();
        assertNull(up(Kind.COIL));
        assertTrue(play.own.all().stream().anyMatch(i -> i.kind() == Kind.COIL));
        look(0, -60);
        play.interact();
        assertNull(up(Kind.PEG));
    }

    @Test
    void aRopeIsAsLongAsItIsAndFallsWithItsPeg() {
        for (int cy = -2; cy < 0; cy++) {
            for (int cz = -2; cz <= 2; cz++) {
                for (int cx = 0; cx <= 2; cx++) {
                    world.putChunk(Chunk.uniform(cx, cy, cz, VoxelType.AIR));
                }
            }
        }
        player.teleport(-1.5, TOP, 0.5);
        run(0.2);
        play.own.hooks.add(new Item(Kind.HAMMER));
        play.own.hand = new Item(Kind.PEG);
        look(0, -60);
        use();
        run(1);
        play.own.hand = new Item(Kind.COIL);
        look(0, -60);
        use();
        run(2);
        Device rope = up(Kind.COIL);
        assertEquals(TOP - Numbers.ROPE_LONG + rope.since, rope.extent, 1.01);
        Device peg = up(Kind.PEG);
        world.setBlock((int) Math.floor(peg.x), TOP - 1, (int) Math.floor(peg.z), VoxelType.AIR);
        run(0.6);
        assertTrue(play.devices.isEmpty(), "nothing holds them");
        assertEquals(2, play.lying.all().size());
    }

    @Test
    void aLanternLightsInTheHandOnAHookAndOnTheGroundButNotInTheBag() {
        assertEquals(List.of(), burning(), "it is in the bag");
        Item lamp = play.own.bag.items().stream().filter(i -> i.kind() == Kind.LAMP).findFirst().orElseThrow();
        play.own.lose(lamp);
        play.own.hooks.add(lamp);
        assertEquals(List.of((float) Numbers.lights(Kind.LAMP)), burning());
        play.own.hooks.clear();
        play.give(lamp);
        play.drop();
        assertEquals(1, burning().size());
        play.dies();
        assertEquals(1, burning().size(), "and still when they are dead");
    }

    /** How far each light reaches that is there now. */
    private List<Float> burning() {
        com.example.abyss.light.Lights lights = new com.example.abyss.light.Lights(world, null, null);
        lights.begin();
        play.lights(lights, 1);
        lights.begin(); // asked about, there are those of the frame before
        List<Float> out = new ArrayList<>();
        lights.around(player.x, player.y, player.z, 100, (x, y, z, far, strong, by) -> out.add(far));
        return out;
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

    /** They fall so far onto the floor there, and stay where they are. */
    private void drops(double far) {
        play.own.injuries.clear();
        player.teleport(-4.5, TOP + far, 0.5);
        player.vx = player.vy = player.vz = 0;
        input.clear();
        for (int i = 0; i < 300 && (i < 5 || !player.onGround); i++) {
            run(TICK);
        }
    }

    @Test
    void theFurtherTheyFallTheFurtherDownItThrowsThemAndTheLongerTheyAreGettingUp() {
        float lowest = 0;
        int longest = 0;
        for (double far : new double[]{8, 12.5, 20, 30}) {
            drops(far);
            assertTrue(play.body.crash.on() && !play.down(), "a fall of " + far);
            float low = 0;
            int t = 0;
            for (; play.body.crash.on(); t++) {
                low = Math.max(low, play.body.crash.low(1));
                assertTrue(player.gifts.pace >= 0, "slower, and never held");
                run(TICK);
            }
            assertTrue(low > lowest && t > longest + 20, far + " blocks: " + low + " down for " + t + " ticks, after " + lowest + " and " + longest);
            lowest = low;
            longest = t;
        }
        drops(3);
        assertFalse(play.body.crash.on(), "a jump is nothing");
    }

    @Test
    void whoWantsToBeOffIsUpSooner() {
        int[] took = new int[2];
        for (int k = 0; k < 2; k++) {
            drops(20);
            input.forward = k;
            while (play.body.crash.on()) {
                run(TICK);
                took[k]++;
            }
        }
        assertTrue(took[1] < took[0] * 0.8, took[1] + " ticks after " + took[0]);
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
        run(0.05);
        assertTrue(play.blade.swing().on());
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

    // ------------------------------------------------------------------ a base to come back to

    private void click(com.example.abyss.build.Work.Sort sort, float yaw, float pitch) {
        if (!play.builds()) {
            play.pouch();
        }
        if (play.building.sort() != sort) {
            play.builds(sort);
        }
        look(yaw, pitch);
        use();
    }

    @Test
    void aRelicWakesThemOnceItHasTheirBloodAndHasTakenRoot() throws java.io.IOException {
        play.give(new Item(Kind.BLOOD_RELIC));
        look(0, -35);
        use();
        assertNull(play.own.hand);
        assertEquals(1, play.devices.size());
        run(0.2);
        look(0, -35);
        assertTrue(play.places().isEmpty());
        play.interact(); // their blood
        assertTrue(play.devices.getFirst().item.knows(Play.ME));
        assertTrue(play.places().isEmpty(), "not rooted yet");
        double begun = air.age();
        for (int i = 0; i < 1300 && air.age() - begun < Numbers.ROOTS + 1; i++) {
            air.tick(1);
        }
        assertEquals(1, play.places().size());
        Condition.Place p = play.places().getFirst();
        assertTrue(Math.hypot(p.x() - play.devices.getFirst().x, p.z() - play.devices.getFirst().z) > 0.6, "beside it, not in it");
        // It is known after it is saved, and has to root again once it is taken up.
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        play.devices.getFirst().write(new java.io.DataOutputStream(out));
        assertTrue(Device.read(new java.io.DataInputStream(new java.io.ByteArrayInputStream(out.toByteArray()))).item.knows(Play.ME));
        look(0, -35);
        play.interact();
        assertTrue(play.devices.isEmpty());
        assertTrue(play.own.all().stream().anyMatch(i -> i.kind() == Kind.BLOOD_RELIC && i.knows(Play.ME)));
        assertTrue(play.places().isEmpty());
    }

    @Test
    void goodsGoIntoThePouchAndNoFurtherThanItHolds() {
        int had = play.own.pouch.of(com.example.abyss.item.Stuff.METAL);
        play.give(new Item(Kind.BARS));
        use();
        assertEquals(had + com.example.abyss.item.Stuff.in(Kind.BARS), play.own.pouch.of(com.example.abyss.item.Stuff.METAL));
        assertNull(play.own.hand);
        play.own.pouch.put(com.example.abyss.item.Stuff.METAL, 999);
        play.give(new Item(Kind.BARS));
        use();
        assertNotNull(play.own.hand, "full");
    }

    @Test
    void aLadderIsClimbed() {
        // From the low ground up the wall they stand on.
        player.teleport(1.2, 0, 0.5);
        run(0.5);
        for (com.example.abyss.item.Stuff s : com.example.abyss.item.Stuff.values()) {
            play.own.pouch.put(s, 999);
        }
        click(com.example.abyss.build.Work.Sort.LADDER, 180, -40);
        look(180, 80);
        use();
        assertEquals(1, play.works.all().size(), play.said());
        play.pouch();
        double top = play.works.all().iterator().next().by;
        player.teleport(0.65, 0, 0.5);
        assertTrue(top > 5);
        player.yaw = 180;
        input.jump = true;
        run(top / 3.0 + 2);
        input.jump = false;
        assertTrue(player.y > top - 2.5, player.y + " of " + top);
    }

    @Test
    void whatIsPutOnAShelfStaysWhatItIs() {
        play.own.pouch.put(com.example.abyss.item.Stuff.WOOD, 20);
        click(com.example.abyss.build.Work.Sort.SHELF, 0, -40);
        assertEquals(1, play.works.all().size(), play.said());
        play.pouch();
        play.give(new Item(Kind.JOINT_PICK));
        look(0, -30);
        play.interact();
        assertNull(play.own.hand);
        look(0, -30);
        play.interact();
        assertEquals(Kind.JOINT_PICK, play.own.hand.kind());
    }
}
