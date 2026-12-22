package com.example.abyss.world.stream;

import com.example.abyss.engine.jobs.JobSystem;
import com.example.abyss.world.World;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.mesh.ChunkMeshData;
import org.junit.jupiter.api.parallel.Isolated;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Chunks for somebody moving fast: the way ahead first, and nothing lost by changing course. */
@Isolated("goes by real time")
class FastTravelTest {

    private static final int RADIUS_H = 5;
    private static final int RADIUS_V = 3;

    private final World world = new World();
    private final JobSystem jobs = new JobSystem(2);
    private final ChunkStreamer streamer = new ChunkStreamer(world, jobs, new ChunkMeshSink() {
        @Override
        public void acceptMesh(long pos, ChunkMeshData mesh) {
        }

        @Override
        public void removeMesh(long pos) {
        }
    }, () -> new ProceduralGenerator(42L), RADIUS_H, RADIUS_V);

    @AfterEach
    void stop() {
        jobs.shutdown();
    }

    @Test
    void theWayAheadLoadsBeforeWhatIsBehind() throws InterruptedException {
        // At x = 4000, over the sea, flying along +x.
        for (int i = 0; i < 20_000 && world.getChunk(125 + 4, 18, 0) == null; i++) {
            streamer.update(4000, 600, 10, 500, 0, 0);
            Thread.sleep(1);
        }
        int behind = 0;
        int ahead = 0;
        for (int d = 2; d <= 4; d++) {
            for (int side = -2; side <= 2; side++) {
                ahead += world.getChunk(125 + d, 18, side) != null ? 1 : 0;
                behind += world.getChunk(125 - d, 18, side) != null ? 1 : 0;
            }
        }
        assertTrue(ahead > behind, ahead + " ahead, " + behind + " behind");
    }

    @Test
    void changingCourseLosesNoChunks() throws InterruptedException {
        for (int i = 0; i < 120; i++) { // back and forth, so queued chunks are taken back again and again
            float way = i / 10 % 2 == 0 ? 1 : -1;
            streamer.update(4000 + way * i * 3, 600, 10 + i, way * 600, 0, i % 7 * 100);
            Thread.sleep(1);
        }
        for (int i = 0; i < 60_000 && !(streamer.isSettled() && i > 0); i++) {
            streamer.update(4000, 600, 10);
            Thread.sleep(1);
        }
        assertTrue(streamer.isSettled(), "settles after stopping");
        for (int dx = -RADIUS_H; dx <= RADIUS_H; dx++) {
            assertTrue(world.getChunk(125 + dx, 18, 0) != null, "chunk " + dx + " is there");
        }
    }

    @Test
    void aVeryFastFlightFindsItsWayLoadedPastTheRange() throws InterruptedException {
        int far = 125 + 30; // 30 chunks on, with a range of 5
        // All of it: two jobs run at once, so the last chunk may be done before one nearer by.
        for (int i = 0; i < 20_000 && !loaded(125, far); i++) {
            streamer.update(4000, 600, 10, 1200, 0, 0);
            Thread.sleep(1);
        }
        for (int cx = 125; cx <= far; cx++) {
            assertTrue(world.getChunk(cx, 18, 0) != null, "chunk " + (cx - 125) + " of the way");
        }
    }

    private boolean loaded(int from, int to) {
        for (int cx = from; cx <= to; cx++) {
            if (world.getChunk(cx, 18, 0) == null) {
                return false;
            }
        }
        return true;
    }

    @Test
    void whatWasLoadedForAnOldWayGoesAgain() throws InterruptedException {
        int far = 125 + 30;
        for (int i = 0; i < 20_000 && world.getChunk(far, 18, 0) == null; i++) {
            streamer.update(4000, 600, 10, 1200, 0, 0);
            Thread.sleep(1);
        }
        assertTrue(world.getChunk(far, 18, 0) != null, "the way was loaded");
        for (int i = 0; i < 60_000 && !(streamer.isSettled() && world.getChunk(far, 18, 0) == null); i++) {
            streamer.update(4000, 600, 10);
            Thread.sleep(1);
        }
        assertTrue(world.getChunk(far, 18, 0) == null, "unloaded once nobody is going there");
        assertTrue(streamer.isSettled(), "settles after stopping");
    }
}
