package com.example.abyss.sound;

import java.util.Random;

/**
 * Makes sound out of noise and tones, for the placeholders ({@link Placeholders}). Everything it makes is one length, and for a
 * loop everything goes round: tones fit a whole number of times, filters start as they ended and what is put near the end runs on
 * at the beginning, so a loop has no seam. The same sound comes out the same every time.
 */
final class Synth {

    static final int RATE = 44_100;

    final int length;
    final double secs;
    private final boolean loop;
    private final Random random;

    Synth(double secs, boolean loop, long seed) {
        length = (int) Math.round(secs * RATE);
        this.secs = secs;
        this.loop = loop;
        random = new Random(seed);
    }

    float[] silence() {
        return new float[length];
    }

    float[] noise() {
        float[] out = new float[length];
        for (int i = 0; i < length; i++) {
            out[i] = random.nextFloat() * 2 - 1;
        }
        return out;
    }

    /** Noise between two pitches, about as loud whichever they are. */
    float[] noise(double from, double to) {
        float[] x = low(low(high(high(noise(), from), from), to), to);
        return scaled(x, 0.3f / Math.max(1e-6f, rms(x)));
    }

    /** A tone; in a loop, the nearest pitch that fits into it. */
    float[] tone(double hz) {
        double fits = fit(hz);
        double from = loop ? 0 : random.nextDouble() * 2 * Math.PI;
        float[] out = new float[length];
        for (int i = 0; i < length; i++) {
            out[i] = (float) Math.sin(from + 2 * Math.PI * fits * i / RATE);
        }
        return out;
    }

    private double fit(double hz) {
        return loop ? Math.max(1, Math.rint(hz * secs)) / secs : hz;
    }

    /** Makes it swell and fade so many times a second; by 0 not at all, by 1 down to nothing. */
    float[] swell(float[] x, double hz, float by) {
        double fits = fit(hz);
        for (int i = 0; i < length; i++) {
            x[i] *= 1 - by * (0.5f + 0.5f * (float) Math.cos(2 * Math.PI * fits * i / RATE));
        }
        return x;
    }

    /** From loud to nothing, half as loud every {@code half} seconds, after so long getting there. */
    float[] fade(float[] x, double rise, double half) {
        for (int i = 0; i < length; i++) {
            double t = (double) i / RATE;
            double end = Math.min(1, (length - 1 - i) / (0.008 * RATE));
            x[i] *= (float) (Math.min(1, t / Math.max(rise, 1e-4)) * Math.pow(0.5, Math.max(0, t - rise) / half) * end);
        }
        return x;
    }

    /** Out of silence and back into it, so that neither end clicks. */
    float[] trimmed(float[] x) {
        int in = Math.max(1, RATE / 1000);
        int out = Math.max(1, Math.min(length / 5, RATE / 30));
        for (int i = 0; i < length; i++) {
            x[i] *= Math.min(1, Math.min((float) i / in, (float) (length - 1 - i) / out));
        }
        return x;
    }

    /** Puts a short tone in at a time, sliding from one pitch to another. */
    void ping(float[] into, double at, double from, double to, double secs, float loud) {
        int n = (int) (secs * RATE);
        int start = (int) (at * RATE);
        double turn = 0;
        for (int i = 0; i < n; i++) {
            double t = (double) i / n;
            turn += 2 * Math.PI * (from + (to - from) * t) / RATE;
            float shape = (float) (Math.min(1, t / 0.08) * (1 - t) * (1 - t));
            add(into, start + i, (float) Math.sin(turn) * shape * loud);
        }
    }

    /** Puts a short burst of noise between two pitches in at a time. */
    void burst(float[] into, double at, double from, double to, double secs, float loud) {
        int n = (int) (secs * RATE);
        float[] x = new float[n];
        for (int i = 0; i < n; i++) {
            x[i] = random.nextFloat() * 2 - 1;
        }
        once(x, from, true);
        once(x, to, false);
        once(x, to, false);
        float even = 0.3f / Math.max(1e-6f, rms(x));
        int start = (int) (at * RATE);
        for (int i = 0; i < n; i++) {
            double t = (double) i / n;
            add(into, start + i, x[i] * even * loud * (float) (Math.min(1, t / 0.06) * (1 - t) * (1 - t)));
        }
    }

    private void add(float[] into, int i, float v) {
        if (loop) {
            into[Math.floorMod(i, length)] += v;
        } else if (i >= 0 && i < length) {
            into[i] += v;
        }
    }

    /** One of so many times spread over the whole, not evenly. */
    double when(int which, int of) {
        double room = secs / of;
        return room * (which + 0.15 + 0.7 * random.nextDouble());
    }

    double between(double a, double b) {
        return a + (b - a) * random.nextDouble();
    }

    float[] low(float[] x, double hz) {
        return filter(x, hz, false);
    }

    float[] high(float[] x, double hz) {
        return filter(x, hz, true);
    }

    private float[] filter(float[] x, double hz, boolean high) {
        if (loop) {
            // Once round to find out how the end leaves it.
            float[] first = x.clone();
            float[] left = once(first, hz, high, 0, 0);
            once(x, hz, high, left[0], left[1]);
        } else {
            once(x, hz, high);
        }
        return x;
    }

    private static void once(float[] x, double hz, boolean high) {
        once(x, hz, high, 0, 0);
    }

    /** One pole. Returns what it remembers at the end: what came out last, and what went in. */
    private static float[] once(float[] x, double hz, boolean high, float was, float in) {
        float a = (float) (1 - Math.exp(-2 * Math.PI * Math.min(hz, RATE * 0.45) / RATE));
        float y = was;
        for (int i = 0; i < x.length; i++) {
            in = x[i];
            y += a * (in - y);
            x[i] = high ? in - y : y;
        }
        return new float[]{y, in};
    }

    static float[] scaled(float[] x, float by) {
        for (int i = 0; i < x.length; i++) {
            x[i] *= by;
        }
        return x;
    }

    /** Adds the others to the first, and returns it. */
    static float[] mix(float[] x, float[]... others) {
        for (float[] o : others) {
            for (int i = 0; i < x.length; i++) {
                x[i] += o[i];
            }
        }
        return x;
    }

    static float rms(float[] x) {
        double sum = 0;
        for (float v : x) {
            sum += (double) v * v;
        }
        return (float) Math.sqrt(sum / Math.max(1, x.length));
    }
}
