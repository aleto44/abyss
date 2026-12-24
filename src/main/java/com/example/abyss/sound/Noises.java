package com.example.abyss.sound;

import java.util.ArrayList;
import java.util.List;

/**
 * What has made a noise lately, where, and how far it carries. Nothing asks yet: it is kept for whatever will one day come to a
 * noise or run from it. It is filled whether or not anything can be heard, and only with what happens at a moment and what the
 * player does, not with the wind and the water.
 */
public final class Noises {

    /** How long one is remembered, in seconds. */
    static final double KEPT = 5;
    private static final int MOST = 256;

    /**
     * @param carries how far off it can still be heard, in blocks
     * @param at      when, by the world's age in seconds
     */
    public record Noise(Sound sound, double x, double y, double z, float carries, double at) {
    }

    private final List<Noise> all = new ArrayList<>();

    void add(Sound sound, double x, double y, double z, float loud, double now) {
        all.removeIf(n -> now - n.at > KEPT || n.at > now);
        if (all.size() >= MOST) {
            all.removeFirst();
        }
        all.add(new Noise(sound, x, y, z, sound.far * Math.min(1, loud), now));
    }

    /** Those that reach a place, of the last {@value #KEPT} seconds, the oldest first. */
    public List<Noise> reaching(double x, double y, double z, double now) {
        List<Noise> out = new ArrayList<>();
        for (Noise n : all) {
            double dx = n.x - x;
            double dy = n.y - y;
            double dz = n.z - z;
            if (now - n.at <= KEPT && n.at <= now && dx * dx + dy * dy + dz * dz < n.carries * n.carries) {
                out.add(n);
            }
        }
        return out;
    }
}
