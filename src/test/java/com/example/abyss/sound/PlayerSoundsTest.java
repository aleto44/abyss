package com.example.abyss.sound;

import com.example.abyss.entity.Player;
import com.example.abyss.entity.PlayerInput;
import com.example.abyss.world.World;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PlayerSoundsTest {

    private static final float DT = 1f / 60;
    private final List<Sound> heard = new ArrayList<>();
    private final PlayerSounds sounds = new PlayerSounds((s, x, y, z, loud, pitch) -> {
        assertTrue(loud > 0 && loud <= 1.5f && pitch > 0.8f && pitch < 1.2f);
        heard.add(s);
    });

    private static World floor(VoxelType type) {
        World world = new World();
        for (int cx = -2; cx <= 2; cx++) {
            for (int cy = -1; cy <= 6; cy++) {
                for (int cz = -2; cz <= 2; cz++) {
                    world.putChunk(Chunk.uniform(cx, cy, cz, VoxelType.AIR));
                }
            }
        }
        for (int x = -60; x < 60; x++) {
            for (int z = -20; z < 20; z++) {
                world.setBlock(x, 0, z, type);
            }
        }
        return world;
    }

    private void run(World world, Player p, PlayerInput in, int ticks) {
        for (int i = 0; i < ticks; i++) {
            p.tick(world, in, DT);
            sounds.tick(world, p, DT);
        }
    }

    @Test
    void walkingSoundsAsOftenAsFeetComeDownAndOfTheGround() {
        for (Object[] c : new Object[][]{{VoxelType.STONE, Sound.STEP_STONE}, {VoxelType.GRASS, Sound.STEP_EARTH}, {VoxelType.PLANK, Sound.STEP_WOOD}}) {
            World world = floor((VoxelType) c[0]);
            Player p = new Player(-50, 1, 0.5);
            PlayerInput in = new PlayerInput();
            run(world, p, in, 30);
            heard.clear();
            in.forward = 1;
            double from = p.x;
            run(world, p, in, 300);
            double walked = Math.abs(p.x - from);
            assertTrue(walked > 10);
            assertTrue(heard.stream().allMatch(s -> s == c[1]), heard::toString);
            // A foot comes down for every so many blocks; the first and last strides are shorter.
            assertTrue(heard.size() > walked / 3 && heard.size() < walked * 2, heard.size() + " steps in " + walked);
        }
    }

    @Test
    void crouchingIsQuieterAndARollIsNot() {
        World world = floor(VoxelType.STONE);
        float[] loudest = new float[1];
        PlayerSounds ears = new PlayerSounds((s, x, y, z, loud, pitch) -> loudest[0] = Math.max(loudest[0], loud));
        float[] by = new float[3];
        for (int how = 0; how < 3; how++) {
            Player p = new Player(-50, 1, 0.5);
            PlayerInput in = new PlayerInput();
            in.descend = how == 1;
            for (int i = 0; i < 200; i++) {
                in.forward = i < 30 ? 0 : 1;
                in.roll = how == 2 && i == 60;
                p.tick(world, in, DT);
                loudest[0] = i < 30 ? 0 : loudest[0];
                ears.tick(world, p, DT);
            }
            by[how] = loudest[0];
        }
        assertTrue(by[1] < by[0] * 0.35f, by[1] + " of " + by[0]);
        assertTrue(by[2] >= by[0], by[2] + " of " + by[0]);
    }

    @Test
    void landingsAreToldByTheirSpeed() {
        assertEquals(Sound.LAND_SOFT, landing(1.5));
        assertEquals(Sound.LAND, landing(8));
        assertEquals(Sound.LAND_HARD, landing(60));
    }

    private Sound landing(double from) {
        World world = floor(VoxelType.STONE);
        Player p = new Player(0.5, 1 + from, 0.5);
        run(world, p, new PlayerInput(), 1);
        heard.clear();
        float rush = 0;
        for (int i = 0; i < 400 && !p.onGround; i++) {
            run(world, p, new PlayerInput(), 1);
            rush = Math.max(rush, sounds.rush());
        }
        assertTrue(p.onGround);
        assertEquals(from > 20, rush > 0.3f, "the air rushes by in a long fall: " + rush);
        run(world, p, new PlayerInput(), 5);
        assertEquals(0, sounds.rush());
        assertEquals(1, heard.stream().filter(s -> s.name().startsWith("LAND")).count());
        return heard.getFirst();
    }

    @Test
    void standingStillAndFlyingMakeNone() {
        World world = floor(VoxelType.STONE);
        Player p = new Player(0.5, 1, 0.5);
        run(world, p, new PlayerInput(), 60);
        heard.clear();
        run(world, p, new PlayerInput(), 120);
        assertEquals(List.of(), heard);
        p.flying = true;
        PlayerInput in = new PlayerInput();
        in.forward = 1;
        run(world, p, in, 60);
        assertEquals(List.of(), heard);
    }

    @Test
    void divingInSplashesAndSwimmingStrokes() {
        World world = floor(VoxelType.STONE);
        for (int x = -20; x < 20; x++) {
            for (int z = -15; z < 15; z++) {
                for (int y = 1; y < 12; y++) {
                    world.setBlock(x, y, z, VoxelType.WATER);
                }
            }
        }
        Player p = new Player(0.5, 24, 0.5);
        run(world, p, new PlayerInput(), 120);
        assertTrue(heard.contains(Sound.SPLASH), heard::toString);
        heard.clear();
        PlayerInput in = new PlayerInput();
        in.forward = 1;
        run(world, p, in, 180);
        assertTrue(heard.contains(Sound.SWIM), heard::toString);
    }

    @Test
    void whatEveryBlockSoundsLike() {
        for (VoxelType t : VoxelType.values()) {
            if (t.isSolid() && t != VoxelType.FINE) {
                assertNotNull(Ground.of(t), t.name());
            }
        }
    }
}
