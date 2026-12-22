package com.example.abyss.world.gen.island;

import java.util.ArrayList;
import java.util.List;

/**
 * The pit's waterfall sheets as the renderer needs them: where each leaves its lip, which way it
 * pours, and its shape as it falls. The same numbers the generator fills the sheet's
 * {@code WATERFALL} blocks from ({@link IslandWater}), so what is drawn is where the water is.
 */
public final class Waterfalls {

    /**
     * One sheet. It leaves the lip at ({@code ox}, {@code oz}) at the top of block {@code top},
     * pours along (ux, uz), spans (px, pz) across, and reaches down to block {@code bottom}
     * (landing there, or gone by there if {@code frays}). Its water thins out over the {@code fray}
     * blocks above {@code end}, which lies below {@code bottom} when it lands first. A {@code rapid} is a step of a few blocks
     * on the way. The ground under the lip can reach {@code lead} past (ox, oz).
     */
    public record Sheet(float ox, float oz, float ux, float uz, float px, float pz, float startHalfWidth,
                        int top, int bottom, int end, int fray, boolean frays, boolean rapid, float lead) {

        /** How much of the water is left at height y, 1 (all of it) to 0. */
        public float left(float y) {
            return Math.max(0f, Math.min(1f, (y - end) / fray));
        }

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
            return rapid ? startHalfWidth : startHalfWidth + Math.min(7f, drop / 35f);
        }

        /**
         * The back of the water as drawn: it runs level over the lip, past the ground under it,
         * and only then falls, so nothing of the lip stands in front of it.
         */
        public float back(float drop) {
            return lead + (rapid ? 0.45f * (float) Math.sqrt(drop) : inner(drop));
        }

        /** The front of the water as drawn: a thin skin at the lip, swelling as it falls, never thicker than it is wide. */
        public float front(float drop) {
            float swell = 1f - (float) Math.exp(-drop / 10f);
            return back(drop) + 0.15f + swell * Math.min(0.3f + 0.6f * startHalfWidth, outer(drop) - inner(drop));
        }
    }

    private Waterfalls() {
    }

    /** Writes the falls' {@code WATERFALL} blocks into the open air of rows {@code fromRow} to {@code toRow} of a chunk. */
    public static void stamp(long seed, byte[] blocks, int baseX, int baseY, int baseZ, int fromRow, int toRow) {
        IslandWater.stampFalls(IslandWater.forSeed(seed), blocks, baseX, baseY, baseZ, fromRow, toRow);
    }

    /** The sheets of the island with this seed, the falls first and then the rapids (worked out on first use, about 0.1 s). */
    public static List<Sheet> forSeed(long seed) {
        List<Sheet> out = new ArrayList<>();
        for (IslandWater.Fall f : IslandWater.falls(seed)) {
            out.add(new Sheet(f.ox, f.oz, f.ux, f.uz, f.px, f.pz, f.halfWidth, f.top, f.bottom, f.end, f.fray, f.frays, false, f.lead));
        }
        for (IslandWater.Fall f : IslandWater.forSeed(seed).rapids) {
            out.add(new Sheet(f.ox, f.oz, f.ux, f.uz, f.px, f.pz, f.halfWidth, f.top, f.bottom, f.end, f.fray, false, true, f.lead));
        }
        return List.copyOf(out);
    }
}
