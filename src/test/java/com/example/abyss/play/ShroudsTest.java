package com.example.abyss.play;

import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Remains;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import com.example.abyss.entity.Player;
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
import java.io.IOException;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

/** The forest growing over somebody who died in it, on a floor of stone, and getting at what they had. */
class ShroudsTest {

    private int row = -30;
    private int top = row * Chunk.SIZE;
    private static final double DAY = 1200;

    private World world;
    private WorldEdits edits;
    private Air air;
    private Regrowth regrowth;
    private Player player;
    private Play play;

    @BeforeEach
    void make() {
        there(-30);
    }

    private void there(int row) {
        this.row = row;
        top = row * Chunk.SIZE;
        world = new World();
        edits = new WorldEdits();
        air = new Air(7);
        world.keepEdits(edits, air::age);
        for (int cx = -2; cx <= 1; cx++) {
            for (int cz = -2; cz <= 1; cz++) {
                for (int cy = -2; cy <= 1; cy++) {
                    world.putChunk(Chunk.uniform(cx, row + cy, cz, cy < 0 ? VoxelType.STONE : VoxelType.AIR));
                }
            }
        }
        regrowth = new Regrowth(world, edits, (x, y, z) -> play.occupies(x, y, z), (x, y, z) -> { });
        begins();
    }

    private void begins() {
        player = new Player(8.5, top, 0.5);
        Powers powers = new Powers(world, air, regrowth, (x, y, z) -> false, (x, y, z) -> {
            regrowth.changed(x, y, z);
            play.changed(x, y, z);
        });
        play = new Play(world, player, air, powers, 7);
    }

    private Remains dies() {
        play.lays(0.5, top, 0.5, (float) Math.PI / 2, 0);
        Remains r = play.fallen.getFirst();
        ticks(60);
        assertTrue(r.lain());
        return r;
    }

    private void ticks(int n) {
        for (int i = 0; i < n; i++) {
            play.tick(1 / 60f);
        }
    }

    private void toDay(double day) {
        while (air.age() < day * DAY) {
            air.setAge(Math.min(day * DAY, air.age() + 60));
            ticks(1);
            regrowth.update(air.age());
        }
        ticks(31);
    }

    private int over() {
        int n = 0;
        for (int z = -1; z <= 1; z++) {
            n += world.getBlock(0, top, z) == VoxelType.AIR.id() ? 0 : 1;
        }
        return n;
    }

    @Test
    void itCreepsOverThemFirstAndTheGroundClosesLater() {
        Remains r = dies();
        assertFalse(play.shrouds.holds(Shrouds.of(r)));
        toDay(2.4);
        assertTrue(play.shrouds.holds(Shrouds.of(r)));
        assertEquals(0, over(), "there is no ground over them yet");
        toDay(20);
        assertEquals(3, over());
        assertEquals(VoxelType.AIR.id(), world.getBlock(0, top + 1, 0), "a mound, no more");
        assertEquals(VoxelType.AIR.id(), world.getBlock(4, top, 0), "nor does it go on from there");
        assertEquals(top, r.y, 0.02, "they lie where they lay");
        assertEquals(2, r.all().size(), "and nothing is lost");
    }

    @Test
    void theGroundClosesOverThemInTheThroatToo() {
        there(-97);
        Remains r = dies();
        toDay(90);
        assertEquals(3, over(), "the wind doesn't take it away again");
        assertEquals(2, r.all().size());
    }

    @Test
    void whatHoldsThemIsTornOffAndGrowsAgain() {
        Remains r = dies();
        toDay(3);
        int pulls = 0;
        while (play.torn(Shrouds.of(r))) {
            ticks(40);
            assertTrue(++pulls < 9);
        }
        assertEquals(3, pulls, "with bare hands");
        toDay(5.5);
        assertTrue(play.shrouds.holds(Shrouds.of(r)));
        play.own.hand = new Item(Kind.KNIFE);
        pulls = 0;
        while (play.torn(Shrouds.of(r))) {
            ticks(40);
            assertTrue(++pulls < 9);
        }
        assertEquals(2, pulls, "with a knife");
    }

    @Test
    void theyAreDugOutAndStayThere() {
        Remains r = dies();
        toDay(20);
        for (int z = -1; z <= 1; z++) {
            world.setBlock(0, top, z, VoxelType.AIR);
            regrowth.changed(0, top, z);
            play.changed(0, top, z);
        }
        ticks(60);
        assertEquals(top, r.y, 0.02);
        assertFalse(play.shrouds.holds(Shrouds.of(r)), "what was dug away took the rest along");
        assertEquals(0, over());
        toDay(45);
        assertEquals(3, over(), "left there, they are buried again");
    }

    @Test
    void whoIsBuriedWhenTheGroundGoesFallsOnlyOnceTheyAreFree() {
        Remains r = dies();
        toDay(20);
        world.setBlock(0, top - 1, 0, VoxelType.AIR);
        play.changed(0, top - 1, 0);
        ticks(60);
        assertEquals(top, r.y, 0.02, "what grew round them holds them");
        world.setBlock(0, top, 0, VoxelType.AIR);
        play.changed(0, top, 0);
        ticks(120);
        assertEquals(top - 1, r.y, 0.05);
    }

    @Test
    void sinceWhenItGrowsIsKept() throws IOException {
        Remains r = dies();
        toDay(3);
        play.torn(Shrouds.of(r));
        ticks(40);
        double grows = r.grows;
        assertTrue(grows > r.since);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        play.writeFallen(new DataOutputStream(bytes));
        begins();
        play.readFallen(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray())));
        assertEquals(grows, play.fallen.getFirst().grows);
        // One from before anything grew over them.
        begins();
        play.readFallen(new DataInputStream(new ByteArrayInputStream(Arrays.copyOf(bytes.toByteArray(), bytes.size() - 8))));
        assertEquals(play.fallen.getFirst().since, play.fallen.getFirst().grows);
    }

    @Test
    void nothingGrowsWhereNothingGrows() {
        assertNull(play.powers.covers(0, -12500, 0), "in the Source");
        assertEquals(Regrowth.Cover.Way.CRUST, play.powers.covers(0, -9000, 0).way());
        assertEquals(Regrowth.Cover.Way.SHARDS, play.powers.covers(0, -11700, 0).way());
    }
}
