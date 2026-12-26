package com.example.abyss.play;

import com.example.abyss.entity.Gifts;
import com.example.abyss.item.Device;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Numbers;
import com.example.abyss.life.Effort;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Tag;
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

/** A grapnel, with the buttons a player has: swung, thrown up, dragged to an edge, pulled at and climbed. */
@Tag("slow")
class GrapnelTest extends Floor {

    private static final int TALL = 8;

    /** Holds the right button for so long, looking up so far, and lets go. */
    private void holds(double seconds, float up) {
        player.pitch = up;
        for (int i = 0; i < seconds * 60; i++) {
            button(true, i == 0);
            run(TICK * 0.5);
        }
        button(false, false);
        run(TICK * 0.5);
    }

    private void button(boolean is, boolean just) {
        double yaw = Math.toRadians(player.yaw);
        double pitch = Math.toRadians(player.pitch);
        play.use(is, just, player.x, player.y + player.eyes(), player.z, (float) (Math.cos(pitch) * Math.cos(yaw)), (float) Math.sin(pitch), (float) (Math.cos(pitch) * Math.sin(yaw)), TICK);
    }

    private Device hung() {
        return play.devices.stream().filter(d -> d.kind() == Kind.GRAPNEL).findFirst().orElse(null);
    }

    private boolean lies() {
        return play.lying.all().stream().anyMatch(l -> l.item.kind() == Kind.GRAPNEL);
    }

    /** A ledge of something so far ahead of them, and one thrown up onto it that has come to rest. */
    private void up(VoxelType of) {
        box(4, -3, 0, 24, 3, TALL - 1, of);
        player.teleport(bx - 1.5, Y, bz + 0.5); // not right under it
        takes(new Item(Kind.GRAPNEL));
        holds(1.6, 66);
        assertTrue(until(1, () -> play.arts.grapnels.out()), "it is still in the hand");
        assertNull(play.own.hand);
        run(4.5);
    }

    /** Hauls until it holds or is back. */
    private void hauls(double seconds) {
        for (int i = 0; i < seconds * 60 && play.arts.grapnels.out() && !play.arts.grapnels.lodged(); i++) {
            button(true, i == 0);
            run(TICK * 0.5);
        }
        button(false, false);
        run(0.5);
    }

    @Test
    void itGoesRoundWhileTheButtonIsHeldAndFliesWhenItIsLetGo() {
        takes(new Item(Kind.GRAPNEL));
        player.pitch = 50;
        button(true, true);
        run(0.3);
        float slow = play.arts.grapnels.charge();
        assertTrue(slow > 0.1 && play.arts.effort.of(Effort.Does.TWIRLS) > 0.8, "the arm goes with it");
        assertNotNull(play.own.hand);
        run(0.6);
        assertTrue(play.arts.grapnels.charge() > slow + 0.2, "faster and faster");
        button(false, false);
        assertTrue(until(0.8, () -> play.arts.grapnels.out()), "off it goes, once it is on its way up");
        assertTrue(play.arts.effort.of(Effort.Does.LOBS) > 0 || play.arts.effort.since(Effort.Does.LOBS) >= 0);
        assertNull(play.own.hand);
        assertEquals(1, play.arts.out().size(), "it is saved while it is out there");
    }

    @Test
    void puttingItAwayInTheMiddleOfASwingKeepsIt() {
        takes(new Item(Kind.GRAPNEL));
        button(true, true);
        run(0.4);
        play.own.hand = null;
        run(0.2);
        assertFalse(play.arts.grapnels.out());
        assertEquals(0, play.arts.out().size(), "there are not two of them");
        assertFalse(lies());
    }

    @Test
    void onWoodItHoldsAndIsClimbedAndTakenUpAtTheTop() throws Exception {
        up(VoxelType.WOOD);
        assertNull(hung(), "it only lies up there");
        hauls(12);
        assertTrue(play.arts.grapnels.lodged(), "dragged to the edge, it catches");
        assertNull(hung(), "and they still have the rope");
        assertTrue(play.arts.drops());
        run(0.1);
        Device d = hung();
        assertNotNull(d, "dragged to the edge, it holds");
        assertEquals(Y + TALL, d.y, 0.3);
        assertTrue(play.arts.grapnels.settles(d), "the rope they let go of falls into place");
        run(1.5);
        assertFalse(play.arts.grapnels.settles(d), "and then it is seen hanging there");
        assertEquals(Y, d.extent, 1.01, "its rope comes down to the ground");

        var bytes = new ByteArrayOutputStream();
        play.writeWorld(new DataOutputStream(bytes));
        play.devices.clear();
        play.readWorld(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray())));
        d = hung();
        assertNotNull(d, "and it is there when the world is loaded again");

        player.teleport(d.x, Y + 1, d.z);
        input.jump = true;
        run(0.5);
        assertEquals(Gifts.Way.CLIMB, player.gifts.way);
        assertTrue(until(12, () -> player.onGround && player.y > Y + TALL - 0.1), "they climb it, and over the edge: " + (player.y - Y));
        input.jump = false;
        player.teleport(bx + 5.5, Y + TALL, bz + 0.5);
        double[] c = {d.x - player.x, d.y + 0.2 - player.y - player.eyes(), d.z - player.z};
        double n = Math.sqrt(c[0] * c[0] + c[1] * c[1] + c[2] * c[2]);
        play.look(player.x, player.y + player.eyes(), player.z, (float) (c[0] / n), (float) (c[1] / n), (float) (c[2] / n));
        assertNotNull(play.aim, "nothing at " + (d.x - bx) + " " + (d.y - Y) + " " + (d.z - bz) + " from " + (player.x - bx) + " " + (player.y - Y) + " " + (player.z - bz) + " " + play.devices.size() + " " + play.arts.grapnels.lodged() + play.arts.grapnels.out());
        assertEquals("take it up", play.aim.does());
        play.interact();
        assertNull(hung());
        assertTrue(play.own.all().stream().anyMatch(i -> i.kind() == Kind.GRAPNEL && i.marks() == 0));
    }

    @Test
    void earthTearsAndItComesBack() {
        up(VoxelType.DIRT);
        hauls(20);
        assertNull(hung(), "there is no holding in that");
        assertTrue(play.own.hand != null && play.own.hand.kind() == Kind.GRAPNEL, "and it is in their hand again");
    }

    @Test
    void onBareRockSomeHoldsArePoorAndAPullTells() {
        int held = 0;
        int slipped = 0;
        for (int k = 0; k < 14; k++) {
            play.lying.all().clear();
            play.devices.clear();
            box(4, -3, 0, 24, 3, TALL - 1, VoxelType.STONE);
            player.teleport(bx - 1.5, Y, bz - 2.4 + k * 0.37);
            player.yaw = 0;
            takes(new Item(Kind.GRAPNEL));
            holds(1.6, 66);
            run(4.5);
            hauls(20);
            for (int i = 0; i < 90 && play.arts.grapnels.lodged(); i++) {
                button(true, i == 0); // a good pull tells
                run(TICK * 0.5);
            }
            button(false, false);
            if (play.arts.grapnels.lodged()) {
                held++;
                play.arts.drops();
            } else {
                for (int i = 0; i < 20 * 60 && play.own.hand == null && !lies() && !play.arts.grapnels.lodged(); i++) {
                    button(true, i == 0); // it is home when it is hauled home
                    run(TICK * 0.5);
                }
                button(false, false);
                assertTrue(play.own.hand != null || lies() || play.arts.grapnels.lodged(), "it is somewhere: " + play.arts.grapnels.out());
                play.arts.drops();
                slipped++;
            }
            play.own.hand = null;
            run(0.1);
        }
        assertTrue(held >= 6 && slipped >= 1, held + " held and " + slipped + " slipped");
    }

    @Test
    void whoTrustsAPoorHoldComesDownWithIt() {
        box(4, -3, 0, 24, 3, TALL - 1, VoxelType.STONE);
        Device d = new Device(new Item(Kind.GRAPNEL).keeping(2), bx + 3.5, Y + TALL + 0.07, bz + 0.5, (float) Math.PI, 0.9, Y);
        play.devices.add(d);
        player.teleport(d.x, Y + 1, d.z);
        input.jump = true;
        run(0.8);
        assertNotNull(hung(), "for a moment it bears them");
        input.jump = false; // they stay where they are
        assertTrue(until(5, () -> hung() == null), "it never gave way");
        input.jump = false;
        run(3);
        assertEquals(Y, player.y, 0.1);
        assertTrue(lies());
    }

    @Test
    void shakenFromBelowItComesDownAndIntoTheHand() {
        box(4, -3, 0, 24, 3, TALL - 1, VoxelType.STONE);
        play.devices.add(new Device(new Item(Kind.GRAPNEL), bx + 3.5, Y + TALL + 0.07, bz + 0.5, (float) Math.PI, 0.9, Y));
        player.teleport(bx + 2.5, Y, bz + 0.5);
        run(0.2);
        play.look(player.x, player.y + player.eyes(), player.z, 0.6f, 0.8f, 0);
        assertNotNull(play.aim);
        assertEquals("shake it loose", play.aim.does());
        play.interact();
        assertNull(hung());
        assertTrue(until(8, () -> play.own.hand != null && play.own.hand.kind() == Kind.GRAPNEL), "it doesn't come back");
    }

    @Test
    void itFallsWithTheRockItHoldsInAndCutItIsShorter() {
        box(4, -3, 0, 24, 3, TALL - 1, VoxelType.STONE);
        Device d = new Device(new Item(Kind.GRAPNEL), bx + 3.5, Y + TALL + 0.07, bz + 0.5, (float) Math.PI, 0.9, Y);
        play.devices.add(d);
        run(0.5);
        assertNotNull(hung());
        play.cutRope(d, Y + 3);
        assertEquals(TALL - 3 + 0.9, Play.ropeLong(d.item), 1);
        assertEquals(Numbers.GRAPNEL_LONG, Play.ropeLong(new Item(Kind.GRAPNEL)));
        run(1);
        assertTrue(d.extent > Y + 1.9, "it is no longer than what is left");
        box(4, -3, TALL - 2, 6, 3, TALL - 1, VoxelType.AIR);
        run(0.6);
        assertNull(hung());
        assertTrue(lies());
    }

    private void click() {
        play.press(true);
        run(0.05);
        play.press(false);
    }

    private boolean inHand() {
        return play.own.hand != null && play.own.hand.kind() == Kind.GRAPNEL;
    }

    /** A roof on a house, and one thrown right over it. */
    private void overTheRoof() {
        for (int k = 0; k < 4; k++) {
            box(4 + k, -4, k, 11 - k, 4, k, VoxelType.THATCH);
        }
        player.teleport(bx - 1.5, Y, bz + 0.5);
        takes(new Item(Kind.GRAPNEL));
        holds(1.6, 42);
        assertTrue(until(1, () -> play.arts.grapnels.out()));
        run(4);
    }

    @Test
    void theLeftButtonHasItBackFromAnywhere() {
        overTheRoof();
        assertTrue(play.arts.art.all().stream().anyMatch(g -> g instanceof com.example.abyss.art.Grapnel), "it is out there");
        click();
        assertTrue(until(3, this::inHand), "over the roof and home");
        assertEquals(0, play.arts.out().size());

        holds(1.6, 60);
        assertTrue(until(1, () -> play.arts.grapnels.out()));
        run(0.3);
        click();
        assertTrue(until(3, this::inHand), "out of the air");
        play.own.hand = null;
        up(VoxelType.WOOD);
        hauls(12);
        assertTrue(play.arts.grapnels.lodged());
        click();
        assertTrue(until(3, this::inHand), "and out of what it holds in");
        assertNull(hung());
    }

    @Test
    void haulingNeverEndsWithItStuckOutThere() {
        overTheRoof();
        for (int i = 0; i < 25 * 60 && !inHand() && !play.arts.grapnels.lodged(); i++) {
            button(true, i == 0);
            run(TICK * 0.5);
        }
        assertTrue(inHand() || play.arts.grapnels.lodged(), "it is back, or it holds");
    }

    @Test
    void somethingElseInHandBringsItIntoTheBag() {
        up(VoxelType.WOOD);
        play.own.hand = new Item(Kind.SWORD);
        assertTrue(until(4, () -> !play.arts.grapnels.out()), "nobody runs about with that behind them");
        assertEquals(Kind.SWORD, play.own.hand.kind());
        assertTrue(play.own.all().stream().anyMatch(i -> i.kind() == Kind.GRAPNEL));
    }

    @Test
    void whoRunsOffFurtherThanTheRopeGoesHasItBack() {
        up(VoxelType.WOOD);
        hauls(12);
        assertTrue(play.arts.grapnels.lodged());
        player.yaw = 180;
        input.forward = 1;
        assertTrue(until(20, this::inHand), "it came after them");
        input.forward = 0;
    }

    /** A plank of wood high up with nothing under it, and a grapnel in it. */
    private Device beam(double long_) {
        box(4, -3, 13, 9, 3, 13, VoxelType.WOOD);
        Device d = new Device(new Item(Kind.GRAPNEL).keeping(3), bx + 3.5, Y + 14.07, bz + 0.5, (float) Math.PI, 0.9, Y + 14 - long_);
        play.devices.add(d);
        return d;
    }

    @Test
    void whoJumpsOntoAFreeRopeSwingsOnItAndClimbsMeanwhile() {
        Device d = beam(12);
        player.teleport(d.x - 0.5, Y + 5, d.z);
        player.onGround = false;
        player.vx = 7;
        assertTrue(until(0.5, () -> player.gifts.way == Gifts.Way.SWING), "they have it");
        assertNull(hung());
        double least = 0, most = 0, high = player.y;
        for (int i = 0; i < 240; i++) {
            // With it, as one does on a swing.
            input.forward = player.vx > 0 ? 1 : -1;
            run(TICK * 0.5);
            double far = Math.sqrt(Math.pow(player.x - player.gifts.lineX, 2) + Math.pow(player.y + 1.55 - player.gifts.lineY, 2) + Math.pow(player.z - player.gifts.lineZ, 2));
            assertTrue(far < player.gifts.lineLong + 0.4, "the rope holds them: " + far + " of " + player.gifts.lineLong);
            least = Math.min(least, player.x - d.x);
            most = Math.max(most, player.x - d.x);
            high = Math.max(high, player.y);
        }
        assertTrue(most > 2.5 && least < -2.5, "to and fro: " + least + " to " + most);
        assertTrue(high > Y + 5.4, "and up at the ends of it");
        double had = player.gifts.lineLong;
        input.jump = true;
        run(1);
        assertEquals(Gifts.Way.SWING, player.gifts.way);
        assertTrue(player.gifts.lineLong < had - 2, "up it goes meanwhile: " + had + " to " + player.gifts.lineLong);
        input.jump = false;
        input.forward = 0;
        run(0.3);
        // And off, with all the way they have on them.
        until(4, () -> Math.abs(player.vx) > 3);
        float fast = Math.abs(player.vx);
        click();
        run(0.1);
        assertTrue(Math.abs(player.vx) > 0.7 * fast, "they fly on: " + player.vx + " of " + fast);
        assertTrue(until(3, this::inHand));
    }

    @Test
    void withTheRopeInHandTheyClimbToTheTopAndOverIt() {
        up(VoxelType.WOOD);
        hauls(12);
        assertTrue(play.arts.grapnels.lodged());
        player.pitch = 0;
        input.jump = true;
        run(0.5);
        assertEquals(Gifts.Way.SWING, player.gifts.way);
        assertTrue(until(15, () -> player.onGround && player.y > Y + TALL - 0.1), "over the edge: " + (player.y - Y) + " " + player.gifts.way + " " + player.gifts.lineLong);
        input.jump = false;
        click();
        assertTrue(until(3, this::inHand));
    }

    @Test
    void aSwingOnAPoorHoldEndsOnTheGround() {
        Device d = beam(12);
        d.item = d.item.keeping(2);
        player.teleport(d.x, Y + 4, d.z);
        player.onGround = false;
        assertTrue(until(0.5, () -> player.gifts.way == Gifts.Way.SWING));
        assertTrue(until(6, () -> !play.arts.grapnels.lodged()), "it never gave way");
        assertTrue(until(4, () -> player.onGround));
        assertFalse(player.gifts.line);
    }
}
