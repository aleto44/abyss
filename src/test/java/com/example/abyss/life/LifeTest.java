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
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Whoever lives and works on the island: that they find their ways there, on real ground, whatever the seed. */
@Order(2)
@Tag("slow")
class LifeTest {

    private static final float DT = 1f / 60;

    @ParameterizedTest
    @ValueSource(longs = {42, 1749940626, -1155869325, 3})
    void everybodyHasAPlace(long seed) {
        assertEquals(List.of(), faults(seed), "seed " + seed);
    }

    /** Everything wrong with the people and the machines of a seed. */
    static List<String> faults(long seed) {
        List<Mover> movers = new ArrayList<>();
        Cast cast = Life.cast(seed, movers, new Clock());
        List<String> out = new ArrayList<>(cast.lost);
        cast.homeless.forEach(h -> out.add("no bed for " + h));
        // A round nobody can walk is left out without a word where any place would do, so count them.
        for (String role : List.of("young delver", "lumberjack", "log carter", "sawyer", "reaper", "sheaf carrier", "thresher", "grain porter", "miller", "mill hand", "flour carrier", "baker", "bread carrier",
                "picker", "greens carrier", "goatherd", "hunter", "butcher", "tanner", "meat carrier", "hide carrier", "outfitter", "fisher", "net fisher", "fish drier", "kitchen boy", "cook", "innkeeper",
                "well keeper", "water carrier", "quarryman", "stone cutter", "stone porter", "mason", "carpenter", "board carrier", "packer", "bearer", "strong-room man", "docker", "rope porter",
                "market porter", "unpacker", "merchant", "smith", "smith's boy")) {
            if (cast.people.stream().noneMatch(p -> p.role.equals(role))) {
                out.add("no " + role);
            }
        }
        stocks(cast, movers, out);
        clocks(cast, movers, out);
        reaches(cast, movers, out);
        people(cast, movers, out);
        seats(cast, movers, out);
        crates(cast, movers, out);
        carts(cast, movers, out);
        ship(cast, movers, seed, out);
        for (Lift l : cast.map.lifts) {
            ride(l, movers, out);
        }
        return out;
    }

    /** No trade has a loose end: whatever lies somewhere is brought there by somebody, and somebody has a use for it. */
    private static void stocks(Cast cast, List<Mover> movers, List<String> out) {
        Mover.Pose pose = new Mover.Pose();
        for (Mover m : movers) {
            if (m instanceof Stock s) {
                // And it lies on something, and in nothing.
                double full = 0;
                while (full < Clock.DAY - 1 && s.left(full) < s.fullest()) {
                    full += 1;
                }
                s.at(full, pose);
                double c = Math.cos(pose.yaw);
                double sn = Math.sin(pose.yaw);
                int in = 0;
                String of = "";
                int over = 0;
                int floor = 0;
                for (int x = 0; x < pose.model.sizeX; x++) {
                    for (int y = 0; y < pose.model.sizeY; y++) {
                        for (int z = 0; z < pose.model.sizeZ; z++) {
                            if (!Mover.solid(pose.model, x, y, z)) {
                                continue;
                            }
                            double ax = (x + 0.5 - s.pivotX) / 4;
                            double az = (z + 0.5 - s.pivotZ) / 4;
                            double wx = pose.x + ax * c - az * sn;
                            double wz = pose.z + ax * sn + az * c;
                            VoxelType t = VoxelType.byId(cast.walks.blocks.cube((int) Math.floor(wx * 4), (int) Math.floor((pose.y + (y + 0.5) / 4) * 4), (int) Math.floor(wz * 4)));
                            // Between the stalks is where a sheaf stands.
                            if (VoxelType.isSolid(t.id()) && t != VoxelType.CROP) {
                                in++;
                                of = t + " at " + x + ", " + y + ", " + z;
                            }
                            if (y == 0) {
                                floor++;
                                over += solid(cast, wx, pose.y - 0.125, wz) ? 0 : 1;
                            }
                        }
                    }
                }
                if (in > 1 || over * 4 > floor) {
                    out.add(String.format("%s at %.1f, %.1f, %.1f: %d cubes in something, such as %s, %d of %d over nothing", s.what, s.x, s.y, s.z, in, of, over, floor));
                }
                if (s.brought() == 0 || s.taken() == 0) {
                    out.add(String.format("%s at %.0f, %.0f, %.0f: brought %d times, taken %d times", s.what, s.x, s.y, s.z, s.brought(), s.taken()));
                }
                if (PRINT) {
                    System.out.printf("%-7s at %5.0f, %3.0f, %5.0f: brought %d, taken %d, from %d to %d of %d%n", s.what, s.x, s.y, s.z, s.brought(), s.taken(), s.fewest(), s.fullest(), s.most);
                }
            }
        }
    }

    private static final boolean PRINT = Boolean.getBoolean("stocks");

    /** Looked at all through two days and a half: something under their feet, and nothing where their chest and head are. */
    private static void people(Cast cast, List<Mover> movers, List<String> out) {
        Decks decks = new Decks(movers, new Clock(), 0);
        MovingGround.Contact contact = new MovingGround.Contact();
        Timeline.Moment m = new Timeline.Moment();
        Map<String, int[]> wrong = new TreeMap<>();
        Map<String, String> where = new TreeMap<>();
        for (int n = 0; n < cast.people.size(); n++) {
            Person p = cast.people.get(n);
            for (int k = 0; k < 700; k++) {
                double t = k * 8.93 + n * 0.37;
                p.doings.at(t, m);
                if (m.y < -1e5) {
                    continue; // away over the sea
                }
                boolean sits = m.doing.sits();
                String fault = null;
                if (p.look.outfit != null && (m.doing == Doing.SIT_EAT || m.doing == Doing.DRINK)) {
                    fault = "eating, though their helmet feeds them";
                } else if (sits && m.into >= 1 && !AFLOAT.contains(p.role) && (!solid(cast, m.x, m.y + 0.4, m.z) || solid(cast, m.x, m.y + 0.6, m.z))) {
                    fault = "beside the seat";
                } else if (m.doing == Doing.SLEEP && m.into < 1 || m.before == Doing.SLEEP && m.into < 1) {
                    continue; // on their way in or out of it, over the side
                } else if (m.doing == Doing.SLEEP) {
                    // All of them on the bed or the straw, from the feet to the head, and nothing in the way.
                    boolean lies = false;
                    boolean free = true;
                    for (double along = -0.7; along <= 0.71; along += 0.35) {
                        double x = m.x + Math.cos(m.yaw) * along;
                        double z = m.z + Math.sin(m.yaw) * along;
                        lies |= solid(cast, x, m.y - 0.15, z);
                        free &= !solid(cast, x, m.y + 0.35, z);
                    }
                    fault = !free ? "lies in something" : lies ? null : "lies on nothing";
                } else if (solid(cast, m.x, m.y + 1.1, m.z) || !sits && solid(cast, m.x, m.y + 1.6, m.z)) {
                    fault = "in a wall";
                } else {
                    boolean stands = false;
                    for (double[] foot : new double[][]{{0, 0}, {0.25, 0}, {-0.25, 0}, {0, 0.25}, {0, -0.25}}) {
                        for (double down = 0.1; down < 0.9 && !stands; down += 0.25) {
                            stands = solid(cast, m.x + foot[0], m.y - down, m.z + foot[1]);
                        }
                    }
                    if (!stands && m.doing != Doing.SIT_FISH && !decks.floor(m.x, m.z, 0.3, m.y - 0.8, m.y + 0.6, (float) t, contact)) {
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
            if (v[0] > 5 || v[0] > 1 && !k.endsWith("at WALK") && !k.endsWith("at HAUL")) {
                out.add(k + ", " + v[0] + " times, such as " + where.get(k));
            }
        });
    }

    /** Those who go by the clock with others, not with a machine; and those whose rounds are on a deck. */
    private static final Set<String> ALONE = Set.of("bearer", "guard", "porter", "talker", "sailor", "boatman", "smith's boy");

    /** Whoever works a machine keeps time with it on the third day as on the first, and nobody lets go of their cart. */
    private static void clocks(Cast cast, List<Mover> movers, List<String> out) {
        Timeline.Moment a = new Timeline.Moment();
        Timeline.Moment b = new Timeline.Moment();
        Mover.Pose pose = new Mover.Pose();
        Map<String, Integer> off = new TreeMap<>();
        for (Person p : cast.people) {
            for (double t = 0; t < Clock.DAY && !p.waits && !ALONE.contains(p.role); t += 47.3) {
                p.doings.at(t + 3 * Clock.DAY, b);
                if (!p.role.endsWith("carter")) {
                    p.doings.at(t, a);
                    if (a.y > -1e5 && Math.hypot(a.x - b.x, a.z - b.z) > 0.1) {
                        off.merge(p.role + " is somewhere else three days later, with the machine where it was", 1, Integer::sum);
                    }
                } else if (b.doing == Doing.HAUL && b.into >= 1) {
                    double near = Double.POSITIVE_INFINITY;
                    for (Mover m : movers) {
                        if (m instanceof Machines.Cart) {
                            m.at(t + 3 * Clock.DAY, pose);
                            near = Math.min(near, Math.hypot(pose.x - b.x, pose.z - b.z) + Math.abs(Math.IEEEremainder(pose.yaw - b.yaw, 2 * Math.PI)));
                        }
                    }
                    if (near > 0.1) {
                        off.merge(p.role + " isn't in the shafts of their cart", 1, Integer::sum);
                    }
                }
            }
        }
        off.forEach((k, n) -> out.add(k + ", " + n + " times"));
    }

    /** What is done to something that has its own place, in blocks or moving. */
    private static final Set<Doing> AT_SOMETHING = Set.of(Doing.SAW, Doing.CRANK, Doing.WIND, Doing.UNWIND, Doing.TIP, Doing.SAW_OVER, Doing.SAW_UNDER, Doing.MILK, Doing.HAUL_IN, Doing.PUMP);

    /** Nobody hammers, cuts or turns what isn't there, or is further off than their arms are long. */
    private static void reaches(Cast cast, List<Mover> movers, List<String> out) {
        Timeline.Moment m = new Timeline.Moment();
        Mover.Pose pose = new Mover.Pose();
        Map<String, String> wrong = new TreeMap<>();
        Set<String> seen = new HashSet<>();
        for (Person p : cast.people) {
            for (double t = 1; t < Clock.DAY; t += 2.5) {
                p.doings.at(t, m);
                // A young delver digs in the ground they stand on.
                double reach = p.role.equals("young delver") ? 0 : m.doing.reach();
                if (reach == 0 && !AT_SOMETHING.contains(m.doing) || m.into < 1 || m.y < -1e5 || !seen.add(p.role + m.doing + Math.round(m.x * 8) + "," + Math.round(m.z * 8))) {
                    continue;
                }
                double c = Math.cos(m.yaw);
                double s = Math.sin(m.yaw);
                double far = reach == 0 ? 0.6 : reach + 0.3;
                boolean there = false;
                for (double ahead = 0.15; ahead <= far && !there; ahead += 0.05) {
                    for (double up = m.doing.low(); up <= m.doing.high() && !there; up += 0.125) {
                        there = solid(cast, m.x + c * ahead, m.y + up, m.z + s * ahead);
                    }
                }
                for (int k = 0; k < movers.size() && !there; k++) {
                    Mover o = movers.get(k);
                    o.at(t, pose);
                    if (pose.gone || Math.hypot(pose.x - m.x, pose.z - m.z) > o.reach + 1) {
                        continue;
                    }
                    // Any of it, whichever way it is tilted, about where their hands are.
                    for (double ahead = 0.15; ahead <= far + 0.1 && !there; ahead += 0.05) {
                        double x = m.x + c * ahead - pose.x;
                        double z = m.z + s * ahead - pose.z;
                        double ax = (x * Math.cos(pose.yaw) + z * Math.sin(pose.yaw)) * 4 + o.pivotX;
                        double az = (-x * Math.sin(pose.yaw) + z * Math.cos(pose.yaw)) * 4 + o.pivotZ;
                        there = ax > -1 && ax < pose.model.sizeX + 1 && az > -1 && az < pose.model.sizeZ + 1 && m.y + (m.doing == Doing.SAW_UNDER ? 2 : 1.4) > pose.y - o.pivotY / 4
                                && m.y + 0.2 < pose.y + (pose.model.sizeY - o.pivotY) / 4;
                    }
                }
                if (!there && cast.tied.stream().noneMatch(g -> Math.hypot(g[0] - m.x, g[2] - m.z) < 0.8)) {
                    wrong.putIfAbsent(p.role + " " + m.doing + " with nothing there" + (System.getProperty("moved") != null ? String.format(" %.1f, %.1f", m.x, m.z) : ""),
                            String.format("%.2f, %.1f, %.2f at %.0f s", m.x, m.y, m.z, t));
                }
            }
        }
        wrong.forEach((k, v) -> out.add(k + ": " + v));
    }

    /** Those whose seat goes with a boat. */
    private static final Set<String> AFLOAT = Set.of("boatman", "sailor");

    /** Nobody who sits has any of their legs, their back or what they wear in the seat or what is around it. */
    private static void seats(Cast cast, List<Mover> movers, List<String> out) {
        Timeline.Moment m = new Timeline.Moment();
        Mover.Pose pose = new Mover.Pose();
        Actor actor = new Actor();
        Set<String> seen = new HashSet<>();
        for (Person p : cast.people) {
            for (double t = 0; t < Clock.DAY; t += 5) {
                p.doings.at(t, m);
                if (!m.doing.sits() || m.into < 1 || m.y < -1e5 || !seen.add(p.role + Math.round(m.x) + "," + Math.round(m.z) + m.doing) && !AFLOAT.contains(p.role)
                        || AFLOAT.contains(p.role) && t > 60) {
                    continue;
                }
                actor.pose(p.look, 0, 0, 0, m, 0);
                Figure.Mesh mesh = p.figure.mesh(0);
                int[] v = mesh.vertices();
                Map<Integer, Integer> in = new TreeMap<>();
                for (int q = 0; q < v.length; q += 8) {
                    int joint = v[q + 1] >> 16 & 255;
                    if (joint == Look.NECK || joint >= Look.SHOULDER_L && joint <= Look.ELBOW_R || joint >= Look.JOINTS) {
                        continue;
                    }
                    float[] at = new float[3];
                    for (int k = 0; k < 4; k++) {
                        at[0] += mesh.originX() + (v[q + k * 2] & 255) * mesh.cube();
                        at[1] += mesh.originY() + (v[q + k * 2] >> 8 & 255) * mesh.cube();
                        at[2] += mesh.originZ() + (v[q + k * 2] >> 16 & 255) * mesh.cube();
                    }
                    float[] c = p.figure.pivot(joint);
                    Affine a = Cloth.near(actor.at[joint], at[0] / 4, at[1] / 4, at[2] / 4);
                    float dx = at[0] / 4 - c[0];
                    float dy = at[1] / 4 - c[1];
                    float dz = at[2] / 4 - c[2];
                    double x = m.x + a.x + a.ax * dx + a.bx * dy + a.cx * dz;
                    double y = m.y + a.y + a.ay * dx + a.by * dy + a.cy * dz;
                    double z = m.z + a.z + a.az * dx + a.bz * dy + a.cz * dz;
                    // What lies over their knees goes into the edge of a table, where it isn't seen.
                    double ahead = (x - m.x) * Math.cos(m.yaw) + (z - m.z) * Math.sin(m.yaw);
                    if (joint == Look.SKIRT && ahead > 0.4 && y > m.y + 0.4 && y < m.y + 0.95) {
                        continue;
                    }
                    // Pressed on it is well enough.
                    double fx = Math.cos(m.yaw) * PRESSED;
                    double fz = Math.sin(m.yaw) * PRESSED;
                    if (y > m.y + 0.05 && filled(cast, movers, pose, t, x, y + PRESSED, z) && filled(cast, movers, pose, t, x + fx, y, z + fz) && filled(cast, movers, pose, t, x - fx, y, z - fz)) {
                        in.merge(joint, 1, Integer::sum);
                    }
                }
                // The hem of a coat, or a thick boot, may brush the leg of a table; and shins that bend backwards the bench.
                int brushes = p.look.outfit != null && p.look.outfit.grown(com.example.abyss.item.Kind.SPRING_SHINS) > 0 ? 130 : 110;
                if (in.values().stream().mapToInt(Integer::intValue).sum() > (cast.map.seats.stream().anyMatch(s -> Math.hypot(s.x() - m.x, s.z() - m.z) < 0.5) ? brushes : 70)) {
                    out.add(String.format("%s sits in something at %.1f, %.1f, %.1f, %s: joints %s", p.role, m.x, m.y, m.z, m.doing, in));
                }
            }
        }
    }

    /** Blocks one may be pressed into what one sits on. */
    private static final double PRESSED = 0.035;

    /** Whether there is something at a place: of the world, or of a boat. */
    private static boolean filled(Cast cast, List<Mover> movers, Mover.Pose pose, double t, double x, double y, double z) {
        if (solid(cast, x, y, z)) {
            return true;
        }
        for (Mover b : movers) {
            if (!(b instanceof Ships.Boat) && !(b instanceof Ships.Ship)) {
                continue;
            }
            b.at(t, pose);
            if (pose.gone || Math.hypot(x - pose.x, z - pose.z) > b.reach) {
                continue;
            }
            double c = Math.cos(pose.yaw);
            double s = Math.sin(pose.yaw);
            double ax = (x - pose.x) * c + (z - pose.z) * s;
            double az = -(x - pose.x) * s + (z - pose.z) * c;
            if (Mover.solid(pose.model, (int) Math.floor(ax * 4 + b.pivotX), (int) Math.floor((y - pose.y) * 4 + b.pivotY), (int) Math.floor(az * 4 + b.pivotZ))) {
                return true;
            }
        }
        return false;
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
            c.at(0, pose);
            String first = pose.x + " " + pose.y + " " + pose.z + " " + pose.yaw;
            for (double t = 0; t < Clock.DAY; t += 0.67) {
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
                out.add("cart " + n + " is in something " + in / 36 + "% of the time: " + where + " starting at " + first);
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
        p.ground = new Decks(movers, new Clock(), 0);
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
