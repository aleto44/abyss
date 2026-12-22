package com.example.abyss.world.gen.island;

import com.example.abyss.world.gen.island.TownPlan.Age;
import com.example.abyss.world.gen.island.TownPlan.Kind;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Walks through every building as the player does, a box that steps up a block without jumping, from the street in: a floor
 * there are stairs to can be reached by them, and there is room to move in the smallest home.
 */
@Tag("slow")
class BuildingsTest {

    /** A little wider and taller than the player, who is 2.4 by 7.2 cubes. */
    private static final int HALF = 1;
    private static final int TALL = 8;

    private static boolean solid(Model m, int x, int y, int z) {
        byte cube = m.at(x, y, z);
        if (cube == Model.NONE) {
            return y < 0;
        }
        return cube != VoxelType.AIR.id() && !VoxelType.isWater(cube);
    }

    private static boolean free(Model m, int x, int y, int z) {
        for (int c = z - HALF; c <= z + HALF; c++) {
            for (int a = x - HALF; a <= x + HALF; a++) {
                for (int b = y; b < y + TALL; b++) {
                    if (solid(m, a, b, c)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /** How many places one can stand on at each height, coming in from the street. */
    static Map<Integer, Integer> walk(Model m) {
        int w = m.width + 16;
        int d = m.depth + 16;
        boolean[][] seen = new boolean[w * d][m.height + 8];
        Map<Integer, Integer> at = new HashMap<>();
        ArrayDeque<int[]> open = new ArrayDeque<>();
        open.add(new int[]{m.width / 2, 0, -4});
        while (!open.isEmpty()) {
            int[] p = open.poll();
            int x = p[0];
            int y = p[1];
            int z = p[2];
            boolean[] here = seen[(z + 8) * w + x + 8];
            if (here[y]) {
                continue;
            }
            here[y] = true;
            if (x > 4 && z > 4 && x < m.width - 4 && z < m.depth - 4) {
                at.merge(y, 1, Integer::sum);
            }
            for (int way = 0; way < 4; way++) {
                int nx = x + (way == 0 ? 1 : way == 1 ? -1 : 0);
                int nz = z + (way == 2 ? 1 : way == 3 ? -1 : 0);
                if (nx < -6 || nz < -6 || nx > m.width + 5 || nz > m.depth + 5) {
                    continue;
                }
                for (int up = 0; up <= 4 && free(m, x, y + up, z); up++) {
                    if (free(m, nx, y + up, nz)) {
                        int ny = y + up;
                        while (ny > 0 && free(m, nx, ny - 1, nz)) {
                            ny--;
                        }
                        open.add(new int[]{nx, ny, nz});
                        break;
                    }
                }
            }
        }
        return at;
    }

    @Test
    void everyFloorIsReachedByItsStairs() {
        StringBuilder wrong = new StringBuilder();
        for (Kind kind : Kind.values()) {
            if (kind.rough()) {
                continue;
            }
            for (Age age : Age.values()) {
                for (int dice = 0; dice < 4; dice++) {
                    Model m = Buildings.of(kind, age, dice, 0, false);
                    Map<Integer, Integer> at = walk(m);
                    for (int y : floors(kind, age, dice, m)) {
                        int room = at.getOrDefault(y, 0);
                        if (room < (kind == Kind.WASH_HOUSE ? 20 : 60)) {
                            wrong.append(kind).append(' ').append(age).append(' ').append(dice).append(": ").append(room)
                                    .append(" places to stand at ").append(y).append('\n');
                        }
                    }
                }
            }
        }
        assertTrue(wrong.isEmpty(), wrong.toString());
    }

    /** The heights of the floors one can walk on. */
    private static List<Integer> floors(Kind kind, Age age, int dice, Model m) {
        int s = Buildings.STOREY;
        return switch (kind) {
            case INN -> List.of(0, s, 2 * s);
            case TAVERN, OUTFITTER, CHANDLER, ASSAYER, BAKERY, HARBOUR_OFFICE -> List.of(0, s);
            case HOUSE, LONG_HOUSE -> age == Age.PLASTER ? List.of(0, s) : List.of(0);
            case MAP_HOUSE -> List.of(0, 40);
            case LIGHTHOUSE -> List.of(0, 90);
            case SAWMILL -> List.of(0, 14);
            case WAREHOUSE -> List.of(0, 14);
            case TENT, HOIST_HOUSE, GRANARY -> List.of();
            default -> List.of(0);
        };
    }

    @Test
    void thereIsRoomInTheSmallestHome() {
        for (Kind kind : new Kind[]{Kind.SMALL_HOUSE, Kind.HOUSE, Kind.LONG_HOUSE, Kind.FARM}) {
            for (int dice = 0; dice < 4; dice++) {
                int room = walk(Buildings.of(kind, Age.PLANK, dice, 0, false)).getOrDefault(0, 0);
                assertTrue(room >= 200, kind + " " + dice + " has " + room + " places to stand");
            }
        }
    }
}
