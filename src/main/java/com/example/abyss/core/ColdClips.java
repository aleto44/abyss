package com.example.abyss.core;

import com.example.abyss.core.ClipRecorder.Clip;
import com.example.abyss.core.ClipRecorder.Step;
import com.example.abyss.entity.Player;
import com.example.abyss.item.Injuries;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.life.Footing;
import com.example.abyss.play.Play;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Clips of what cold does to a body, and of what mends one ({@link ClipRecorder}), each through the player's own eyes ({@code -eyes}) and from
 * behind them: the same way run warm and then freezing, and Mending Thread and Mending Hands at work.
 */
final class ColdClips {

    static final List<String> NAMES = List.of("cold-run", "cold-run-eyes", "mending", "mending-eyes");

    /** When they are put back to where they began, and how long it then takes them to freeze, in seconds. */
    private static final float AGAIN = 6;
    private static final float FREEZES = 5;
    /** When the thread is wound, and when the hands begin. */
    private static final float WINDS = 2.5f;
    private static final float HANDS = 12;

    private ColdClips() {
    }

    static Optional<Clip> of(String name) {
        if (!NAMES.contains(name)) {
            return Optional.empty();
        }
        List<Step> script = new ArrayList<>();
        if (name.startsWith("cold")) {
            script.addAll(way());
            script.add(Step.stand(FREEZES));
            script.addAll(way());
        } else if (name.endsWith("-eyes")) {
            script.add(Step.stand(16));
        } else { // the view goes round them, to where it shows
            script.addAll(List.of(Step.stand(3.6f), Step.look(2, 77, 0), Step.stand(15.4f)));
        }
        Clip clip = Clip.at(name, script, 0, -433, 870, 30, -12, 1);
        return Optional.of(name.endsWith("-eyes") ? clip : clip.fromBehind());
    }

    /** On, to one side and the other, and back towards the camera. {@link #AGAIN} seconds. */
    private static List<Step> way() {
        return List.of(Step.stand(0.8f), new Step(1.1f, 1, 0, false, true, 0), new Step(0.6f, 0, 1, false, false, 0), new Step(0.6f, 0, -1, false, false, 0),
                new Step(0.6f, 0, 1, false, false, 0), new Step(1.3f, -1, 0, false, false, 0), Step.stand(1));
    }

    /** What happens in one besides the script, before frame {@code frame} of it: -1 while the place loads. */
    static void act(Clip clip, int frame, Play play, Player player, Air air, World world) {
        if (!NAMES.contains(clip.name())) {
            return;
        }
        air.day.hold(10, false);
        float t = frame * ClipRecorder.FRAME;
        if (frame <= 0) {
            play.own.hand = null;
            play.own.hooks.clear();
            double ground = Footing.ground(world, clip.site()[0], clip.site()[1], clip.site()[2], 4, 40);
            if (!Double.isNaN(ground)) { // they begin standing, not with a fall
                clip.site()[1] = (float) ground + 0.02f;
            }
            play.own.injuries.clear();
        }
        if (clip.name().startsWith("cold")) {
            if (frame == Math.round(AGAIN / ClipRecorder.FRAME)) {
                player.teleport(clip.site()[0], player.y, clip.site()[2]);
            }
            play.chills(Math.clamp((t - AGAIN) / (FREEZES - 1), 0, 1), 0);
            return;
        }
        Injuries hurt = play.own.injuries;
        float hands = clip.name().endsWith("-eyes") ? HANDS - 5 : HANDS;
        if (frame == 1) {
            hurt.harm(Injuries.Part.LEFT_ARM, 2);
            play.own.hand = new Item(Kind.MENDING_THREAD);
        }
        if (frame == Math.round(WINDS / ClipRecorder.FRAME)) {
            play.use(true, true, player.x, player.y + Player.EYE_HEIGHT, player.z, 1, 0, 0, 1 / 60f);
        }
        if (t > WINDS + 1 && t < hands) {
            hurt.sews(ClipRecorder.FRAME * 6); // seven times as fast as it is
        }
        if (frame == Math.round(hands / ClipRecorder.FRAME)) {
            hurt.clear();
            play.own.putOn(Kind.MENDING_HANDS, -1e9);
            hurt.harm(Injuries.Part.LEFT_ARM, 1);
        }
        if (t > hands + 1) {
            play.holds();
        }
        if (t > hands + 5) { // and on to a leg
            if (hurt.of(Injuries.Part.LEFT_ARM) != Injuries.State.FINE) {
                hurt.heal(Injuries.Part.LEFT_ARM, 3);
                hurt.harm(Injuries.Part.RIGHT_LEG, 1);
            }
        }
    }
}
