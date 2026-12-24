package com.example.abyss.sound;

/**
 * Ways to make a stand-in for a sound until there is a real one. Each {@link Sound} names one with numbers of its own; none is
 * meant to stay. They are only made to be told apart.
 */
final class Placeholders {

    /** Makes the samples, as loud as it likes. */
    interface Recipe {
        float[] make(Synth s);
    }

    private Placeholders() {
    }

    /** The placeholder for a sound, or null if it has none. */
    static Pcm of(Sound sound) {
        if (sound.recipe == null) {
            return null;
        }
        Synth s = new Synth(sound.secs, sound.loops, sound.name().hashCode() * 31L + 7);
        float[] x = sound.recipe.make(s);
        return Pcm.even(sound.loops ? x : s.trimmed(x), sound.loops);
    }

    /** One after another, all at once. */
    static Recipe all(Recipe... parts) {
        return s -> {
            float[] out = s.silence();
            for (Recipe r : parts) {
                Synth.mix(out, r.make(s));
            }
            return out;
        };
    }

    /** Moving air: noise between two pitches, swelling. */
    static Recipe air(double from, double to, float loud, double swells) {
        return s -> Synth.scaled(s.swell(s.noise(from, to), swells, 0.45f), loud);
    }

    /** A soft chord that comes and goes, each tone in its own time. */
    static Recipe hum(float loud, double... hz) {
        return s -> {
            float[] out = s.silence();
            for (int i = 0; i < hz.length; i++) {
                Synth.mix(out, Synth.scaled(s.swell(s.tone(hz[i]), (i + 1) / s.secs, 0.6f), loud / hz.length));
            }
            return out;
        };
    }

    /** So many short notes here and there, each sliding from one pitch to another: birds, drips, creaks, knocks. */
    static Recipe notes(int count, double from, double to, double slides, double secs, float loud) {
        return s -> {
            float[] out = s.silence();
            for (int i = 0; i < count; i++) {
                double hz = s.between(from, to);
                s.ping(out, s.when(i, count), hz, hz * slides, secs * s.between(0.7, 1.3), loud * (float) s.between(0.5, 1));
            }
            return out;
        };
    }

    /** So many short bursts of noise here and there: rain, crackling, breakers. */
    static Recipe bursts(int count, double from, double to, double secs, float loud) {
        return s -> {
            float[] out = s.silence();
            for (int i = 0; i < count; i++) {
                s.burst(out, s.when(i, count), from, to, secs * s.between(0.7, 1.3), loud * (float) s.between(0.5, 1));
            }
            return out;
        };
    }

    /** Something that goes round or to and fro, so many times a second: a note and a rub each time. */
    static Recipe turning(double perSecond, double hz, double slides, double rubFrom, double rubTo, float rub) {
        return s -> {
            float[] out = s.silence();
            int n = (int) Math.max(1, Math.rint(perSecond * s.secs));
            double each = s.secs / n;
            for (int i = 0; i < n; i++) {
                s.ping(out, i * each, hz, hz * slides, each * 0.6, 0.5f);
                s.burst(out, i * each, rubFrom, rubTo, each * 0.8, rub);
            }
            return out;
        };
    }

    /** Something hit: a low knock that drops, and the noise of it. */
    static Recipe hit(double hz, double from, double to, float noise, double half) {
        return s -> {
            float[] knock = s.silence();
            s.ping(knock, 0, hz * 1.5, hz, s.secs * 0.9, 1);
            return s.fade(Synth.mix(knock, Synth.scaled(s.noise(from, to), noise)), 0.002, half);
        };
    }

    /** Something hit that rings. */
    static Recipe ring(double half, double... hz) {
        return s -> {
            float[] out = s.silence();
            for (int i = 0; i < hz.length; i++) {
                Synth.mix(out, Synth.scaled(s.tone(hz[i]), 1f / (i + 1)));
            }
            return s.fade(Synth.mix(out, Synth.scaled(s.noise(800, 3000), 0.15f)), 0.002, half);
        };
    }

    /** The same a little later, so loud: what bounces, or answers. */
    static Recipe after(double at, float loud, Recipe what) {
        return s -> {
            float[] x = what.make(s);
            float[] out = s.silence();
            int from = (int) (at * Synth.RATE);
            for (int i = from; i < out.length; i++) {
                out[i] = x[i - from] * loud;
            }
            return out;
        };
    }

    /** Noise between two pitches that takes so long to come and is half as loud every {@code half} seconds after. */
    static Recipe breath(double from, double to, double rise, double half, float loud) {
        return s -> Synth.scaled(s.fade(s.noise(from, to), rise, half), loud);
    }

    /** One stroke of something: noise that rises and falls. */
    static Recipe stroke(double from, double to) {
        return s -> s.swell(s.noise(from, to), 1 / s.secs, 1);
    }
}
