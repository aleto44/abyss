package com.example.abyss.delve;

import com.example.abyss.entity.Player;
import com.example.abyss.entity.PlayerInput;
import com.example.abyss.world.World;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Somebody else on a membrane, from an edge down to where they mean to be. */
class GlideTest {

    /** Stone up to a height for x below 0, and a floor at 0 beyond that. */
    private static World cliff(int high) {
        World w = new World();
        for (int cx = -1; cx <= 5; cx++) {
            for (int cz = -1; cz <= 1; cz++) {
                for (int cy = -1; cy <= 4; cy++) {
                    w.putChunk(Chunk.uniform(cx, cy, cz, cy < 0 || cx < 0 && (cy + 1) * Chunk.SIZE <= high ? VoxelType.STONE : VoxelType.AIR));
                }
            }
        }
        return w;
    }

    @Test
    void theyComeDownWhereTheyMeantToAndUnhurt() {
        int high = 2 * Chunk.SIZE;
        World w = cliff(high);
        for (float grown : new float[]{0.6f, 1}) {
            for (double far : new double[]{high * 0.45, high * 0.9, high * 1.6, high * 2.3}) {
                Player b = new Player(-3, high, 0.5);
                b.gifts.membrane = grown;
                PlayerInput in = new PlayerInput();
                b.tick(w, in, 1 / 60f);
                Feet feet = new Feet(b, in, null);
                feet.take(new Route(List.of(new Route.Step(Route.Way.GLIDE, far, 0, 0.5, 0, 0)), true, 1));
                Feet.How how = Feet.How.GOING;
                double worst = 0;
                int t = 0;
                for (; t < 60 * 60 && how == Feet.How.GOING; t++) {
                    how = feet.tick(1 / 60f);
                    b.tick(w, in, 1 / 60f);
                    worst = Math.max(worst, b.landed);
                }
                String what = String.format("grown %.1f, %.0f away: %s after %.1f s at %.1f %.1f, landed at %.1f", grown, far, how, t / 60.0, b.x, b.y, worst);
                assertEquals(Feet.How.THERE, how, what);
                assertTrue(worst < 16, what);
            }
        }
    }
}
