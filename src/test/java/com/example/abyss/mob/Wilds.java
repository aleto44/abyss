package com.example.abyss.mob;

import com.example.abyss.life.Footing;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.voxel.VoxelData;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.IntStream;

/**
 * The real abyss below the forest, as far as somebody can see who hangs there quietly near where creatures live. It counts what must not happen to those that live
 * there (nobody at home, creatures in the rock, on air, stuck, dying by themselves) and what they do.
 */
final class Wilds extends Arena {

    private static final int WIDE = 3;
    private static final int HIGH = 3;
    /** Those that go through rock, or are part of it. */
    private static final Set<Home.Kind> IN_ROCK = EnumSet.of(Home.Kind.KNOCKER, Home.Kind.BORERS, Home.Kind.SEAMSNAKE, Home.Kind.FALSESHELF, Home.Kind.VENTWORMS, Home.Kind.HOLDFASTS, Home.Kind.LIMPETS, Home.Kind.PODFALL, Home.Kind.OLDONE, Home.Kind.TUMBLERS);
    /** Those that stand on something, unless they fall or leap. */
    private static final Set<Home.Kind> ON_GROUND = EnumSet.of(Home.Kind.KNOCKER, Home.Kind.ISLEHOPPERS, Home.Kind.HEELERS, Home.Kind.TRUNDLERS, Home.Kind.GLASSCRABS, Home.Kind.KETTLEBACK, Home.Kind.VENTWORMS);
    private static final Set<String> IN_THE_AIR = Set.of("LEAP", "LEAPS", "HANGS", "CLINGS", "FALLS", "LISTENS");

    private final Set<Long> there = new HashSet<>();
    private final ThreadLocal<ProceduralGenerator> generators;

    final Map<String, Integer> odd = new TreeMap<>();
    final Map<String, Integer> does = new TreeMap<>();
    /** Half seconds of each kind that were looked at. */
    final Map<Home.Kind, Integer> looked = new TreeMap<>();
    final List<String> told = new ArrayList<>();

    Wilds(long seed) {
        super(seed, 0);
        generators = ThreadLocal.withInitial(() -> new ProceduralGenerator(seed));
        generators.get();
        breath = -1;
        rope = false;
        pit.natural();
    }

    /** The homes of a layer by who lives there. */
    Map<Home.Kind, List<Home>> homes(Layer layer) {
        Map<Home.Kind, List<Home>> all = new TreeMap<>();
        for (Home h : pit.dens.of(layer).join()) {
            all.computeIfAbsent(h.kind(), k -> new ArrayList<>()).add(h);
        }
        return all;
    }

    private void loads() {
        int cx = Math.floorDiv((int) one.x, S);
        int cy = Math.floorDiv((int) one.y, S);
        int cz = Math.floorDiv((int) one.z, S);
        List<int[]> need = new ArrayList<>();
        for (int x = cx - WIDE; x <= cx + WIDE; x++) {
            for (int z = cz - WIDE; z <= cz + WIDE; z++) {
                for (int y = cy - HIGH; y <= cy + HIGH; y++) {
                    if (there.add((long) x << 42 ^ (long) (y & 0xFFFFF) << 21 ^ z & 0x1FFFFF)) {
                        need.add(new int[]{x, y, z});
                    }
                }
            }
        }
        IntStream.range(0, need.size()).parallel().mapToObj(i -> {
            int[] c = need.get(i);
            VoxelData made = generators.get().generateChunk(c[0], c[1], c[2]);
            return Chunk.fromBlocks(c[0], c[1], c[2], made.getBlocks(), made.fine().finish(made.getBlocks()));
        }).toList().forEach(world::putChunk);
    }

    /** Hangs so far from a home, on the side the open shaft is, for a while. */
    void visit(Home first, double off, double seconds) {
        Home h = pit.dens.now(first); // some are always on their way
        double r = Math.max(1, Math.hypot(h.x(), h.z()));
        one.x = h.x() - h.x() / r * off;
        one.z = h.z() - h.z() / r * off;
        one.y = h.y() + 3;
        one.vx = one.vz = 0;
        one.way = Quarry.Way.AIR;
        loads();
        boolean came = false;
        for (int i = 0; i < seconds * 2; i++) {
            run(0.5);
            came |= pit.mobs().stream().anyMatch(m -> m.home.key() == h.key());
            for (Mob m : List.copyOf(pit.mobs())) {
                looks(m);
            }
        }
        for (Mob m : pit.mobs()) {
            if (m instanceof Heeler && !((Deep) m).abroad && m.home.key() == h.key() && reaches(m) < 400) {
                note(m.home.kind() + " with nowhere to run", m);
            }
        }
        if (!came) {
            odd.merge(h.kind() + " nobody home", 1, Integer::sum);
            told.add(String.format(Locale.ROOT, "%s %.0f %.0f %.0f nobody home", h.kind(), h.x(), h.y(), h.z()));
        }
    }

    /** How many blocks of ground it can get to from where it is, as far as 1,000. */
    private int reaches(Mob m) {
        Set<Long> seen = new HashSet<>();
        java.util.ArrayDeque<double[]> next = new java.util.ArrayDeque<>();
        next.add(new double[]{m.x, m.y, m.z});
        while (!next.isEmpty() && seen.size() < 1000) {
            double[] c = next.poll();
            for (int k = 0; k < 4; k++) {
                double x = c[0] + (k == 0 ? 1 : k == 1 ? -1 : 0);
                double z = c[2] + (k == 2 ? 1 : k == 3 ? -1 : 0);
                double g = Footing.ground(world, x, c[1], z, m.steps(), m.drops());
                if (!Double.isNaN(g) && seen.add((long) Math.floor(x) << 32 ^ (long) Math.floor(z) & 0xffffffffL)) {
                    next.add(new double[]{x, g, z});
                }
            }
        }
        return seen.size();
    }

    private void looks(Mob m) {
        if (pit.missing(m.x, m.y, m.z) || !(m instanceof Deep d)) {
            return;
        }
        Home.Kind k = m.home.kind();
        does.merge(k + " " + m.doing(), 1, Integer::sum);
        looked.merge(k, 1, Integer::sum);
        if (m.dead) {
            note(k + " died", m);
            return;
        }
        if (!IN_ROCK.contains(k) && !IN_THE_AIR.contains(m.doing()) && !d.abroad && pit.blocked(m.x, m.y + Math.max(1.05, m.tall() * 0.5), m.z)) {
            note(k + " in the rock", m);
        }
        if (ON_GROUND.contains(k) && !m.falls && !IN_THE_AIR.contains(m.doing()) && !d.abroad && Double.isNaN(Footing.ground(world, m.x, m.y, m.z, 1, 1))) {
            note(k + " on air", m);
        }
        if (m.stuckFor > 5) {
            note(k + " stuck", m);
        }
        if (ON_GROUND.contains(k) && k != Home.Kind.KNOCKER && !m.falls && !IN_THE_AIR.contains(m.doing()) && !d.abroad && !m.canStep()) {
            note(k + " wedged", m);
        }
    }

    private void note(String what, Mob m) {
        if (odd.merge(what, 1, Integer::sum) <= 2) {
            told.add(String.format(Locale.ROOT, "%.0fs %s at %.1f %.1f %.1f (%s), home %.0f %.0f %.0f, falls %b hurt %.0f", age, what, m.x, m.y, m.z, m.doing(), m.home.x(), m.home.y(), m.home.z(), m.falls, m.hurt));
        }
    }
}
