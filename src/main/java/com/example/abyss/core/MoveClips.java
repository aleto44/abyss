package com.example.abyss.core;

import com.example.abyss.core.ClipRecorder.Clip;
import com.example.abyss.core.ClipRecorder.Step;
import com.example.abyss.item.Device;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.play.Play;
import com.example.abyss.world.World;
import com.example.abyss.world.gen.island.TownMap;
import com.example.abyss.world.voxel.VoxelType;

import java.util.List;
import java.util.Optional;

/**
 * The clips in which a player shows how a body moves ({@link ClipRecorder}), filmed from beside them: on foot, jumping,
 * on a rope and on a wall, flying, and gliding down to the sea to swim.
 */
final class MoveClips {

    static final List<String> NAMES = List.of("move-walk", "move-jump", "move-climb", "move-fly", "move-land", "move-swim", "move-roll", "iron-roll", "iron-water", "quilt-water");

    /** Round here, on the meadow by the shaft's lip, the levellest way for so many blocks is looked for. */
    private static final int X = -440;
    private static final int Y = 90;
    private static final int Z = 1010;
    private static final int AROUND = 44;
    private static final int LANE = 44;
    /** Before the start of the climbing: a rope on this side, a wall on that one. */
    private static final int TALL = 12;

    private MoveClips() {
    }

    private static Step go(double seconds, float forward, float strafe) {
        return new Step((float) seconds, forward, strafe, false, false, 0);
    }

    private static Step run(double seconds, float turn) {
        return new Step((float) seconds, 1, 0, false, true, turn);
    }

    private static Step walk(double seconds, float turn) {
        return new Step((float) seconds, 1, 0, false, false, turn);
    }

    private static Step jump(double seconds, float forward, boolean sprint) {
        return new Step((float) seconds, forward, 0, true, sprint, 0);
    }

    static Optional<Clip> of(String name) {
        return Optional.ofNullable(switch (name) {
            case "move-walk" -> Clip.at(name, List.of(
                    Step.stand(1.5f), walk(2.6, 0), Step.stand(1), walk(1.2, 0), walk(1.2, 100), run(2.6, 0), Step.stand(1.2f),
                    go(1.2, -1, 0), go(1, 0, 1), Step.stand(1.5f)),
                    X, Y, Z, 30, 0, 1).filmed(80, -8, 4.2f, 3);
            case "move-jump" -> Clip.at(name, List.of(
                    Step.stand(0.8f), jump(0.1, 0, false), Step.stand(1.6f), walk(0.9, 0), jump(0.1, 1, false), walk(1.3, 0), run(0.8, 0), jump(0.1, 1, true), run(1.4, 0),
                    Step.stand(0.8f), Step.stand(0.05f).flies(true), Step.stand(0.9f).up(), Step.stand(0.05f).flies(false), Step.stand(2.4f)),
                    X, Y, Z, 30, 0, 1).filmed(80, -8, 4.6f, 3);
            case "move-climb" -> Clip.at(name, List.of(
                    Step.stand(0.4f), walk(0.45, 0), jump(2.6, 0, false), Step.stand(1.2f), Step.stand(0.7f).down(), jump(0.7, 0, false), Step.stand(0.4f),
                    // Round to the wall, and up it, along it and down.
                    new Step(0.6f, 1, 0, false, false, 0), Step.stand(0.9f), walk(0.75, 0), jump(0.3, 1, false), jump(2.2, 1, false), jump(1, 0, false),
                    new Step(1, 0, 1, true, false, 0), new Step(1, 0, -1, true, false, 0), jump(1, -1, false), Step.stand(1)),
                    X, Y, Z, 0, 0, 1).filmed(62, -4, 5, 0);
            case "move-fly" -> Clip.at(name, List.of(
                    Step.stand(0.6f), jump(0.1, 0, false), Step.stand(0.25f), Step.stand(0.05f).flies(true), Step.stand(1).up(), Step.stand(2),
                    walk(2, 0), run(2, 0), run(1.2, 70), run(1.2, -70), run(0.5, 0), Step.stand(1.8f),
                    Step.stand(1).up(), Step.stand(0.7f), go(1.2, -1, 0), Step.stand(0.5f), go(1, 0, 1), Step.stand(0.6f), Step.stand(1).down(), Step.stand(0.8f),
                    walk(1, 0), new Step(0.05f, 1, 0, false, false, 0).flies(false), Step.stand(2.2f)),
                    X, Y, Z, 0, 0, 1).filmed(75, -6, 5, 0);
            case "move-land" -> Clip.at(name, List.of(
                    // Out of flying onto their feet: straight down, on their way, and by letting go of it up there.
                    Step.stand(0.4f), Step.stand(0.05f).flies(true), Step.stand(0.5f).up(), Step.stand(0.5f), Step.stand(1).down(), Step.stand(0.6f),
                    Step.stand(0.4f).up(), walk(0.5, 0), walk(0.7, 0).down(), Step.stand(1),
                    Step.stand(0.4f).up(), walk(0.5, 0), new Step(0.05f, 1, 0, false, false, 0).flies(false), walk(1.6, 0), Step.stand(1)),
                    X, Y, Z, 0, 0, 1).filmed(75, -6, 4.6f, 0);
            case "move-roll" -> Clip.at(name, List.of(
                    // Crouching and going on like that; a roll from standing, one out of a hop and a run; and three in a row, the last a stumble.
                    Step.stand(0.6f), Step.stand(1).down(), walk(1.6, 0).down(), Step.stand(0.8f), go(1.2, 0, 0).rolls(), Step.stand(0.6f),
                    walk(0.6, 0), jump(0.1, 1, false), walk(0.1, 0), walk(1.6, 0).rolls(), run(0.7, 0), run(0.7, 0).rolls(), run(0.7, 0).rolls(), run(1.3, 0).rolls(), Step.stand(1)),
                    X, Y, Z, 30, 0, 1).filmed(80, -8, 4.2f, 0);
            // The same roll as anybody's, and then in plates; and into the sea in them, with all they have against it.
            case "iron-roll" -> Clip.at(name, List.of(
                    Step.stand(0.5f), run(1, 0), run(0.8, 0).rolls(), run(1.6, 0), walk(1.2, 0).rolls(), Step.stand(1)),
                    X, Y, Z, 30, 0, 1).filmed(80, -8, 4.2f, 0);
            case "iron-water", "quilt-water" -> {
                TownMap map = TownMap.of(AbyssGame.SEED);
                double dx = map.site.mooring().x() - map.site.quay().x();
                double dz = map.site.mooring().z() - map.site.quay().z();
                double d = Math.hypot(dx, dz);
                yield Clip.at(name, name.startsWith("quilt") ? List.of(Step.stand(1), jump(2, 1, false), Step.stand(2), jump(3, 1, false), Step.stand(3)) : List.of(Step.stand(1), walk(1.5, 0), jump(4, 1, false), Step.stand(1), walk(3, 0)),
                        (float) (map.site.mooring().x() + dx / d * 40), 4, (float) (map.site.mooring().z() + dz / d * 40),
                        (float) Math.toDegrees(Math.atan2(dz, dx)), 0, 1).filmed(70, -9, 4.6f, 0);
            }
            case "move-swim" -> {
                TownMap map = TownMap.of(AbyssGame.SEED);
                double dx = map.site.mooring().x() - map.site.quay().x();
                double dz = map.site.mooring().z() - map.site.quay().z();
                double d = Math.hypot(dx, dz);
                yield Clip.at(name, List.of(
                        walk(0.2, 0), jump(3, 1, false), jump(1.4, 1, false).turns(35), jump(1.4, 1, false).turns(-35), jump(3.2, 1, false), Step.stand(1.5f),
                        walk(2.2, 0), run(2, 0), Step.stand(1.6f), Step.stand(1.2f).down(), walk(1.2, 0).down(), walk(1, 0), Step.stand(1.5f)),
                        (float) (map.site.mooring().x() + dx / d * 40), 30, (float) (map.site.mooring().z() + dz / d * 40),
                        (float) Math.toDegrees(Math.atan2(dz, dx)), 0, 1).filmed(70, -9, 4.6f, 0);
            }
            default -> null;
        });
    }

    /**
     * Sets up what a clip needs, once the place is there: stands the player on the ground, builds what they climb, and has them wear what
     * they do it with.
     */
    static void prepare(Clip clip, World world, Play play) {
        if (DelverClips.ours(clip)) {
            return; // as the place is
        }
        if (clip.name().startsWith("iron-") || clip.name().startsWith("quilt-")) {
            play.own.clothe(new Item(clip.name().startsWith("iron-") ? Kind.PLATES : Kind.QUILT));
            if (clip.name().endsWith("-water")) {
                return;
            }
        }
        if (clip.name().equals("move-swim")) {
            play.own.putOn(Kind.GLIDER_MEMBRANE, -1e6);
            return;
        }
        float[] at = clip.site();
        level(world, at);
        int x = (int) Math.floor(at[0]);
        int y = (int) at[1];
        int z = (int) Math.floor(at[2]);
        if (clip.name().equals("move-climb")) {
            at[3] = 0; // straight at the wall
            play.own.putOn(Kind.LIMPET_GRIP, -1e6);
            for (int dx = -4; dx <= 9; dx++) {
                for (int dz = -5; dz <= 5; dz++) {
                    for (int k = 0; k < TALL + 4; k++) {
                        boolean wall = dx >= 6 && dx <= 7 && Math.abs(dz) <= 3 && k < TALL - 3;
                        world.setBlock(x + dx, y + k, z + dz, wall ? VoxelType.STONE : VoxelType.AIR);
                    }
                    world.setBlock(x + dx, y - 1, z + dz, VoxelType.STONE);
                }
            }
            play.devices.add(new Device(new Item(Kind.ENDLESS_ROPE), x + 2.5, y + TALL - 1, z + 0.5, 0, -9e3, y));
        }
    }

    /** Moves a place to where the levellest way near it begins, looking along it. */
    private static void level(World world, float[] at) {
        double best = 1e9;
        int cx = (int) at[0];
        int cz = (int) at[2];
        for (int x = cx - AROUND; x <= cx + AROUND; x += 6) {
            for (int z = cz - AROUND; z <= cz + AROUND; z += 6) {
                for (int d = 0; d < 360; d += 30) {
                    double cos = Math.cos(Math.toRadians(d));
                    double sin = Math.sin(Math.toRadians(d));
                    int start = ground(world, x, z);
                    int was = start;
                    double rough = 0;
                    for (int s = -3; s <= LANE && rough < best; s++) {
                        for (int side = -3; side <= 3; side += 3) {
                            int g = ground(world, (int) Math.floor(x + cos * s - sin * side), (int) Math.floor(z + sin * s + cos * side));
                            rough += Math.abs(g - was) + (Math.abs(g - was) > 1 ? 20 : 0);
                            was = side == 0 ? g : was;
                        }
                    }
                    if (rough < best) {
                        best = rough;
                        at[0] = x + 0.5f;
                        at[1] = start;
                        at[2] = z + 0.5f;
                        at[3] = d;
                    }
                }
            }
        }
    }

    private static int ground(World world, int x, int z) {
        int y = 140;
        while (y > 0 && !VoxelType.isSolid(world.getBlock(x, y, z))) {
            y--;
        }
        return y + 1;
    }
}
