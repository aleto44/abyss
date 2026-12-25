package com.example.abyss.play;

import com.example.abyss.entity.Player;
import com.example.abyss.entity.PlayerInput;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.render.SmallCubes;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** When the Rock-sight Lantern lights the rock and from where, and when the Early Map shows what of a place. */
class SeenThroughTest {

    private static final float TICK = 1 / 60f;

    private final World world = new World();
    private final WorldEdits edits = new WorldEdits();
    private final PlayerInput input = new PlayerInput();
    private final float[] out = new float[16];
    private Air air;
    private Player player;
    private Play play;

    @BeforeEach
    void make() {
        air = new Air(42);
        world.keepEdits(edits, air::age);
        Regrowth regrowth = new Regrowth(world, edits, (x, y, z) -> false, (x, y, z) -> { });
        Powers powers = new Powers(world, air, regrowth, (x, y, z) -> false, regrowth::changed);
        for (int cx = -2; cx <= 2; cx++) {
            for (int cz = -2; cz <= 2; cz++) {
                for (int cy = -2; cy <= 1; cy++) {
                    world.putChunk(Chunk.uniform(cx, cy, cz, cy < 0 ? VoxelType.STONE : VoxelType.AIR));
                }
            }
        }
        player = new Player(0.5, 0, 0.5);
        play = new Play(world, player, air, powers, 42);
        run(0.2);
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

    private void right() {
        play.use(true, true, player.x, player.y + Player.EYE_HEIGHT, player.z, 0.6f, -0.8f, 0, TICK);
        run(0.4);
    }

    // ------------------------------------------------------------------ the Rock-sight Lantern

    @Test
    void itBurnsInTheHandAndOnAHookAndNotWhenCovered() {
        assertEquals(0, play.glass(out, 1));
        play.own.hand = new Item(Kind.ROCKSIGHT_LANTERN);
        run(1);
        assertEquals(1, play.glass(out, 1));
        assertEquals(Rocksight.FAR, out[3], 0.01);
        assertEquals(player.x, out[0], 0.6);
        play.cover();
        run(1);
        assertEquals(0, play.glass(out, 1), "covered it does nothing");
        play.cover();
        play.own.hooks.add(play.own.hand);
        play.own.hand = null;
        run(1);
        assertEquals(1, play.glass(out, 1), "a hook at the belt is as good as a hand");
    }

    @Test
    void oneSetDownBurnsWhereItStands() {
        play.own.hand = new Item(Kind.ROCKSIGHT_LANTERN);
        run(2);
        assertTrue(play.own.knows(Kind.ROCKSIGHT_LANTERN), "whoever carries it a while has seen what it does");
        right();
        run(1);
        assertEquals(null, play.own.hand);
        assertEquals(1, play.glass(out, 1));
        player.teleport(9.5, 0, 0.5);
        run(0.1);
        assertEquals(1, play.glass(out, 1));
        assertTrue(out[0] < 3, "it stays where it was put, at " + out[0]);
    }

    // ------------------------------------------------------------------ the Early Map

    private void dig() {
        for (int x = 3; x < 6; x++) {
            for (int z = -1; z < 2; z++) {
                for (int y = -3; y < 0; y++) {
                    world.setBlock(x, y, z, VoxelType.AIR);
                    play.powers.changed(x, y, z);
                }
            }
        }
    }

    private int shown() {
        SmallCubes cubes = new SmallCubes();
        play.ahead(cubes, player.x, player.y + 1.6, player.z);
        return cubes.count();
    }

    private void waits() throws InterruptedException {
        for (int i = 0; i < 200 && shown() == 0; i++) {
            Thread.sleep(10);
            run(0.05);
        }
        run(2);
    }

    @Test
    void unrolledItShowsWhatWillCloseAndRolledUpNothing() throws InterruptedException {
        dig();
        int before = edits.size();
        play.own.hand = new Item(Kind.EARLY_MAP);
        run(0.2);
        assertEquals(0, shown());
        right();
        waits();
        assertTrue(shown() >= 27, "only " + shown());
        assertTrue(play.map.marks().stream().noneMatch(EarlyMap.Mark::goes), "only a hole that closes");
        assertTrue(play.own.knows(Kind.EARLY_MAP));
        assertEquals(before, edits.size(), "the place is as it was");
        right();
        assertEquals(0, shown());
        right();
        waits();
        play.own.hand = null;
        run(0.1);
        assertFalse(play.map.open(), "whoever puts it away has rolled it up");
        assertEquals(0, shown());
    }

    @Test
    void whatTheyPutThereIsCrossedOut() {
        for (int x = 3; x < 6; x++) {
            world.setBlock(x, 0, 0, VoxelType.WOOD);
            world.setBlock(x, -1, 0, VoxelType.GRASS);
        }
        play.own.hand = new Item(Kind.EARLY_MAP);
        play.unroll();
        assertTrue(play.map.marks().stream().anyMatch(EarlyMap.Mark::goes));
    }

    @Test
    void whereNothingWasChangedItSaysSo() {
        play.own.hand = new Item(Kind.EARLY_MAP);
        play.unroll();
        assertEquals(0, shown());
        assertTrue(play.note().contains("Nothing here"), play.note());
        run(2);
        assertFalse(play.own.knows(Kind.EARLY_MAP), "it hasn't shown them anything yet");
    }
}
