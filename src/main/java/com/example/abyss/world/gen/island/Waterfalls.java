package com.example.abyss.world.gen.island;

import java.util.ArrayList;
import java.util.List;

/**
 * The pit's waterfall sheets as the renderer needs them: where each leaves its lip, which way it
 * pours, and its shape as it falls. The same numbers the generator fills the sheet's
 * {@code WATERFALL} blocks from ({@link IslandWater}), so what is drawn is where the water is.
 */
public final class Waterfalls {

    /** How far a fraying sheet takes to turn to spray, from its bottom up. */
    public static final int FRAY = IslandWater.FRAY;

    /**
     * One sheet. It leaves the lip at ({@code ox}, {@code oz}) at the top of block {@code top},
     * pours along (ux, uz), spans (px, pz) across, and reaches down to block {@code bottom}
     * (landing there, or frayed away if {@code frays}).
     */
    public record Sheet(float ox, float oz, float ux, float uz, float px, float pz, float startHalfWidth,
                        int top, int bottom, boolean frays) {

        /** The sheet's back (wall side), out from the lip, after falling {@code drop} blocks. */
        public float inner(float drop) {
            return IslandWater.Fall.arc(drop);
        }

        /** The sheet's front (pit side), out from the lip, after falling {@code drop} blocks. */
        public float outer(float drop) {
            return IslandWater.Fall.arc(drop) + IslandWater.Fall.thickness(drop);
        }

        /** Half the sheet's width after falling {@code drop} blocks: it spreads. */
        public float halfWidth(float drop) {
            return startHalfWidth + Math.min(7f, drop / 35f);
        }

        /** How fast the sheet moves outwards per block of drop: the slope of {@link #inner}. */
        public float slope(float drop) {
            float d = Math.max(drop, 0.25f);
            return 0.75f * (float) Math.sqrt(d) < 9f ? 0.375f / (float) Math.sqrt(d) : 0f;
        }
    }

    private Waterfalls() {
    }

    /** The sheets of the island with this seed (worked out on first use, about 0.1 s). */
    public static List<Sheet> forSeed(long seed) {
        List<Sheet> out = new ArrayList<>();
        for (IslandWater.Fall f : IslandWater.falls(seed)) {
            out.add(new Sheet(f.ox, f.oz, f.ux, f.uz, f.px, f.pz, f.halfWidth, f.top, f.bottom, f.frays));
        }
        return List.copyOf(out);
    }
}
