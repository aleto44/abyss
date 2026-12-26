package com.example.abyss.world.gen.roots;

import com.example.abyss.world.gen.GridGenerator;

/**
 * How dead wood breaks, the way the Hollow's stump does ({@link HollowTree}), for the other broken
 * ends: one side standing tall where the wood held, a lesser stand across from it, broken low
 * between; snapped in slats along the rim, each at its own height; now and then a section fallen
 * away; and splinters along the edge. All from a hash, so nothing is stored.
 */
public final class BrokenEnd {

    private BrokenEnd() {
    }

    /**
     * How tall the end stands at angle a, as a share of its tallest (0.06 to 1), with
     * {@code slats} slats round it.
     */
    public static float height(int seed, float a, int slats) {
        float tall = GridGenerator.unit(seed, 0) * 6.2832f;
        float other = tall + 2.2f + 0.8f * GridGenerator.unit(seed, 8);
        float envelope = 0.22f + 0.78f * lobe(a, tall, 1.2f) + 0.3f * lobe(a, other, 0.7f);
        int cell = Math.floorMod((int) Math.floor(a / 6.2832f * slats), slats);
        int h = GridGenerator.mix(seed, cell);
        float slat = GridGenerator.unit(h, 0);
        float jag = 0.35f * ((float) Math.sin(3f * a + 6.2832f * GridGenerator.unit(seed, 16)) / 2f
                + (float) Math.sin(5f * a + 6.2832f * GridGenerator.unit(seed, 24)) / 3f
                + (float) Math.sin(8f * a + 6.2832f * GridGenerator.unit(seed ^ 0x51, 0)) / 4f);
        float v = envelope * (0.55f + 0.45f * slat) * (1f + jag);
        if (GridGenerator.unit(h, 16) < 0.08f) {
            // A section fallen away.
            v *= 0.4f;
        }
        return Math.max(0.06f, Math.min(1f, v));
    }

    /** The angle of the cleft at the foot: under the tall side's flank. */
    static float cleft(int seed) {
        return GridGenerator.unit(seed, 0) * 6.2832f + 0.55f;
    }

    /**
     * How far below the rim a splinter of the edge ends, at angle a, {@code depth} into the wall
     * from its inside face, round a wall {@code in} from the middle; {@code scale} the longest.
     */
    static float splinter(int seed, float a, float in, float depth, float scale) {
        int arc = (int) Math.floor(a * in / 2.5f);
        int band = (int) Math.floor(depth / 3f);
        float u = GridGenerator.unit(GridGenerator.mix(seed ^ 0x5A1, arc * 31 + 7, band), 0);
        return scale * (u * u * u + 0.2f * u);
    }

    /** Whether a crack along the grain runs through (arc round, along the grain), 2 wide and ~40 long. */
    public static boolean crack(int seed, float arc, float along, float chance) {
        int c = (int) Math.floor(arc / 2f);
        int s = (int) Math.floor(along / 40f + GridGenerator.unit(GridGenerator.mix(seed, c), 0));
        return GridGenerator.unit(GridGenerator.mix(seed ^ 0xC4A, c, s), 8) < chance;
    }

    /** 1 at angle c, falling smoothly to 0 at {@code half} either side. */
    static float lobe(float a, float c, float half) {
        float d = angle(a, c) / half;
        return d >= 1f ? 0f : 0.5f + 0.5f * (float) Math.cos(Math.PI * d);
    }

    /** The angle between a and b, 0 to pi. */
    static float angle(float a, float b) {
        return (float) Math.abs(Math.IEEEremainder(a - b, Math.PI * 2));
    }
}
