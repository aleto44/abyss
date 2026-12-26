package com.example.abyss.play;

import com.example.abyss.entity.Gifts;
import com.example.abyss.item.Device;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Up a rope and over the edge at its top: with their hands on that, and not on a rope that isn't there. */
@Tag("slow")
class OverTheEdgeTest extends Floor {

    private static final int TALL = 6;

    private Device rope(Kind k) {
        box(4, -3, 0, 14, 3, TALL - 1, VoxelType.STONE);
        Device d = new Device(new Item(k), bx + 3.5, Y + TALL, bz + 0.5, (float) Math.PI, 1, Y);
        play.devices.add(d);
        if (k == Kind.COIL) {
            play.devices.add(new Device(new Item(Kind.PEG), d.x + 1, d.y, d.z, 0, 0, 1));
        }
        player.teleport(d.x, Y, d.z);
        return d;
    }

    /** Climbs with nothing but Space until they stand, and says how high their middle ever was over the end of the rope while they hung on it. */
    private double climbs(Device d) {
        double most = -99;
        boolean over = false;
        input.jump = true;
        for (int i = 0; i < 60 * 8 && !(over && player.onGround); i++) {
            run(TICK * 0.5);
            most = player.gifts.way == Gifts.Way.CLIMB ? Math.max(most, player.y + 1.75 - d.y) : most;
            over |= player.gifts.way == Gifts.Way.OVER;
        }
        input.jump = false;
        assertTrue(over, "they never got to the edge of " + d.kind() + ": " + (player.y - Y) + " " + player.gifts.way + " " + (player.x - bx) + " " + play.devices.size());
        return most;
    }

    @Test
    void theyPullThemselvesUpOverTheEdgeWhateverTheRope() {
        for (Kind k : new Kind[]{Kind.ENDLESS_ROPE, Kind.COIL, Kind.GRAPNEL}) {
            play.devices.clear();
            Device d = rope(k);
            double most = climbs(d);
            assertTrue(most < 0.2, k + ": their hands were " + most + " over the end of the rope");
            assertEquals(Y + TALL, player.y, 0.05, k + ": they stand up there");
            assertTrue(player.x > bx + 4.1, k + ": on it, not beside it");
            run(0.5);
            assertEquals(Y + TALL, player.y, 0.05, k + ": and stay there");
        }
    }

    @Test
    void downLetsThemOffTheEdgeAgain() {
        rope(Kind.COIL);
        input.jump = true;
        assertTrue(until(6, () -> player.gifts.way == Gifts.Way.OVER && player.over() > 0.3));
        input.jump = false;
        input.descend = true;
        run(0.5);
        assertEquals(Gifts.Way.CLIMB, player.gifts.way);
        assertTrue(player.y < Y + TALL - 1);
        input.descend = false;
    }

    @Test
    void aLowRoofOverTheEdgeKeepsThemOnTheRope() {
        Device d = rope(Kind.COIL);
        box(4, -3, TALL + 1, 14, 3, TALL + 1, VoxelType.STONE);
        input.jump = true;
        run(4);
        input.jump = false;
        assertFalse(player.gifts.way == Gifts.Way.OVER);
        assertTrue(player.y + 1.75 < d.y + 0.35, "with nothing to climb on");
    }
}
