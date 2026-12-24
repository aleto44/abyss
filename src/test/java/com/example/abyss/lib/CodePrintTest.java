package com.example.abyss.lib;

import com.example.abyss.life.Life;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.gen.island.Town;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What is kept of a town is only good for the code that planned it. */
class CodePrintTest {

    private static final String GEN = "com/example/abyss/world/gen/island/";

    /** The print of the town's code, were there another number somewhere in one class. */
    private static String changed(String name) {
        return new CodePrint(n -> {
            byte[] file = CodePrint.file(n);
            if (n.equals(name)) {
                file[file.length - 1] ^= 1;
            }
            return file;
        }).print(Town.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {GEN + "Town", GEN + "TownPlan", GEN + "TownPlan$Kind", GEN + "Layout", GEN + "TownGround", GEN + "Buildings", GEN + "Model", GEN + "Road", GEN + "Road$Search", GEN + "Lift$Finder",
            GEN + "Ropeway", GEN + "StreetLamps", GEN + "IslandSites", GEN + "IslandShape", GEN + "IslandWater$Builder", "com/example/abyss/world/voxel/VoxelType", "com/example/abyss/lib/FastNoiseLite"})
    void anyClassTheTownIsPlannedByCounts(String name) {
        assertNotEquals(CodePrint.of(Town.class), changed(name));
    }

    @Test
    void theSameCodeHasTheSamePrintAndOtherCodeIsLeftOut() {
        assertEquals(CodePrint.of(Town.class), changed("com/example/abyss/life/Life"));
        TreeSet<String> used = new CodePrint(CodePrint::file).used(ProceduralGenerator.class);
        assertTrue(used.contains(GEN + "Town"), "chunks have the town in them");
        assertFalse(used.contains(Life.class.getName().replace('.', '/')), "who lives there doesn't change the ground");
    }
}
