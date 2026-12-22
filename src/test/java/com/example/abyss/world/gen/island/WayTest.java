package com.example.abyss.world.gen.island;

import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The path and the ropeway between the town and the port, looked at in the blocks they are made of. */
@Tag("slow")
class WayTest {

    /** A step a player walks up without jumping, and one a cart is pulled over. */
    private static final int STEP = 4;
    private static final int CART = 2;
    /** Room over the path, and under what hangs on the rope away from the stations, in quarter blocks. */
    private static final int ROOM = 9;

    private ProceduralGenerator generator;
    private final Map<Long, VoxelData> chunks = new HashMap<>();
    private long seed;

    @ParameterizedTest
    @ValueSource(longs = {42, 1749940626, -1155869325, 431529176, -696227655})
    void theTownAndThePortAreJoined(long seed) {
        assertEquals(List.of(), faults(seed), "seed " + seed);
    }

    /** Everything wrong with the path and the ropeway of a seed. */
    static List<String> faults(long seed) {
        WayTest t = new WayTest();
        t.seed = seed;
        t.generator = new ProceduralGenerator(seed);
        List<String> out = new ArrayList<>();
        t.path(out);
        t.ropeway(out);
        t.lifts(out);
        return out;
    }

    /** Walked down the middle, block by block: something to stand on, room overhead, no step too high for a cart. */
    private void path(List<String> out) {
        int before = Integer.MIN_VALUE;
        int steps = 0;
        List<float[]> way = Town.way(seed);
        for (float[] p : way) {
            int x = (int) Math.floor(p[0] * 4);
            int z = (int) Math.floor(p[2] * 4);
            int want = Math.round(p[1] * 4);
            String at = String.format("(%.0f, %.0f, %.0f)", p[0], p[1], p[2]);
            if (!Town.possible(seed, x >> 2, (int) p[1], z >> 2, 1, (int) p[1] + 1)) {
                out.add("path not looked for at " + at);
            }
            int y = want + 6;
            while (y > want - 12 && !solid(x, y, z)) {
                y--;
            }
            if (y <= want - 12 || y == want + 6) {
                out.add((y == want + 6 ? "path blocked at " : "no path at ") + at);
                before = Integer.MIN_VALUE;
                continue;
            }
            for (int k = 1; k <= ROOM; k++) {
                if (solid(x, y + k, z)) {
                    out.add("no headroom at " + at);
                    break;
                }
            }
            if (before != Integer.MIN_VALUE) {
                if (Math.abs(y - before) > STEP) {
                    out.add("a step of " + (y - before) / 4f + " at " + at);
                }
                steps += Math.abs(y - before) > CART ? 1 : 0;
            }
            before = y;
        }
        if (steps > way.size() / 200) {
            out.add(steps + " steps a cart sticks at");
        }
    }

    /** The towers stand on the ground, clear of buildings and streets, and the rope and its crates touch nothing. */
    private void ropeway(List<String> out) {
        Town town = Town.forSeed(seed);
        List<int[]> towers = Town.towers(seed);
        if (towers.isEmpty()) {
            out.add("no ropeway");
        }
        for (int[] t : towers) {
            String at = "(" + t[0] + ", " + t[1] + ", " + t[2] + ")";
            if (!Town.possible(seed, t[0] - 6, t[1], t[2] - 6, 12, t[1] + t[3])) {
                out.add("tower not looked for at " + at);
            }
            for (TownGround g : town.grounds()) {
                int c = g.column(t[0], t[2]);
                if (c >= 0 && g.kind(c) != TownGround.WILD && g.kind(c) != TownGround.BANK) {
                    out.add("tower in a street or building at " + at);
                }
            }
            for (float[] p : Town.way(seed)) {
                if (Math.abs(p[0] - t[0]) < 5 && Math.abs(p[2] - t[2]) < 5) {
                    out.add("tower on the path at " + at);
                    break;
                }
            }
        }
        IslandShape shape = new IslandShape(seed);
        int low = 0;
        java.util.Set<String> hit = new java.util.TreeSet<>();
        for (Map.Entry<Long, int[]> e : town.ropeway().chunks().entrySet()) {
            int[] c = Ropeway.at(e.getKey());
            boolean missed = !Town.possible(seed, c[0] * 32, c[1] * 32, c[2] * 32, 32, c[1] * 32 + 31);
            if (missed) {
                out.add("rope not looked for at " + (c[0] * 32) + ", " + (c[2] * 32));
            }
            for (int cube : e.getValue()) {
                int i = cube >> 6 & 0x7FFF;
                int x = c[0] * 32 + (i & 31);
                int z = c[2] * 32 + (i >> 5 & 31);
                int y = c[1] * 32 + (i >> 10);
                for (TownGround g : town.grounds()) {
                    for (TownGround.Site s : g.sites) {
                        TownPlan.Plot p = s.plot();
                        if (p.kind() != TownPlan.Kind.ROPE_STATION && x >= p.x() && z >= p.z() && x < p.x() + p.width() && z < p.z() + p.depth()
                                && y <= s.floor() + s.model().height / 4) {
                            hit.add("rope through " + p);
                        }
                    }
                }
                if (Math.hypot(x, z) < IslandShape.PIT_RADIUS + 60) {
                    continue; // a lift's, down the pit: see lifts()
                }
                double ground = shape.height(x, z);
                for (TownGround g : town.grounds()) {
                    int col = g.column(x, z);
                    ground = col >= 0 && g.kind(col) != TownGround.WILD ? g.top(col) : ground;
                }
                if (y < Math.floor(ground) + 1 && low++ == 0) {
                    out.add("rope in the ground at (" + x + ", " + y + ", " + z + ")");
                }
            }
        }
        out.addAll(hit);
        if (low > 0) {
            out.add(low + " cubes of rope in the ground");
        }
    }

    /** Down the pit: there is a way down at all, and nothing where a car or who stands in it comes by. */
    private void lifts(List<String> out) {
        List<Lift> lifts = Town.lifts(seed);
        if (lifts.isEmpty()) {
            out.add("no station on the lip");
        }
        for (Lift l : lifts) {
            int hit = 0;
            String where = "";
            for (double s = Lift.DOCK; s <= l.length - Lift.DOCK; s += 0.5) {
                double floor = l.rope(s) - Lift.HANG;
                for (int car = 0; car < 2; car++) {
                    for (double side = -1.2; side <= 1.2; side += 0.4) {
                        for (double up = 0.15; up < 2.2; up += 0.25) {
                            double x = l.x(s, Lift.side(car) + side);
                            double z = l.z(s, Lift.side(car) + side);
                            if (solid((int) Math.floor(x * 4), (int) Math.floor((floor + up) * 4), (int) Math.floor(z * 4))) {
                                hit++;
                                where = String.format("%.0f of %.0f along, %.1f aside, %.1f up", s, l.length, Lift.side(car) + side, up);
                            }
                        }
                    }
                }
            }
            if (hit > 0) {
                out.add("lift " + l.number + ": " + hit + " cubes in the cars' way, such as " + where);
            }
        }
    }

    /** Whether a quarter-block cube of the world is there. */
    private boolean solid(int qx, int qy, int qz) {
        int x = qx >> 2;
        int y = qy >> 2;
        int z = qz >> 2;
        VoxelData data = chunks.computeIfAbsent(Ropeway.key(x >> 5, y >> 5, z >> 5), k -> {
            VoxelData made = new VoxelData();
            generator.generateInto(made, x >> 5, y >> 5, z >> 5);
            return made;
        });
        if (chunks.size() > 60) {
            chunks.clear();
        }
        int i = (y & 31) << 10 | (z & 31) << 5 | x & 31;
        int block = data.getBlocks()[i] & 0xFF;
        if (VoxelType.byId(block) != VoxelType.FINE) {
            return VoxelType.isSolid(block);
        }
        int slot = data.fine().find(i);
        return slot >= 0 && data.fine().cube(slot, FineBlocks.sub(qx & 3, qy & 3, qz & 3)) != 0;
    }
}
