package com.example.abyss.world.gen;

import com.example.abyss.world.gen.boiler.BoilerGenerator;
import com.example.abyss.world.gen.cloud.CloudFloorGenerator;
import com.example.abyss.world.gen.dome.DomeGenerator;
import com.example.abyss.world.gen.drain.DrainGenerator;
import com.example.abyss.world.gen.gardens.GardensShape;
import com.example.abyss.world.gen.island.IslandShape;
import com.example.abyss.world.gen.source.SourceGenerator;
import com.example.abyss.world.gen.splinters.SplintersGenerator;
import com.example.abyss.world.gen.throat.ThroatGenerator;

/**
 * Where the world's light reaches, shared by the renderer (which lights terrain with it) and
 * the mesher (which only works out how closed in a surface is where some light falls on it).
 * <p>
 * Sunlight lights the surface: fully above {@value #SUN_FULL_Y}, gone below {@value #SUN_GONE_Y}.
 * Below that, light comes down the central shaft (the Abyss's force field), and lights terrain
 * within the shaft's radius at its height ({@link #radius}), fading out over
 * {@link #fadeWidth} past it.
 */
public final class ShaftLight {

    public static final int SUN_FULL_Y = 40;
    public static final int SUN_GONE_Y = -650;
    /** Entries in the shaft radius table and the blocks between them, from y = 0 down. */
    public static final int TABLE = 117;
    public static final int STEP = 112;
    /** The light fades out over {@code FADE_BASE + FADE_SLOPE * radius} past the shaft's edge. */
    public static final float FADE_BASE = 40f;
    public static final float FADE_SLOPE = 0.2f;

    private static final float[] RADII = radii();

    private ShaftLight() {
    }

    /**
     * Radius of the central shaft every {@value #STEP} blocks from y = 0 down: the pit's wall
     * through the island, then each lower layer's open space (its generator's {@code meanRadius}):
     * light falls everywhere in a layer's chamber, and in the Splinters over the cracked disc.
     */
    public static float[] radii() {
        float[] radii = new float[TABLE];
        for (int i = 0; i < radii.length; i++) {
            int y = -i * STEP;
            radii[i] = switch (Layer.forY(y)) {
                case SURFACE, THE_EDGE, FOREST_DEPTHS -> IslandShape.wallRadius(y, IslandShape.PIT_RADIUS);
                case HANGING_GARDENS -> GardensShape.meanRadius(y);
                case THE_THROAT -> ThroatGenerator.meanRadius(y);
                case CLOUD_FLOOR -> CloudFloorGenerator.meanRadius(y);
                case THE_SPLINTERS -> SplintersGenerator.meanRadius(y);
                case UPSIDE_DOWN_FOREST, OCEANIA -> DomeGenerator.meanRadius(y);
                case THE_DRAIN -> DrainGenerator.meanRadius(y);
                case THE_BOILER -> BoilerGenerator.meanRadius(y);
                case THE_SOURCE -> SourceGenerator.meanRadius(y);
            };
        }
        return radii;
    }

    /** Shaft radius at a height, interpolated from {@link #radii()}. */
    public static float radius(float y) {
        float f = Math.max(0f, Math.min(-y / STEP, RADII.length - 1));
        int i = Math.min((int) f, RADII.length - 2);
        return RADII[i] + (RADII[i + 1] - RADII[i]) * (f - i);
    }

    /** How far past the shaft's edge its light fades out, for a shaft of radius {@code edge}. */
    public static float fadeWidth(float edge) {
        return FADE_BASE + FADE_SLOPE * edge;
    }

    /**
     * Whether any light can fall within the box from (x0, y0, z0) to (x1, y1, z1), in blocks:
     * it is partly above {@link #SUN_GONE_Y}, or comes within the shaft's light anywhere.
     */
    public static boolean reaches(int x0, int y0, int z0, int x1, int y1, int z1) {
        if (y1 > SUN_GONE_Y) {
            return true;
        }
        float dx = x0 > 0 ? x0 : (x1 < 0 ? -x1 : 0);
        float dz = z0 > 0 ? z0 : (z1 < 0 ? -z1 : 0);
        float near = (float) Math.sqrt(dx * dx + dz * dz);
        for (int y = y0; ; y = Math.min(y + STEP / 2, y1)) {
            float edge = radius(y);
            if (near < edge + fadeWidth(edge)) {
                return true;
            }
            if (y >= y1) {
                return false;
            }
        }
    }
}
