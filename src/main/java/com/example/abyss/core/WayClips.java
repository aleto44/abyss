package com.example.abyss.core;

import com.example.abyss.core.ClipRecorder.Clip;
import com.example.abyss.core.ClipRecorder.Step;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.play.Play;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.gen.places.Elsewhere;
import com.example.abyss.world.gen.places.Place;

import java.util.List;
import java.util.Optional;

/**
 * Clips of the ways that lead somewhere else ({@link ClipRecorder}): in at the old hut's door, a look round the room and out again, through their own eyes and
 * from behind, and down through a puddle into the pool under it and up again. Whether one notices where the one place ends and the other begins shows only so.
 */
final class WayClips {

    static final List<String> NAMES = List.of("hut-through", "hut-through-behind", "puddle-through");

    private WayClips() {
    }

    static Optional<Clip> of(String name) {
        if (!NAMES.contains(name)) {
            return Optional.empty();
        }
        ProceduralGenerator generator = new ProceduralGenerator(AbyssGame.SEED);
        if (name.startsWith("puddle")) {
            Place puddle = Elsewhere.puddles(AbyssGame.SEED, Layer.FOREST_DEPTHS, generator).getFirst();
            return Optional.of(Clip.at(name, List.of(Step.stand(1), Step.walk(0.42f), Step.stand(3.5f), Step.look(1.5f, 30, 80), Step.stand(1),
                    Step.stand(7).up(), Step.walk(0.8f).up(), Step.walk(0.5f), Step.stand(1)), site(Elsewhere.gate(puddle), puddle.facing, 1.7, 0.4, -42)));
        }
        Place hut = Elsewhere.huts(AbyssGame.SEED, Layer.FOREST_DEPTHS, generator).getFirst();
        Clip clip = Clip.at(name, List.of(Step.stand(1), Step.walk(1.5f), Step.stand(0.8f), Step.look(3, 60, 0), Step.stand(0.5f), Step.walk(1.8f), Step.stand(1)),
                site(Elsewhere.gate(hut), hut.facing, 2.6, 0.4, -4));
        return Optional.of(name.endsWith("-behind") ? clip.fromBehind() : clip);
    }

    /** Before a way in, so many blocks off and a little over the ground, looking at it. */
    private static float[] site(Place.Moving gate, double facing, double off, double up, float pitch) {
        return new float[]{(float) (gate.x() + off * Math.cos(facing)), (float) (gate.y() + up), (float) (gate.z() + off * Math.sin(facing)), (float) Math.toDegrees(facing) + 180, pitch, 1};
    }

    /** What happens in one besides the script: they have their lamp with them. */
    static void act(Clip clip, int frame, Play play, Air air) {
        if (NAMES.contains(clip.name()) && frame <= 0) {
            air.day.hold(10, false);
            play.own.hand = new Item(Kind.LAMP);
        }
    }
}
