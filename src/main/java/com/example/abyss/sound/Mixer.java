package com.example.abyss.sound;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Decides what is heard. Whoever makes a sound says so here, and how loud it is there; how much of that reaches the ears, which
 * {@value #MOST} are played when there are more, and how they come and go is worked out in {@link #frame}.
 * <p>
 * A sound that goes on is <em>held</em>: {@link #hold} is called for it every frame, and when a frame goes by without, it fades
 * out. So nobody has to remember to stop anything. One that is too far or too quiet for a place among the {@value #MOST} keeps its
 * place in line, and fades in when it is its turn. One that happens once and finds no place is lost.
 * <p>
 * Knows nothing of speakers ({@link SoundOut}) or of the world.
 */
final class Mixer {

    /** The most that are played at once. */
    static final int MOST = 32;
    /** The most of the same sound that happen at once: a crowd of hammers is a few hammers. */
    static final int SAME = 4;
    /** The same sound again within so many seconds is the same one. */
    private static final double AGAIN = 0.03;
    /** What is quieter than this isn't heard. */
    static final float SILENT = 0.0015f;
    /** Seconds in which one gives up its place. */
    private static final float YIELDS = 0.15f;
    /** What already plays keeps its place against what is only this much louder. */
    private static final float STAYS = 1.3f;

    /** How fast one that goes on follows how loud it should be, per second. */
    private static final float EASE = 10;

    private static final class Voice {
        final Sound sound;
        final long key;
        double x;
        double y;
        double z;
        float loud;
        float pitch = 1;
        boolean held;
        /** How loud it would be at the ears, all told. */
        float heard;
        /** The same, as it was told last. */
        float kept;
        /** How far it is faded in, 0 to 1. */
        float in;
        boolean chosen;
        int playing = -1;

        Voice(Sound sound, long key) {
            this.sound = sound;
            this.key = key;
        }
    }

    private final Map<Long, Voice> held = new HashMap<>();
    private final List<Voice> voices = new ArrayList<>();
    private final double[] last = new double[Sound.values().length];
    /** How many of each sound are heard. */
    private final int[] same = new int[last.length];
    private double now;
    /** All of it, 0 to 1. */
    float volume = 1;
    /** Of that, how much there is of what goes on by itself, and of what happens once. */
    float lasting = 1;
    float sudden = 1;
    /** How dull everything placed is, and how much of it comes back from the walls. */
    float dull;
    float echo;

    Mixer() {
        java.util.Arrays.fill(last, -1);
    }

    /**
     * A sound that goes on, this frame.
     *
     * @param which tells it from others of the same sound
     * @param loud  0 to 1, how loud it is where it is made
     */
    void hold(Sound sound, int which, double x, double y, double z, float loud, float pitch) {
        long key = (long) sound.ordinal() << 32 | which & 0xFFFFFFFFL;
        Voice v = held.get(key);
        if (v == null) {
            if (loud <= 0) {
                return;
            }
            v = new Voice(sound, key);
            held.put(key, v);
            voices.add(v);
        }
        v.x = x;
        v.y = y;
        v.z = z;
        v.loud = loud;
        v.pitch = pitch;
        v.held = true;
    }

    /** The same all round. */
    void hold(Sound sound, float loud, float pitch) {
        hold(sound, 0, 0, 0, 0, loud, pitch);
    }

    /** A sound that happens once, somewhere. */
    void once(Sound sound, double x, double y, double z, float loud, float pitch) {
        int i = sound.ordinal();
        if (loud <= 0 || last[i] >= 0 && now - last[i] < AGAIN) {
            return;
        }
        last[i] = now;
        Voice v = new Voice(sound, -1);
        v.x = x;
        v.y = y;
        v.z = z;
        v.loud = loud;
        v.pitch = pitch;
        v.in = 1;
        voices.add(v);
    }

    /** Works out this frame's sound for ears at a place, and has it played. */
    void frame(float dt, double ex, double ey, double ez, SoundOut out) {
        now += dt;
        for (Voice v : voices) {
            double dx = v.x - ex;
            double dy = v.y - ey;
            double dz = v.z - ez;
            float reaches = v.sound.left(Math.sqrt(dx * dx + dy * dy + dz * dz));
            v.heard = v.held || !v.sound.loops ? v.sound.level * Math.min(1, v.loud) * reaches * volume * (v.sound.loops ? lasting : sudden) : 0;
            v.chosen = false;
        }
        choose();
        for (int i = voices.size() - 1; i >= 0; i--) {
            Voice v = voices.get(i);
            if (play(v, dt, ex, ey, ez, out)) {
                v.held = false;
            } else {
                if (v.playing >= 0) {
                    out.stop(v.playing);
                }
                voices.remove(i);
                if (v.sound.loops) {
                    held.remove(v.key);
                }
            }
        }
        out.frame();
    }

    private void choose() {
        voices.sort(Comparator.comparingDouble((Voice v) -> -v.heard * (v.playing >= 0 ? STAYS : 1)));
        Arrays.fill(same, 0);
        int n = 0;
        for (Voice v : voices) {
            if (n < MOST && v.heard > SILENT && (v.sound.loops || same[v.sound.ordinal()]++ < SAME)) {
                v.chosen = true;
                n++;
            }
        }
    }

    /** False when it is done with. */
    private boolean play(Voice v, float dt, double ex, double ey, double ez, SoundOut out) {
        if (!v.sound.loops) {
            if (!v.chosen || v.playing >= 0 && !out.plays(v.playing)) {
                return false;
            }
            if (v.playing < 0) {
                v.playing = out.start(v.sound);
            }
            if (v.playing < 0) {
                return false;
            }
            tell(v, v.heard, ex, ey, ez, out);
            return true;
        }
        // The last loudness is kept while it fades out, so that it does not break off.
        float to = v.chosen ? 1 : 0;
        float over = v.held && !v.chosen ? YIELDS : v.sound.fade;
        v.in = to > v.in ? Math.min(to, v.in + dt / over) : Math.max(to, v.in - dt / over);
        if (v.chosen) {
            // Eased, so that what makes it louder in steps doesn't click.
            v.kept = v.playing < 0 ? v.heard : v.kept + (v.heard - v.kept) * (1 - (float) Math.exp(-dt * EASE));
            if (v.playing < 0) {
                v.playing = out.start(v.sound);
                if (v.playing < 0) {
                    v.in = 0; // not made yet, or no room: again next frame
                    return true;
                }
            }
        }
        if (v.in <= 0) {
            if (v.playing >= 0) {
                out.stop(v.playing);
                v.playing = -1;
            }
            return v.held;
        }
        if (v.playing >= 0) {
            tell(v, v.kept * v.in, ex, ey, ez, out);
        }
        return true;
    }

    private void tell(Voice v, float gain, double ex, double ey, double ez, SoundOut out) {
        if (v.sound.placed) {
            out.set(v.playing, gain, v.pitch, (float) (v.x - ex), (float) (v.y - ey), (float) (v.z - ez), dull, echo);
        } else {
            out.set(v.playing, gain, v.pitch, 0, 0, 0, v.sound == Sound.BED_UNDER_WATER || v.sound == Sound.BED_CAVE ? 0 : dull, 0);
        }
    }

    /** How many there are to be heard, played or not. */
    int voices() {
        return voices.size();
    }

    /** What plays now and how loud, the loudest first: for the console. */
    List<String> playing() {
        return voices.stream().filter(v -> v.playing >= 0)
                .sorted(Comparator.comparingDouble(v -> -v.heard * v.in))
                .map(v -> String.format(java.util.Locale.ROOT, "%s %.0f%%", v.sound.file(), 100 * v.heard * v.in)).toList();
    }

    /** Stops everything. */
    void clear(SoundOut out) {
        for (Voice v : voices) {
            if (v.playing >= 0) {
                out.stop(v.playing);
            }
        }
        voices.clear();
        held.clear();
    }
}
