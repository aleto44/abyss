package com.example.abyss.world.gen.island;

import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Where trees may grow on the pit's ledges there is ground under them, or a cave and no tree, also by the lip, where the slope down into the pit cuts the uppermost off. */
class LedgeTreesTest {

    @ParameterizedTest
    @ValueSource(longs = {562013805, 42, 7})
    void noLedgeTreeHangsInTheAir(long seed) {
        IslandProcessor island = new IslandProcessor(seed);
        IslandShape shape = island.shape();
        List<String> wrong = new ArrayList<>();
        int places = 0;
        int cut = 0;
        for (int i = 0; i < 40_000; i++) {
            double angle = i * 2.399963;
            double r = 700 + 380 * ((i * 0.754877666) % 1);
            int x = (int) (r * Math.cos(angle));
            int z = (int) (r * Math.sin(angle));
            IslandProcessor.Column c = island.column(x, z);
            for (int k = 0; k < 4; k++) {
                int ground = island.ledgeTreeGround(c, k);
                if (ground == Integer.MIN_VALUE || shape.wallDepth(x, ground + 1, z, c.r, c.pitR) >= 0) {
                    continue;
                }
                places++;
                cut += ground == c.top ? 1 : 0;
                VoxelType under = island.typeAt(c, ground, 1);
                boolean cave = shape.wallDepth(x, ground, z, c.r, c.pitR) >= 0;
                if (!VoxelType.isSolid(under.id()) && (!cave || island.ledgeTreeStands(c, ground))) {
                    wrong.add(x + " " + ground + " " + z + " on ledge " + k + " is " + under);
                }
            }
        }
        assertTrue(places > 1000 && cut > 0, places + " places, " + cut + " of them where the slope cuts the ledge off");
        assertEquals(List.of(), wrong.stream().limit(20).toList(), wrong.size() + " of " + places + " places, seed " + seed);
    }
}
