package com.example.abyss.sound;

import com.example.abyss.world.power.Crash;
import com.example.abyss.world.power.Debris;
import com.example.abyss.world.voxel.VoxelType;

import java.util.Random;

/** What powers, powder and rubble sound like, as {@link Crash} tells of them. */
final class CrashSounds implements Crash {

    /** A piece that goes by at the first speed begins to be heard, and at the second is as loud as it gets; no more than so many at once. */
    private static final float WHIRRS = 13;
    private static final float WHIRRS_MOST = 45;
    private static final int PASSING = 3;

    private final Random random = new Random(3);
    private final PlayerSounds.Heard heard;

    CrashSounds(PlayerSounds.Heard heard) {
        this.heard = heard;
    }

    @Override
    public void heard(What what, VoxelType type, double x, double y, double z, float big) {
        switch (what) {
            case BLAST -> {
                // The less powder, the less far, and the sharper.
                float loud = 0.4f + 0.6f * big;
                once(Sound.BLAST, x, y, z, loud, 1.25f - 0.25f * big);
                once(Sound.BLAST_ROLLS, x, y, z, loud, 1.25f - 0.25f * big);
            }
            case SPLITS -> once(Sound.ROCK_SPLITS, x, y, z, big, 1);
            case CRUMBLES -> once(Sound.ROCK_CRUMBLES, x, y, z, big, 1);
            case TEARS -> once(Sound.ROCK_TEARS, x, y, z, big, 1);
            case SET_DOWN -> once(Sound.ROCK_SET_DOWN, x, y, z, big, 1);
            case GROWS -> once(Sound.GROWTH_HURRIES, x, y, z, big, 1);
            case PLUNGES -> once(Sound.ROCK_PLUNGES, x, y, z, big, 1.3f - 0.3f * big);
            case LANDS -> {
                Sound s = lands(type);
                if (s != null) {
                    // Harder is lower.
                    once(s, x, y, z, big, 1.25f - 0.3f * big);
                }
            }
            case PATTERS -> {
                Ground g = Ground.of(type);
                if (g == Ground.WOOD) {
                    once(Sound.PATTER, x, y, z, big, 0.55f);
                } else if (g == Ground.STONE || g == Ground.RUBBLE || g == Ground.GLASS || g == Ground.METAL) {
                    once(Sound.PATTER, x, y, z, big, 1);
                }
            }
        }
    }

    /** What a piece of something sounds like that comes down; null for what makes no sound. */
    static Sound lands(VoxelType type) {
        Ground g = Ground.of(type);
        return g == null ? null : switch (g) {
            case STONE, RUBBLE, GLASS, METAL -> Sound.ROCK_LANDS;
            case WOOD -> Sound.TIMBER_LANDS;
            case EARTH, SAND, LEAVES, SOFT, WATER -> Sound.EARTH_LANDS;
        };
    }

    private void once(Sound s, double x, double y, double z, float loud, float pitch) {
        heard.once(s, x, y, z, loud, pitch * (0.94f + 0.12f * random.nextFloat()));
    }

    /** What goes by in the air near the ears, this frame: the nearest of it. */
    static void passes(Mixer mixer, Debris debris, double ex, double ey, double ez) {
        double[] near = new double[PASSING];
        Debris.Piece[] which = new Debris.Piece[PASSING];
        java.util.Arrays.fill(near, Sound.ROCK_WHIRRS.far * Sound.ROCK_WHIRRS.far);
        for (Debris.Piece p : debris.pieces()) {
            if (!p.falls() || p.speed() < WHIRRS) {
                continue;
            }
            double d = (p.x - ex) * (p.x - ex) + (p.y - ey) * (p.y - ey) + (p.z - ez) * (p.z - ez);
            for (int i = 0; i < PASSING; i++) {
                if (d < near[i]) {
                    for (int k = PASSING - 1; k > i; k--) {
                        near[k] = near[k - 1];
                        which[k] = which[k - 1];
                    }
                    near[i] = d;
                    which[i] = p;
                    break;
                }
            }
        }
        for (Debris.Piece p : which) {
            if (p != null) {
                float loud = Math.min(1, (p.speed() - WHIRRS) / (WHIRRS_MOST - WHIRRS));
                mixer.hold(Sound.ROCK_WHIRRS, p.seed, p.x, p.y, p.z, 0.15f + 0.85f * loud, 0.85f + 0.4f * loud);
            }
        }
    }
}
