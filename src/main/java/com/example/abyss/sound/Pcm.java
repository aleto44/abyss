package com.example.abyss.sound;

/**
 * A sound as numbers: 16 bits a sample, one channel or two side by side.
 */
record Pcm(short[] samples, int channels, int rate) {

    /** How loud every placeholder is made (as {@link #loudness} tells it), and the furthest any sample goes. */
    static final float LOOP_LOUDNESS = 0.15f;
    static final float ONCE_LOUDNESS = 0.23f;
    static final float PEAK = 0.8f;
    /** How long the ear takes to tell how loud something short is, in seconds. */
    private static final double MOMENT = 0.1;

    double secs() {
        return (double) samples.length / channels / rate;
    }

    /** Brought to the loudness all placeholders have, or as near as it gets without going over the top. */
    static Pcm even(float[] x, boolean loop) {
        float loud = loudness(x, Synth.RATE);
        float by = loud <= 0 ? 0 : (loop ? LOOP_LOUDNESS : ONCE_LOUDNESS) / loud;
        float peak = 0;
        for (float v : x) {
            peak = Math.max(peak, Math.abs(v));
        }
        by = Math.min(by, peak <= 0 ? 0 : PEAK / peak);
        short[] out = new short[x.length];
        for (int i = 0; i < x.length; i++) {
            out[i] = (short) Math.round(x[i] * by * 32767);
        }
        return new Pcm(out, 1, Synth.RATE);
    }

    float loudness() {
        float[] x = new float[samples.length / channels];
        for (int i = 0; i < x.length; i++) {
            for (int c = 0; c < channels; c++) {
                x[i] += samples[i * channels + c] / 32767f / channels;
            }
        }
        return loudness(x, rate);
    }

    /**
     * How loud its loudest tenth of a second is, 0 to 1, as ears hear it: they are slow to hear what is very low, and quickest
     * around a baby's cry.
     */
    static float loudness(float[] x, int rate) {
        int moment = Math.max(1, Math.min(x.length, (int) (MOMENT * rate)));
        double low = 1 - Math.exp(-2 * Math.PI * 160 / rate);
        double top = 1 - Math.exp(-2 * Math.PI * 1500 / rate);
        double l1 = 0;
        double t1 = 0;
        double sum = 0;
        double most = 0;
        double[] heard = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            l1 += low * (x[i] - l1);
            double above = x[i] - 0.8 * l1;
            t1 += top * (above - t1);
            double y = above + 0.5 * (above - t1);
            heard[i] = y * y;
            sum += heard[i];
            if (i >= moment) {
                sum -= heard[i - moment];
            }
            if (i >= moment - 1) {
                most = Math.max(most, sum);
            }
        }
        return (float) Math.sqrt(most / moment);
    }

    /** The same with one channel: a sound that comes from somewhere has to be. */
    Pcm mono() {
        if (channels == 1) {
            return this;
        }
        short[] out = new short[samples.length / channels];
        for (int i = 0; i < out.length; i++) {
            int sum = 0;
            for (int c = 0; c < channels; c++) {
                sum += samples[i * channels + c];
            }
            out[i] = (short) (sum / channels);
        }
        return new Pcm(out, 1, rate);
    }
}
