package com.example.abyss.world.gen.places;

import com.example.abyss.entity.Player;
import com.example.abyss.entity.PlayerInput;
import com.example.abyss.world.World;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.voxel.VoxelData;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The game's own player walks, leaps and swims from the way in to what there is inside. {@link PlacesTest} looks whether every place can be got into, but by a
 * model of how they move ({@link Ways}); this is what says that the model still moves as they do.
 */
@Tag("slow")
class OnFootTest {

    private static final long SEED = 42;
    /** How many places of a layer they go into, its shelter first. */
    private static final int SOME = 6;
    /** At how many spots they try every way on before they give up. */
    private static final int PATIENCE = 1500;
    private static final float TICK = 1 / 60f;
    /** How far somebody reaches from their eyes. */
    private static final double REACH = 3.4;

    /** What they try from wherever they are: which keys, for how many ticks. */
    private enum Move {
        WALK(7), LEAP(26), DIVE(14), RISE(14);

        private final int ticks;

        Move(int ticks) {
            this.ticks = ticks;
        }

        boolean wet() {
            return this == DIVE || this == RISE;
        }
    }

    /** Where their feet have to be. */
    private interface Goal {
        boolean at(double x, double y, double z);
    }

    /** Somewhere they stand or swim, and how much of the way there is left by the model. */
    private record Stop(double x, double y, double z, int left) {
    }

    @ParameterizedTest
    @EnumSource(value = Layer.class, names = {"SURFACE", "THE_SOURCE"}, mode = EnumSource.Mode.EXCLUDE)
    void thePlayerGetsIn(Layer layer) {
        ProceduralGenerator generator = new ProceduralGenerator(SEED);
        StringBuilder shut = new StringBuilder();
        for (Place p : Places.of(SEED).in(layer, generator, SOME)) {
            if (p.name.equals(Kind.BASKET.sort.label()) || p.name.equals(Kind.GRAVES.sort.label())) {
                continue; // got to in the air, and nobody gets into a grave
            }
            Finished land = Finished.round(p, generator);
            Delver delver = new Delver(generator, p);
            for (Place.Refuge r : p.refuges) {
                delver.goes(land, r::holds, "its " + r.good(), shut);
            }
            if (p.refuges.isEmpty()) {
                p.holders.stream().limit(1).forEach(h -> delver.goes(land, near(h.x(), h.y(), h.z()), "its " + h.what(), shut));
                p.dead.stream().limit(1).forEach(d -> delver.goes(land, near(d.x(), d.y(), d.z()), "who died there", shut));
            }
        }
        assertEquals("", shut.toString());
    }

    private static Goal near(double tx, double ty, double tz) {
        return (x, y, z) -> Math.hypot(Math.hypot(tx - x, tz - z), ty - y - Player.EYE_HEIGHT) < REACH;
    }

    /** Somebody before a place who wants to be somewhere in it. */
    private static final class Delver {
        private static final int AROUND = 10;
        private static final int WAYS = 16;

        private final Place place;
        private final World world = new World();
        private final Player player = new Player(0, 0, 0);
        private final PlayerInput keys = new PlayerInput();
        /** For the spots of the model: how many others are nearer to where they want to be. */
        private final Map<Long, Integer> left = new HashMap<>();

        Delver(ProceduralGenerator generator, Place p) {
            place = p;
            int[] box = p.box();
            VoxelData data = new VoxelData();
            for (int cy = box[1] - AROUND >> 5; cy <= box[4] + AROUND >> 5; cy++) {
                for (int cz = box[2] - AROUND >> 5; cz <= box[5] + AROUND >> 5; cz++) {
                    for (int cx = box[0] - AROUND >> 5; cx <= box[3] + AROUND >> 5; cx++) {
                        generator.generateInto(data, cx, cy, cz);
                        world.putChunk(Chunk.fromBlocks(cx, cy, cz, data.getBlocks().clone(), data.fine().finish(data.getBlocks())));
                    }
                }
            }
        }

        void goes(Finished land, Goal to, String what, StringBuilder shut) {
            if (!asks(land, to)) {
                shut.append(String.format(Locale.ROOT, "%s at %.1f %.1f %.1f: by the model nobody gets to %s%n", place.name, place.x, place.y, place.z, what));
            } else {
                Stop end = walks(to);
                if (!to.at(end.x, end.y, end.z)) {
                    shut.append(String.format(Locale.ROOT, "%s at %.1f %.1f %.1f: the model gets to %s, the player no further than %.1f %.1f %.1f%n", place.name, place.x, place.y, place.z,
                            what, end.x, end.y, end.z));
                }
            }
        }

        /** Has the model find the way there, and then from there back, so that every spot on it says how far it still is. */
        private boolean asks(Finished land, Goal to) {
            double[] there = new double[4];
            land.from(place).walk((x, y, z) -> {
                double fx = (x + 0.5) / 4;
                double fy = y / 4.0;
                double fz = (z + 0.5) / 4;
                if (to.at(fx, fy, fz)) {
                    there[0] = fx;
                    there[1] = fy;
                    there[2] = fz;
                    there[3] = 1;
                }
                return there[3] == 0;
            });
            left.clear();
            if (there[3] > 0) {
                land.from(there[0], there[1], there[2]).walk((x, y, z) -> {
                    left.put(key(x, y, z), left.size());
                    return true;
                });
            }
            return there[3] > 0;
        }

        /** Tries every way on from wherever they are, first where the model says there is least left to go. Where that gets them. */
        private Stop walks(Goal to) {
            PriorityQueue<Stop> next = new PriorityQueue<>(Comparator.comparingInt(Stop::left));
            Set<Long> been = new HashSet<>();
            player.teleport(place.x, place.y + 0.02, place.z);
            player.vx = player.vy = player.vz = 0;
            Stop best = rest();
            next.add(best);
            for (int n = 0; n < PATIENCE && !next.isEmpty(); n++) {
                Stop s = next.poll();
                best = s.left < best.left ? s : best;
                if (to.at(s.x, s.y, s.z)) {
                    return s;
                }
                for (int way = 0; way <= WAYS; way++) {
                    for (Move move : Move.values()) {
                        Stop e = tries(s, way, move);
                        if (e != null && e.left < left.size() && been.add(key((int) Math.floor(4 * e.x), (int) Math.floor(4 * e.y), (int) Math.floor(4 * e.z)))) {
                            next.add(e);
                        }
                    }
                }
            }
            return best;
        }

        /** Where they are after a move in one of the ways round, or straight up or down. Null if that is nowhere to stand, or there is no water to swim in. */
        private Stop tries(Stop s, int way, Move move) {
            if (way == WAYS && !move.wet()) {
                return null;
            }
            player.teleport(s.x, s.y, s.z);
            player.vx = player.vy = player.vz = 0;
            player.yaw = 360f / WAYS * way;
            keys.clear();
            player.tick(world, keys, TICK); // so that they know what is under them and round them
            boolean swims = player.submerged > 0.3f;
            if (move.wet() && !swims) {
                return null;
            }
            keys.forward = way == WAYS ? 0 : 1;
            keys.descend = move == Move.DIVE;
            for (int t = 0; t < move.ticks; t++) {
                keys.jump = move == Move.RISE || move == Move.LEAP && (swims || t < 3);
                player.tick(world, keys, TICK);
            }
            return rest();
        }

        /** Lets them come to rest. */
        private Stop rest() {
            keys.clear();
            for (int t = 0; t < 90; t++) {
                player.tick(world, keys, TICK);
                if (player.onGround && Math.hypot(player.vx, player.vz) < 0.4 || player.submerged > 0.3f && t > 3) {
                    return new Stop(player.x, player.y, player.z, left(player.x, player.y, player.z));
                }
            }
            return null;
        }

        /** The least that is left anywhere right by a spot, as they aren't as neatly in the middle of a cube as the model. */
        private int left(double x, double y, double z) {
            int cx = (int) Math.floor(4 * x);
            int cy = (int) Math.floor(4 * y + 0.01);
            int cz = (int) Math.floor(4 * z);
            int least = left.size();
            for (int k = 0; k < 27; k++) {
                least = Math.min(least, left.getOrDefault(key(cx + k % 3 - 1, cy + k / 9 - 1, cz + k / 3 % 3 - 1), least));
            }
            return least;
        }

        private static long key(int x, int y, int z) {
            return x & 0xFFFFFL | (y & 0xFFFFFL) << 20 | (z & 0xFFFFFL) << 40;
        }
    }
}
