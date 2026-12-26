package com.example.abyss.world.power;

import com.badlogic.gdx.utils.IntMap;
import com.badlogic.gdx.utils.LongMap;
import com.example.abyss.engine.jobs.JobSystem;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.chunk.ChunkPos;
import com.example.abyss.world.edit.Regrowth;
import com.example.abyss.world.edit.SaveFile;
import com.example.abyss.world.edit.WorldEdits;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Rubble blasted off the Throat's wall, in the real terrain, with only the blocks near the blast loaded. */
@Tag("slow")
class FallingRubbleTest {

    private static final long SEED = 42;
    private static final float TICK = 1 / 60f;
    private static final int HEIGHT = -3000;

    private final ProceduralGenerator generator = new ProceduralGenerator(SEED);
    private JobSystem jobs;
    private World world;
    private WorldEdits edits;
    private Air air;
    private Powers powers;
    private int wall;

    @BeforeEach
    void start() {
        jobs = new JobSystem(2);
        make(new WorldEdits());
        wall = 0;
        while (!VoxelType.isSolid(at(wall, HEIGHT, 0))) {
            wall++;
        }
        for (int cx = (wall >> 5) - 2; cx <= (wall >> 5) + 1; cx++) {
            for (int cy = (HEIGHT >> 5) - 2; cy <= (HEIGHT >> 5) + 1; cy++) {
                for (int cz = -2; cz <= 1; cz++) {
                    world.putChunk(chunk(cx, cy, cz));
                }
            }
        }
    }

    @AfterEach
    void stop() {
        jobs.shutdown();
    }

    private void make(WorldEdits kept) {
        edits = kept;
        world = new World();
        air = new Air(SEED);
        world.keepEdits(edits, air::age);
        Regrowth regrowth = new Regrowth(world, edits, (x, y, z) -> false, (x, y, z) -> { });
        powers = new Powers(world, air, regrowth, (x, y, z) -> false, regrowth::changed);
        powers.setFar(new FarBlocks(world, edits, jobs, () -> new ProceduralGenerator(SEED)));
    }

    private Chunk chunk(int cx, int cy, int cz) {
        VoxelData data = generator.generateChunk(cx, cy, cz);
        return Chunk.fromBlocks(cx, cy, cz, data.getBlocks(), data.fine().finish(data.getBlocks()));
    }

    private int at(int x, int y, int z) {
        return chunk(x >> 5, y >> 5, z >> 5).get(x & 31, y & 31, z & 31);
    }

    /** What is there now, by the generator and the edits. */
    private int now(int x, int y, int z) {
        WorldEdits.Edit e = edits.get(x, y, z);
        return e != null ? e.now : at(x, y, z);
    }

    /** Runs for some seconds of play, no faster than the workers make blocks. */
    private void run(float seconds) throws InterruptedException {
        for (int i = 0; i < seconds * 60; i++) {
            air.tick(TICK);
            powers.tick(TICK);
            if (!powers.debris().beyond().isEmpty() && i % 4 == 0) {
                Thread.sleep(1);
            }
        }
    }

    /** Waits until nothing is in the air, however long the workers take on a busy machine. */
    private void finish() throws InterruptedException {
        long until = System.nanoTime() + 120_000_000_000L;
        while (!powers.falling().isEmpty() && System.nanoTime() < until) {
            run(1);
        }
        assertEquals(List.of(), powers.falling());
    }

    /** Counts the blocks put down below the Throat, and checks that each lies on something. */
    private int landedBelow() {
        int landed = 0;
        for (int cy = Layer.BOTTOM >> 5; cy <= Layer.CLOUD_FLOOR.getYStart() >> 5; cy++) {
            for (int cx = -40; cx <= 40; cx++) {
                for (int cz = -40; cz <= 40; cz++) {
                    IntMap<WorldEdits.Edit> in = edits.in(ChunkPos.pack(cx, cy, cz));
                    if (in == null) {
                        continue;
                    }
                    for (IntMap.Entry<WorldEdits.Edit> e : new IntMap.Entries<WorldEdits.Edit>(in)) {
                        int x = cx * 32 + (e.key & 31);
                        int y = cy * 32 + (e.key >> 10);
                        int z = cz * 32 + (e.key >> 5 & 31);
                        int below = now(x, y - 1, z);
                        assertTrue(VoxelType.isSolid(below) || below == VoxelType.FINE.id(),
                                "nothing under the rubble at " + x + ", " + y + ", " + z);
                        landed++;
                    }
                }
            }
        }
        return landed;
    }

    @Test
    void itComesToRestFarBelow() throws Exception {
        powers.blast(wall, HEIGHT, 0, Powers.BLAST_RADIUS);
        run(6);
        int falling = powers.debris().beyond().size();
        assertTrue(falling > 10, "falling " + falling);
        finish();
        // On the Cloud Floor, on what grows in the Hollow, or through it on the bed of the sea.
        int landed = landedBelow();
        assertTrue(landed > 10, "landed " + landed);
    }

    @Test
    void itGoesOnFallingAfterSavingAndLoading(@TempDir Path dir) throws Exception {
        powers.blast(wall, HEIGHT, 0, Powers.BLAST_RADIUS);
        run(6);
        List<SaveFile.Falling> falling = powers.falling();
        int before = edits.size();
        Path file = dir.resolve("w.abyss");
        SaveFile.write(file, SaveFile.encode(new SaveFile.State(SEED, air.age(), air.time(), 0, 0, 0, 0, 0, false),
                edits, new LongMap<>(), List.of(), falling));
        SaveFile.Loaded back = SaveFile.read(file);
        make(back.edits());
        air.setAge(back.state().age());
        air.setTime(back.state().clock());
        powers.restore(back.falling());
        finish();
        assertEquals(before + falling.size(), edits.size(), "every piece is a block somewhere");
        assertTrue(landedBelow() > 10);
    }

    /** It sinks and lies on the bottom, near the player and far from them, instead of bouncing there until its time is up. */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void itComesToRestInLava(boolean near) throws Exception {
        int x = 76;
        int bed = -12887;
        int z = -24;
        assertEquals(VoxelType.LAVA.id(), at(x, bed, z));
        assertTrue(VoxelType.isSolid(at(x, bed - 1, z)));
        if (near) {
            for (int cx = (x >> 5) - 1; cx <= (x >> 5) + 1; cx++) {
                for (int cy = (bed >> 5) - 1; cy <= (bed >> 5) + 1; cy++) {
                    for (int cz = (z >> 5) - 1; cz <= (z >> 5) + 1; cz++) {
                        world.putChunk(chunk(cx, cy, cz));
                    }
                }
            }
        }
        double y = bed + 4.5;
        powers.restore(List.of(new SaveFile.Falling(VoxelType.STONE, x + 0.5, y, z + 0.5, 0, 0, 0, x + 0.5, y, z + 0.5, 10, 1, 1, 0, 3, 0)));
        for (int i = 0; i < 60 && !powers.falling().isEmpty(); i++) {
            run(1);
            Thread.sleep(near ? 0 : 50); // for the workers
        }
        assertEquals(List.of(), powers.falling(), "still bouncing after a minute");
        assertEquals(1, edits.size());
        assertEquals(1, landedBelow());
    }

    /** Where nobody is, too: a slab on the bed of the lava, and the rubble on top of it. */
    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3})
    void itComesToRestOnASlabFarAway(int quarters) throws Exception {
        int x = 76;
        int bed = -12887;
        int z = -24;
        byte[] slab = new byte[FineBlocks.CUBES];
        Arrays.fill(slab, 0, quarters * FineBlocks.N * FineBlocks.N, VoxelType.BASALT.id());
        edits.record(x, bed, z, VoxelType.LAVA.id(), VoxelType.FINE.id(), slab, WorldEdits.BY_HAND, 0);
        double y = bed + 4.5;
        powers.restore(List.of(new SaveFile.Falling(VoxelType.STONE, x + 0.5, y, z + 0.5, 0, 0, 0, x + 0.5, y, z + 0.5, 10, 1, 1, 0, 3, 0)));
        for (int i = 0; i < 60 && !powers.falling().isEmpty(); i++) {
            run(1);
            Thread.sleep(50); // for the workers
        }
        assertEquals(List.of(), powers.falling(), "still moving after a minute");
        assertEquals(VoxelType.RUBBLE.id(), now(x, bed + 1, z));
        assertEquals(2, edits.size(), "the slab and the rubble");
    }

    @Test
    void someoneBelowMeetsItInTheLoadedWorld() throws Exception {
        powers.blast(wall, HEIGHT, 0, Powers.BLAST_RADIUS);
        run(6);
        SaveFile.Falling one = powers.falling().getFirst();
        int cx = (int) Math.floor(one.x()) >> 5;
        int cz = (int) Math.floor(one.z()) >> 5;
        int cy = ((int) Math.floor(one.y()) >> 5) - 6;
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                for (int y = -3; y <= 0; y++) {
                    world.putChunk(chunk(cx + x, cy + y, cz + z));
                }
            }
        }
        boolean met = false;
        for (int i = 0; i < 100 && !met; i++) {
            run(0.1f);
            met = powers.debris().pieces().stream().anyMatch(p -> p.kind == Debris.Kind.RUBBLE && p.y < (cy + 1) * 32);
        }
        assertTrue(met, "none came by");
        finish();
    }
}
