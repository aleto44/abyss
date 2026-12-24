package com.example.abyss.core;

import com.example.abyss.core.ClipRecorder.Clip;
import com.example.abyss.core.ClipRecorder.Step;
import com.example.abyss.entity.Player;
import com.example.abyss.play.Play;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.gen.island.TownMap;
import com.example.abyss.world.gen.island.TownPlan;

import java.util.List;
import java.util.Optional;

/** The clips of light that moves ({@link ClipRecorder}): a torch in the dark, a lantern through the town, and night falling over it. */
final class NightClips {

    static final List<String> NAMES = List.of("night-torch", "night-town", "nightfall");

    private NightClips() {
    }

    static Optional<Clip> of(String name) {
        return Optional.ofNullable(switch (name) {
            // Down in the Forest Depths, without a moon: on with it, a look round, thrown ahead, and after it.
            case "night-torch" -> Clip.at(name, List.of(
                    Step.stand(1), Step.walk(2.4f), Step.look(1.6f, 50, 0), Step.look(1.6f, -50, 0), Step.stand(3), Step.walk(1.6f), Step.stand(1.4f)),
                    0, -433, 870, 30, -10, 1).fromBehind();
            case "night-town" -> {
                TownMap.Building square = TownMap.of(AbyssGame.SEED).all(TownPlan.Kind.SQUARE).getFirst();
                double[] from = square.at(62, 8);
                double[] to = square.at(56, 54);
                yield Clip.at(name, List.of(Step.stand(1), Step.walk(3.5f), Step.look(3, 40, 0), Step.walk(2), Step.look(3, 30, 0)), (float) from[0], square.y() + 0.7f, (float) from[1],
                        (float) Math.toDegrees(Math.atan2(to[1] - from[1], to[0] - from[0])) - 12, -4, 1).fromBehind();
            }
            case "nightfall" -> {
                TownMap.Building square = TownMap.of(AbyssGame.SEED).all(TownPlan.Kind.SQUARE).getFirst();
                double[] at = square.at(56, -30);
                double[] to = square.at(56, 54);
                yield Clip.at(name, List.of(Step.stand(14)), (float) at[0], square.y() + 24, (float) at[1],
                        (float) Math.toDegrees(Math.atan2(to[1] - at[1], to[0] - at[0])), -16);
            }
            default -> null;
        });
    }

    /** What happens in one besides the script, before frame {@code frame} of it. */
    static void act(Clip clip, int frame, Play play, Player player, Air air) {
        switch (clip.name()) {
            case "night-torch" -> {
                air.day.hold(23, true);
                if (frame == 1) {
                    play.lit("torch");
                }
                if (frame == 212) {
                    float pitch = 0.25f;
                    float yaw = (float) Math.toRadians(player.yaw);
                    play.use(true, true, player.x, player.y + Player.EYE_HEIGHT, player.z, (float) (Math.cos(pitch) * Math.cos(yaw)), (float) Math.sin(pitch), (float) (Math.cos(pitch) * Math.sin(yaw)), 1 / 60f);
                }
            }
            case "night-town" -> {
                air.day.hold(22, false);
                if (frame == 1) {
                    play.lit("lamp");
                }
            }
            // Four hours and a half in fourteen seconds.
            case "nightfall" -> air.day.hold(18.2 + frame * 4.5 / (14 * 30), false);
            default -> {
            }
        }
    }
}
