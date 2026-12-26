package com.example.abyss.world.gen.island;

import com.example.abyss.world.gen.island.TownPlan.Age;
import com.example.abyss.world.gen.island.TownPlan.Kind;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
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

    /** What is behind the leader's seat has one way in, and that is locked: nothing as wide as a player gets out by any other. */
    @Test
    void theRoomBehindTheLeaderIsShutOffButForItsDoor() {
        for (int rise : new int[]{0, 4, 12, 28}) {
            Model m = Buildings.of(Kind.TOWN_HALL, Age.FIELD_STONE, 7, rise, false);
            int cx = m.width / 2;
            int[] door = m.doors.stream().filter(d -> d[3] == 1).findFirst().orElseThrow();
            for (int x = -2; x <= 2; x++) {
                for (int y = 0; y < 10; y++) {
                    assertTrue(!solid(m, door[0] + x, door[2] + y, door[1] + 1), "rise " + rise + ": the doorway is walled up");
                    m.set(door[0] + x, door[2] + y, door[1] + 2, VoxelType.IRON); // the leaf
                }
            }
            java.util.Set<Long> seen = new java.util.HashSet<>();
            ArrayDeque<int[]> open = new ArrayDeque<>();
            open.add(new int[]{cx + 42, rise + 3, 122});
            while (!open.isEmpty()) {
                int[] p = open.poll();
                boolean room = true;
                for (int k = 0; k < 27 && room; k++) {
                    room = !solid(m, p[0] + k % 3 - 1, p[1] + k / 3 % 3 - 1, p[2] + k / 9 - 1);
                }
                if (!room || !seen.add((p[0] + 100L) << 40 | (p[1] + 100L) << 20 | p[2] + 100L)) {
                    continue;
                }
                assertTrue(p[2] > 100 && m.at(p[0], p[1], p[2]) != Model.NONE, "rise " + rise + ": a way out at " + p[0] + ", " + p[1] + ", " + p[2]);
                for (int[] by : new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}}) {
                    open.add(new int[]{p[0] + by[0], p[1] + by[1], p[2] + by[2]});
                }
            }
            assertTrue(seen.size() > 2000, "rise " + rise + ": there is room behind it, " + seen.size());
        }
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
                        if (room < (kind == Kind.WASH_HOUSE || kind == Kind.WELL ? 20 : 60)) {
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
            case WAREHOUSE, BUILDING_SITE -> List.of(0, 14);
            case TENT, HOIST_HOUSE, GRANARY -> List.of();
            default -> List.of(0);
        };
    }

    /** Where a new game starts, before the ledger, on the step before the relic: somebody can stand there. */
    @Test
    void thereIsRoomWhereTheGameBegins() {
        for (int dice = 0; dice < 4; dice++) {
            Model m = Buildings.of(Kind.HEADQUARTERS, Age.FIELD_STONE, dice, 0, false);
            for (float[] at : new float[][]{{Buildings.BUNK[0], 0, Buildings.BUNK[1]}, {Buildings.LEDGER[0], 0, Buildings.LEDGER[1] - 8}, {Buildings.SHRINE[0], Buildings.SHRINE[2], Buildings.SHRINE[1]}}) {
                assertTrue(free(m, (int) at[0], (int) at[1], (int) at[2]), "no room at " + at[0] + ", " + at[2]);
                assertTrue(!m.empty((int) at[0], (int) at[1] - 1, (int) at[2]), "nothing to stand on at " + at[0] + ", " + at[2]);
            }
        }
    }

    /** Whatever there is stands on the ground or on something that does, or hangs from it. */
    @Test
    void nothingFloats() {
        StringBuilder wrong = new StringBuilder();
        for (Kind kind : Kind.values()) {
            if (kind.rough()) {
                continue;
            }
            for (Age age : Age.values()) {
                for (int dice = 0; dice < 4 && wrong.length() < 2000; dice++) {
                    for (String loose : floating(Buildings.of(kind, age, dice, 0, false))) {
                        wrong.append(kind).append(' ').append(age).append(' ').append(dice).append(": ").append(loose).append('\n');
                    }
                }
            }
        }
        assertTrue(wrong.isEmpty(), wrong.toString());
    }

    private static List<String> floating(Model m) {
        int e = 16;
        int w = m.width + 2 * e;
        int d = m.depth + 2 * e;
        int h = m.height + 8;
        boolean[] seen = new boolean[w * d * h];
        List<String> out = new ArrayList<>();
        ArrayDeque<int[]> open = new ArrayDeque<>();
        for (int y = 0; y < h; y++) {
            for (int z = 0; z < d; z++) {
                for (int x = 0; x < w; x++) {
                    if (seen[(y * d + z) * w + x] || m.empty(x - e, y - 8, z - e)) {
                        continue;
                    }
                    int low = y;
                    int many = 0;
                    seen[(y * d + z) * w + x] = true;
                    open.add(new int[]{x, y, z});
                    while (!open.isEmpty()) {
                        int[] p = open.poll();
                        many++;
                        low = Math.min(low, p[1]);
                        for (int k = 0; k < 27; k++) {
                            int nx = p[0] + k % 3 - 1;
                            int nz = p[2] + k / 3 % 3 - 1;
                            int ny = p[1] + k / 9 - 1;
                            if (nx < 0 || ny < 0 || nz < 0 || nx >= w || nz >= d || ny >= h || seen[(ny * d + nz) * w + nx] || m.empty(nx - e, ny - 8, nz - e)) {
                                continue;
                            }
                            seen[(ny * d + nz) * w + nx] = true;
                            open.add(new int[]{nx, ny, nz});
                        }
                    }
                    if (low > 8) {
                        out.add(many + " cubes at " + (x - e) + ", " + (y - 8) + ", " + (z - e));
                    }
                }
            }
        }
        return out;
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
