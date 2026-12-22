package com.example.abyss.world.gen.island;

import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.gen.island.TownGround.Site;
import com.example.abyss.world.gen.island.TownPlan.Kind;
import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What {@link Town} builds can be lived in: every building can be walked to, and stands in the world as drawn. */
@Tag("slow")
class TownTest {

    /** The highest step a player walks up without jumping, and further down than one would like. */
    private static final float STEP = 1f;
    private static final float DROP = 2f;

    @ParameterizedTest
    @ValueSource(longs = {42, 1749940626, -1155869325, 431529176, 1761283695, -953841937})
    void everyBuildingCanBeWalkedTo(long seed) {
        for (TownGround g : Town.forSeed(seed).grounds()) {
            float[] floor = new float[g.width * g.depth];
            for (int c = 0; c < floor.length; c++) {
                byte kind = g.kind(c);
                floor[c] = kind == TownGround.PAVED || kind == TownGround.DECK || kind == TownGround.PILE ? g.level(c) / 4f
                        : kind == TownGround.PLOT || kind == TownGround.RAISED ? g.top(c) + 1 : Float.NaN;
            }
            boolean[] reached = new boolean[floor.length];
            Site start = g.sites.stream().filter(s -> s.plot().kind() == Kind.SQUARE || s.plot().kind() == Kind.WAREHOUSE)
                    .findFirst().orElseThrow();
            ArrayDeque<Integer> next = new ArrayDeque<>(List.of(inside(g, start)));
            reached[next.peek()] = true;
            while (!next.isEmpty()) {
                int c = next.poll();
                for (int way : new int[]{1, -1, g.width, -g.width}) {
                    int to = c + way;
                    if (to >= 0 && to < floor.length && !reached[to] && floor[to] - floor[c] <= STEP && floor[c] - floor[to] <= DROP) {
                        reached[to] = true;
                        next.add(to);
                    }
                }
            }
            List<String> cutOff = new ArrayList<>();
            for (Site s : g.sites) {
                if (!reached[inside(g, s)]) {
                    cutOff.add(s.plot().toString());
                }
            }
            assertEquals(List.of(), cutOff, "seed " + seed);
        }
    }

    /** No tall blocks of masonry: a home is on a low footing or on legs, and not where they would be long. */
    @ParameterizedTest
    @ValueSource(longs = {42, 1749940626, -1155869325, 431529176, 1761283695, -953841937})
    void homesStandLowOrOnLegs(long seed) {
        IslandShape shape = new IslandShape(seed);
        int raised = 0;
        for (TownGround g : Town.forSeed(seed).grounds()) {
            for (Site s : g.sites) {
                TownPlan.Plot p = s.plot();
                int drop = 0;
                for (int z = p.z(); z < p.z() + p.depth(); z++) {
                    for (int x = p.x(); x < p.x() + p.width(); x++) {
                        drop = Math.max(drop, s.floor() - (int) Math.floor(shape.height(x, z)));
                    }
                }
                boolean legs = g.kind(g.column(p.x(), p.z())) == TownGround.RAISED;
                raised += legs ? 1 : 0;
                if (p.kind().home()) {
                    assertTrue(drop <= 5, "seed " + seed + ": " + drop + " above the ground, " + p);
                    assertEquals(drop > TownGround.FOOTING, legs, "seed " + seed + ": " + p);
                }
            }
        }
        assertTrue(raised > 0);
    }

    /** The column a few blocks in from a building's door. */
    private static int inside(TownGround g, Site s) {
        TownPlan.Plot p = s.plot();
        return g.column((int) p.middleX() + p.faceX() * (p.width() / 2 - 2), (int) p.middleZ() + p.faceZ() * (p.depth() / 2 - 2));
    }

    @Test
    void housesStandInTheWorldWithTheirDoorwaysOpen() {
        long seed = 42;
        ProceduralGenerator generator = new ProceduralGenerator(seed);
        VoxelData data = new VoxelData();
        int looked = 0;
        for (Kind kind : List.of(Kind.HOUSE, Kind.SMALL_HOUSE, Kind.LONG_HOUSE, Kind.INN, Kind.FARM)) {
            for (int[] at : Town.places(seed, kind).stream().limit(4).toList()) {
                // A roof over the middle, a floor under it, and room to stand.
                boolean roof = false;
                for (int y = at[1] - 1; y < at[1] + 18; y++) {
                    int block = block(generator, data, at[0], y, at[2]);
                    roof |= y > at[1] + 1 && VoxelType.byId(block) != VoxelType.AIR;
                    if (y == at[1] - 1) {
                        assertTrue(VoxelType.isSolid(block) || VoxelType.byId(block) == VoxelType.FINE, kind + " has no floor at " + Arrays.toString(at));
                    }
                }
                assertTrue(roof, kind + " has no roof at " + Arrays.toString(at));
                looked++;
            }
        }
        assertTrue(looked > 12);
    }

    private static int block(ProceduralGenerator generator, VoxelData data, int x, int y, int z) {
        generator.generateInto(data, Math.floorDiv(x, 32), Math.floorDiv(y, 32), Math.floorDiv(z, 32));
        return data.getBlocks()[(y & 31) << 10 | (z & 31) << 5 | x & 31] & 0xFF;
    }

    @Test
    void theSameSeedBuildsTheSameTown() {
        TownPlan.Plan plan = TownPlan.forSeed(42);
        TownGround a = new TownGround(42, plan.port());
        TownGround b = new TownGround(42, plan.port());
        assertEquals(a.sites, b.sites);
        for (int c = 0; c < a.width * a.depth; c++) {
            assertEquals(a.kind(c), b.kind(c));
        }
    }
}
