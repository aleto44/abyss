package com.example.abyss.core;

import com.example.abyss.console.Commands;
import com.example.abyss.entity.Player;
import com.example.abyss.mob.Called;
import com.example.abyss.mob.Pit;
import com.example.abyss.mob.Swarms;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** {@code /creature}: takes whoever wants to see one to where it lives, with nothing between them and it. */
final class CreatureCommand {

    private static final int S = VoxelData.SIZE;

    private CreatureCommand() {
    }

    static void add(Commands commands, AbyssGame game) {
        commands.add("creature", List.of("creatures"), "/creature <name> [next]",
                "Takes you to where the nearest of a kind lives, flying (next: to the one after it). Without a name it says who lives near you.",
                (args, out) -> {
                    Player p = game.player();
                    Pit pit = game.hands().play.pit();
                    if (pit == null) {
                        throw new Commands.UsageException("There are no creatures here.");
                    }
                    if (args.isEmpty()) {
                        List<String> near = pit.homes(p.x, p.y, p.z, 400, 250).stream().sorted(Comparator.comparingDouble(h -> far(h, p.x, p.y, p.z)))
                                .map(h -> String.format(Locale.ROOT, "%s (%.0f)", h.kind().toLowerCase(Locale.ROOT), far(h, p.x, p.y, p.z))).distinct().limit(14).toList();
                        out.info(near.isEmpty() ? "Nobody lives near here." : "Near here, and how far: " + String.join(", ", near));
                        out.info("All: " + String.join(", ", Called.NAMES.keySet()));
                        return;
                    }
                    String kind = Called.kind(args.getFirst());
                    if (kind == null) {
                        throw new Commands.UsageException("There is no such creature. There are: " + String.join(", ", Called.NAMES.keySet()));
                    }
                    GameCommands.Spot to = switch (kind) {
                        case "risers" -> new GameCommands.Spot(120, risersNow(game), 0, 180, 0);
                        case "sweeps" -> {
                            double[] at = pit.swarms().sits(0, game.air().age(), game.air().time());
                            double r = Math.max(1, Math.hypot(at[0], at[2]));
                            yield looking(at[0] - at[0] / r * 40, at[1] + 6, at[2] - at[2] / r * 40, at[0], at[1], at[2]);
                        }
                        default -> home(pit, kind, p.x, p.y, p.z, args.size() > 1, game.seed());
                    };
                    if (to == null) {
                        out.info("None of them lives in this abyss.");
                        return;
                    }
                    GameCommands.go(game, to);
                    out.info(switch (kind) {
                        case "risers" -> "They go up at dusk and down at dawn: /time dusk.";
                        case "sweeps" -> "They sit there until just before the wind turns: /breath warning.";
                        default -> "Somewhere just ahead of you. Give it a moment to load. Nothing minds you while you fly: /fly off, and you are there.";
                    });
                }, before -> before.isEmpty() ? List.copyOf(Called.NAMES.keySet()) : List.of("next"));
    }

    /** The height most of them are at now, or would be at dusk. */
    private static double risersNow(AbyssGame game) {
        double hour = game.air().hour();
        double best = -3000;
        for (double y = -900; y > -4200; y -= 50) {
            if (Swarms.thick(y, hour) > Swarms.thick(best, hour)) {
                best = y;
            }
        }
        return best;
    }

    private static double far(Pit.Seen h, double x, double y, double z) {
        return Math.sqrt((h.x() - x) * (h.x() - x) + (h.y() - y) * (h.y() - y) + (h.z() - z) * (h.z() - z));
    }

    static GameCommands.Spot home(Pit pit, String kind, double x, double y, double z, boolean next, long seed) {
        List<Pit.Seen> all = new ArrayList<>();
        for (Layer l : Layer.values()) {
            if (l != Layer.SURFACE && l != Layer.THE_SOURCE) {
                // In the middle of the shaft there is no way that is nearest to a ledge.
                all.addAll(pit.homes(l.getYStart() > -1500 && Math.hypot(x, z) < 1 ? 300 : x, (l.getYStart() + l.getYEnd()) / 2.0, z, l.getYStart() > -1500 ? 1700 : 9000, 3000).stream().filter(h -> h.kind().equals(kind)).toList());
            }
        }
        all = all.stream().distinct().sorted(Comparator.comparingDouble(h -> far(h, x, y, z))).toList();
        if (all.isEmpty()) {
            return null;
        }
        Blocks blocks = new Blocks(seed);
        // Some places can't be seen into from anywhere: the next one, then.
        int from = next && all.size() > 1 ? 1 : 0;
        for (int i = from; i < Math.min(all.size(), from + 4); i++) {
            Pit.Seen h = all.get(i);
            GameCommands.Spot s = before(blocks, h, kind);
            if (s != null) {
                return s;
            }
        }
        Pit.Seen h = all.get(from);
        return looking(h.x() + 8, h.y() + 6, h.z(), h.x(), h.y(), h.z());
    }

    private static double off(String kind) {
        return switch (kind) {
            case "STILTWALKER", "OLDONE" -> 95;
            case "LEAFWHALE", "LOGBACK", "UNDERSHADOW" -> 34;
            case "GLIDERS", "KITES", "NETSPINNER", "LISTENER", "FLOATERS", "PODFALL" -> 20;
            default -> 12;
        };
    }

    /** Somewhere with room, from where nothing is in the way. */
    private static GameCommands.Spot before(Blocks b, Pit.Seen h, String kind) {
        double off = off(kind);
        double in = Math.atan2(-h.z(), -h.x());
        double y = h.y() + 1.2;
        GameCommands.Spot best = null;
        double most = -1e9;
        for (double d = off; d > 4; d *= 0.72) {
            for (int i = 0; i < 24; i++) {
                double a = in + (i % 2 == 0 ? 1 : -1) * (i + 1) / 2 * 0.26;
                for (double up : new double[]{0.25, 0.05, 0.6, -0.4}) {
                    double x = h.x() + Math.cos(a) * d;
                    double z = h.z() + Math.sin(a) * d;
                    double at = y + d * up;
                    if (b.solid(x, at, z) || b.solid(x, at + 1.6, z)) {
                        continue;
                    }
                    double clear = 0;
                    for (double s = 1; s < d; s += 0.7) {
                        if (b.solid(x + (h.x() - x) * s / d, at + (y - at) * s / d, z + (h.z() - z) * s / d)) {
                            break;
                        }
                        clear = s;
                    }
                    double score = -(d - clear) * 3 - Math.abs(d - off) * 0.5 - i * 0.1;
                    if (score > most && d - clear < 5) {
                        most = score;
                        best = looking(x, at, z, h.x(), y, h.z());
                    }
                }
            }
        }
        return best;
    }

    private static GameCommands.Spot looking(double x, double y, double z, double tx, double ty, double tz) {
        return new GameCommands.Spot(x, y, z, (float) Math.toDegrees(Math.atan2(tz - z, tx - x)), (float) Math.toDegrees(Math.atan2(ty - y - 1.6, Math.hypot(tx - x, tz - z))));
    }

    /** What is there before the world has loaded it. */
    private static final class Blocks {

        private final ProceduralGenerator made;
        private final Map<Long, VoxelData> chunks = new HashMap<>();

        Blocks(long seed) {
            made = new ProceduralGenerator(seed);
        }

        boolean solid(double x, double y, double z) {
            int bx = (int) Math.floor(x);
            int by = (int) Math.floor(y);
            int bz = (int) Math.floor(z);
            int cx = Math.floorDiv(bx, S);
            int cy = Math.floorDiv(by, S);
            int cz = Math.floorDiv(bz, S);
            VoxelData d = chunks.computeIfAbsent((long) cx << 42 ^ (long) (cy & 0xFFFFF) << 21 ^ cz & 0x1FFFFF, k -> made.generateChunk(cx, cy, cz));
            return VoxelType.isSolid(d.getType(Math.floorMod(bx, S), Math.floorMod(by, S), Math.floorMod(bz, S)).id());
        }
    }
}
