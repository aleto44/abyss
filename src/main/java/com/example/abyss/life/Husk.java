package com.example.abyss.life;

import com.example.abyss.item.Kind;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** The skin somebody has stepped out of: their own shape, pale as paper and half seen through, standing as they stood until something touches it. */
public final class Husk {

    private final CompletableFuture<Outfit.Body> made;
    private int[] pale;
    private final Stance stance = new Stance();

    /**
     * @param grown what had grown into them: it is in the skin as well
     * @param step  where in their walk they were, radians, and how much of it showed
     */
    public Husk(Map<Kind, Float> grown, float yaw, float step, float pace, float low) {
        Outfit o = Outfit.player(grown, -1, null, null);
        o.grown.remove(Kind.PASSENGER); // that one goes with them
        made = CompletableFuture.supplyAsync(o::figure);
        stance.yaw = yaw;
        stance.step = step;
        stance.pace = Math.min(0.9f, pace);
        stance.low = low;
        stance.nod = 0.25f;
    }

    /** Waits until it is there to be seen: for pictures. */
    public void now() {
        made.join();
    }

    private static int pale(int c) {
        float l = (0.3f * (c >> 16 & 255) + 0.55f * (c >> 8 & 255) + 0.15f * (c & 255)) / 255;
        l = 0.25f + 0.75f * (float) Math.sqrt(l);
        int r = Math.round(0xf4 * l);
        int g = Math.round(0xe6 * l);
        int b = Math.round(0xc8 * l);
        return Sculpt.glow(r << 16 | g << 8 | b, 0);
    }

    /** @param falls how far it has sunk down, 0 to 1 */
    public void show(Stage stage, float x, float y, float z, float falls, float open) {
        if (!made.isDone()) {
            return;
        }
        Outfit.Body b = made.join();
        if (pale == null) {
            int[] c = b.figure.colours();
            pale = new int[c.length];
            for (int i = 0; i < c.length; i++) {
                pale[i] = pale(c[i]);
            }
        }
        stance.low = Math.max(stance.low, falls);
        stance.fallen = Math.max(0, falls * 1.6f - 0.6f);
        stance.bent = falls;
        stage.fade(0.28f + 0.6f * falls);
        Puppet.put(stage, b.look, b.figure, pale, stance, null, List.of(), 0, x, y, z, open);
        stage.fade(0);
    }
}
