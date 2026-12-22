package com.example.abyss.life;

import com.example.abyss.entity.Player;
import com.example.abyss.entity.PlayerInput;
import com.example.abyss.life.Actor.Doing;
import com.example.abyss.world.MovingGround;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.gen.island.IslandShape;
import com.example.abyss.world.gen.island.Lift;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Whoever lives and works on the island: that they find their ways there, on real ground, whatever the seed. */
@Order(2)
@Tag("slow")
class LifeTest {

    private static final float DT = 1f / 60;

    @ParameterizedTest
    @ValueSource(longs = {42, 1749940626, -1155869325})
    void everybodyHasAPlace(long seed) {
        assertEquals(List.of(), faults(seed), "seed " + seed);
    }

    /** Everything wrong with the people and the machines of a seed. */
    static List<String> faults(long seed) {
        List<Mover> movers = new ArrayList<>();
        Cast cast = Life.cast(seed, movers);
        List<String> out = new ArrayList<>(cast.lost);
        // A round nobody can walk is left out without a word where any place would do, so count them.
        for (String role : List.of("young delver", "lumberjack", "log carter", "sawyer")) {
            if (cast.people.stream().noneMatch(p -> p.role.equals(role))) {
                out.add("no " + role);
            }
        }
        people(cast, movers, out);
        crates(cast, movers, out);
        carts(cast, movers, out);
        ship(cast, movers, seed, out);
        for (Lift l : cast.map.lifts) {
            ride(l, movers, out);
        }
        return out;
    }

    /** Looked at all through an hour: something under their feet, and nothing where their chest and head are. */
    private static void people(Cast cast, List<Mover> movers, List<String> out) {
        Decks decks = new Decks(movers);
        MovingGround.Contact contact = new MovingGround.Contact();
        Timeline.Moment m = new Timeline.Moment();
        Map<String, int[]> wrong = new TreeMap<>();
        Map<String, String> where = new TreeMap<>();
        for (int n = 0; n < cast.people.size(); n++) {
            Person p = cast.people.get(n);
            for (int k = 0; k < 400; k++) {
                double t = k * 8.93 + n * 0.37;
                p.doings.at(t, m);
                if (m.y < -1e5) {
                    continue; // away over the sea
                }
                boolean sits = m.doing == Doing.SIT || m.doing == Doing.SIT_EAT;
                String fault = null;
                if (sits && m.into >= 1 && !p.role.equals("boatman") && (!solid(cast, m.x, m.y + 0.4, m.z) || solid(cast, m.x, m.y + 0.6, m.z))) {
                    fault = "beside the seat";
                } else if (solid(cast, m.x, m.y + 1.1, m.z) || !sits && solid(cast, m.x, m.y + 1.6, m.z)) {
                    fault = "in a wall";
                } else {
                    boolean stands = false;
                    for (double[] foot : new double[][]{{0, 0}, {0.25, 0}, {-0.25, 0}, {0, 0.25}, {0, -0.25}}) {
                        for (double down = 0.1; down < 0.9 && !stands; down += 0.25) {
                            stands = solid(cast, m.x + foot[0], m.y - down, m.z + foot[1]);
                        }
                    }
                    if (!stands && !decks.floor(m.x, m.z, 0.3, m.y - 0.8, m.y + 0.6, (float) (t % 3600), contact)) {
                        fault = "in the air";
                    }
                }
                if (fault != null) {
                    String key = p.role + " " + fault + " at " + m.doing;
                    wrong.computeIfAbsent(key, x -> new int[1])[0]++;
                    where.putIfAbsent(key, String.format("%.1f, %.1f, %.1f at %.0f s", m.x, m.y, m.z, t));
                }
            }
        }
        // A shoulder may brush a corner on the way, and a foot be over a step's edge.
        wrong.forEach((k, v) -> {
            if (v[0] > 5 || !k.endsWith("at WALK") && !k.endsWith("at HAUL")) {
                out.add(k + ", " + v[0] + " times, such as " + where.get(k));
            }
        });
    }

    /** The crates on the long rope: nothing of a station or of what stands in it is in their way, and nobody of its crew. */
    private static void crates(Cast cast, List<Mover> movers, List<String> out) {
        if (cast.map.rope == null) {
            return;
        }
        List<Mover> crates = movers.stream().filter(m -> m instanceof Machines.RopeCrate).toList();
        List<Person> crew = cast.people.stream().filter(p -> p.role.startsWith("rope")).toList();
        Mover.Pose pose = new Mover.Pose();
        Timeline.Moment m = new Timeline.Moment();
        Map<String, Integer> wrong = new TreeMap<>();
        for (double t = 0; t < cast.map.rope.every() * 2; t += 0.25) {
            for (Mover c : crates) {
                c.at(t, pose);
                double bottom = pose.y - c.pivotY / 4;
                for (int k = 0; k < 25; k++) {
                    double a = (k % 5 - 2) * 0.55;
                    double b = (k / 5 - 2) * 0.55;
                    double x = pose.x + Math.cos(pose.yaw) * a - Math.sin(pose.yaw) * b;
                    double z = pose.z + Math.sin(pose.yaw) * a + Math.cos(pose.yaw) * b;
                    for (double up : new double[]{0.1, 1.2, 2.3}) {
                        int id = cast.walks.blocks.cube((int) Math.floor(x * 4), (int) Math.floor((bottom + up) * 4), (int) Math.floor(z * 4));
                        if (VoxelType.isSolid(id)) {
                            wrong.merge("a crate of the rope goes through " + VoxelType.byId(id) + " about " + 8 * Math.floorDiv((int) x, 8) + ", " + 8 * Math.floorDiv((int) bottom, 8) + ", " + 8 * Math.floorDiv((int) z, 8), 1, Integer::sum);
                        }
                    }
                }
                for (Person p : crew) {
                    p.doings.at(t, m);
                    double dx = m.x - pose.x;
                    double dz = m.z - pose.z;
                    double a = Math.abs(dx * Math.cos(pose.yaw) + dz * Math.sin(pose.yaw));
                    double b = Math.abs(-dx * Math.sin(pose.yaw) + dz * Math.cos(pose.yaw));
                    if (Math.max(a, b) < 1.3 && Math.abs(m.y - bottom) < 2) {
                        wrong.merge("a crate of the rope runs into a " + p.role + " at " + m.doing, 1, Integer::sum);
                    }
                }
            }
        }
        // A corner may brush a tower where the rope bends, or somebody hurry past.
        wrong.forEach((k, v) -> {
            if (v > 12) {
                out.add(k + ", " + v + " times");
            }
        });
    }

    /** The bed of a cart, over its wheels' hubs, goes through no bank and no wall. */
    private static void carts(Cast cast, List<Mover> movers, List<String> out) {
        Mover.Pose pose = new Mover.Pose();
        int n = 0;
        for (Mover c : movers) {
            if (!(c instanceof Machines.Cart)) {
                continue;
            }
            int in = 0;
            Map<String, Integer> where = new TreeMap<>();
            for (double t = 0; t < 1800; t += 0.5) {
                c.at(t, pose);
                boolean hit = false;
                for (int k = 0; k < 8; k++) {
                    double a = -1.5 - (k >> 1) * 0.95;
                    double b = (k & 1) == 0 ? -0.95 : 0.95;
                    double up = 1.35;
                    double ahead = a * Math.cos(pose.tilt) - up * Math.sin(pose.tilt);
                    double high = a * Math.sin(pose.tilt) + up * Math.cos(pose.tilt);
                    double x = pose.x + ahead * Math.cos(pose.yaw) - b * Math.sin(pose.yaw);
                    double z = pose.z + ahead * Math.sin(pose.yaw) + b * Math.cos(pose.yaw);
                    if (solid(cast, x, pose.y + high, z)) {
                        hit = true;
                        where.merge(8 * Math.floorDiv((int) x, 8) + ", " + (int) pose.y + ", " + 8 * Math.floorDiv((int) z, 8), 1, Integer::sum);
                    }
                }
                in += hit ? 1 : 0;
            }
            n++;
            if (in > 3600 * CLIPS) {
                out.add("cart " + n + " is in something " + in / 36 + "% of the time: " + where);
            }
        }
    }

    /** How much of its time a cart may brush something: where a path turns back on itself. */
    private static final double CLIPS = 0.03;

    private static boolean solid(Cast cast, double x, double y, double z) {
        return VoxelType.isSolid(cast.walks.blocks.cube((int) Math.floor(x * 4), (int) Math.floor(y * 4), (int) Math.floor(z * 4)));
    }

    /** All the way in and out: water under the keel, and nothing of the port in the hull. */
    private static void ship(Cast cast, List<Mover> movers, long seed, List<String> out) {
        IslandShape shape = new IslandShape(seed);
        Mover.Pose pose = new Mover.Pose();
        for (Mover m : movers) {
            if (!(m instanceof Ships.Ship) && !(m instanceof Ships.Boat)) {
                continue;
            }
            boolean ship = m instanceof Ships.Ship;
            double draught = m.pivotY / 4.0;
            int aground = 0;
            int into = 0;
            int calls = 0;
            boolean here = false;
            String where = "";
            double lastX = 0;
            double lastZ = 0;
            for (double t = 0; t < 3600; t += 1) {
                m.at(t, pose);
                calls += !pose.gone && !here ? 1 : 0;
                boolean leaps = here && !pose.gone && Math.hypot(pose.x - lastX, pose.z - lastZ) > 6.5;
                here = !pose.gone;
                lastX = pose.x;
                lastZ = pose.z;
                if (pose.gone) {
                    continue;
                }
                if (leaps) {
                    out.add("ship leaps at " + t + " s");
                }
                for (int along = (int) -m.pivotX; along <= m.pivotX; along += 4) {
                    for (int side = -1; side <= 1; side++) {
                        double a = along / 4.0;
                        double b = side * m.pivotZ / 4.0 * (along > m.pivotX * 0.6 ? 0.3 : 0.9);
                        double x = pose.x + Math.cos(pose.yaw) * a - Math.sin(pose.yaw) * b;
                        double z = pose.z + Math.sin(pose.yaw) * a + Math.cos(pose.yaw) * b;
                        if (shape.height((float) x, (float) z) + 1 > -draught * (along > m.pivotX * 0.6 ? 0.4 : 0.8)) {
                            aground++;
                            where = String.format("%.0f, %.0f at %.0f s", x, z, t);
                        } else if (ship && Math.hypot(x - cast.map.site.mooring().x(), z - cast.map.site.mooring().z()) < 40 && t % 5 == 0) {
                            for (double y = -2; y < 2.2; y += 0.5) {
                                if (solid(cast, x, y, z)) {
                                    into++;
                                    where = String.format("%d along and %d aside at %.0f s, %.1f up", along, side, t, y);
                                }
                            }
                        }
                    }
                }
            }
            String name = m.getClass().getSimpleName();
            if (aground > 8) { // the turn of its bilge in the mud
                out.add(name + " aground " + aground + " times, such as " + where);
            }
            if (into > 0) {
                out.add(name + " in the jetty " + into + " times, such as " + where);
            }
            if (ship && (calls < 2 || calls > 4)) {
                out.add("ship calls " + calls + " times an hour");
            }
        }
    }

    /** A player steps into a car at the top and out of it at the foot, without doing anything between. */
    private static void ride(Lift l, List<Mover> movers, List<String> out) {
        World world = new World();
        for (double s = -40; s <= l.length + 40; s += 16) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    for (int cy = Math.floorDiv((int) l.footY, Chunk.SIZE) - 2; cy <= Math.floorDiv((int) l.topY, Chunk.SIZE) + 2; cy++) {
                        int cx = Math.floorDiv((int) l.x(s, 0), Chunk.SIZE) + dx;
                        int cz = Math.floorDiv((int) l.z(s, 0), Chunk.SIZE) + dz;
                        if (world.getChunk(cx, cy, cz) == null) {
                            world.putChunk(Chunk.uniform(cx, cy, cz, VoxelType.AIR));
                        }
                    }
                }
            }
        }
        double t = 0;
        while (l.at(t) > 1) {
            t += 0.5;
        }
        Air air = new Air(42L);
        air.setTime((float) t);
        double s = l.along(0, t);
        double side = Lift.side(0) - 0.55;
        Player p = new Player(l.x(s, side), l.topY + 0.02, l.z(s, side));
        p.air = air;
        p.ground = new Decks(movers);
        PlayerInput still = new PlayerInput();
        double ends = t + l.pause() + l.trip() + l.pause() * 0.5;
        while (t < ends) {
            t += DT;
            air.tick(DT);
            p.tick(world, still, DT);
        }
        s = l.along(0, air.time());
        double off = Math.hypot(p.x - l.x(s, side), p.z - l.z(s, side));
        if (off > 1 || Math.abs(p.y - l.footY) > 0.6) {
            out.add(String.format("lift %d: rider %.2f from where they stood in the car, and %.2f over the lower platform", l.number, off, p.y - l.footY));
        }
    }

    /** Looks over many seeds: {@code LifeTest seed...}. */
    public static void main(String[] seeds) {
        for (String s : seeds) {
            long from = System.nanoTime();
            List<String> f = faults(Long.parseLong(s));
            System.out.printf("%s: %d faults, %.1f s%n", s, f.size(), (System.nanoTime() - from) / 1e9);
            f.forEach(x -> System.out.println("   " + x));
        }
    }
}
