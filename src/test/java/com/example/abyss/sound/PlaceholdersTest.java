package com.example.abyss.sound;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

/** Measures every placeholder: nobody listens to them here, but how loud they are, whether they click and how alike they are can be told. */
class PlaceholdersTest {

    /** All but those that are silent until there is a file. */
    private static final List<Sound> MADE = java.util.Arrays.stream(Sound.values()).filter(s -> s.recipe != null).toList();

    private static List<Pcm> all;

    // Not where it is declared: threads that make them would wait for this class, and it for them.
    @BeforeAll
    static void make() {
        all = IntStream.range(0, Sound.values().length).parallel().mapToObj(i -> Placeholders.of(Sound.values()[i])).toList();
    }

    private static Pcm of(Sound s) {
        return all.get(s.ordinal());
    }

    @Test
    void noneGoesOverTheTopAndAllAreAboutAsLoud() {
        List<String> wrong = new ArrayList<>();
        for (Sound s : MADE) {
            int peak = 0;
            for (short v : of(s).samples()) {
                peak = Math.max(peak, Math.abs(v));
            }
            float loud = of(s).loudness() / (s.loops ? Pcm.LOOP_LOUDNESS : Pcm.ONCE_LOUDNESS);
            // Quieter only where the peak doesn't let it be louder, and then not by much.
            if (peak > Pcm.PEAK * 32767 + 1 || loud > 1.02f || loud < 0.6f) {
                wrong.add(String.format("%s: peak %.2f, loudness %.2f of what it should be", s.file(), peak / 32767f, loud));
            }
        }
        assertEquals(List.of(), wrong);
    }

    /** Where a loop begins again it goes on as it does anywhere else: no jump bigger than those inside it. */
    @Test
    void loopsHaveNoSeam() {
        List<String> wrong = new ArrayList<>();
        for (Sound s : MADE) {
            if (!s.loops) {
                continue;
            }
            short[] x = of(s).samples();
            int n = x.length;
            double sum = 0;
            for (int i = 1; i < n; i++) {
                sum += Math.pow(x[i] - x[i - 1], 2);
            }
            double usual = Math.sqrt(sum / (n - 1));
            if (Math.abs(x[0] - x[n - 1]) > 5 * usual + 2) {
                wrong.add(s.file() + ": jumps by " + Math.abs(x[0] - x[n - 1]) + ", usually " + Math.round(usual));
            }
        }
        assertEquals(List.of(), wrong);
    }

    @Test
    void whatHappensOnceStartsAndEndsInSilence() {
        for (Sound s : MADE) {
            if (!s.loops) {
                short[] x = of(s).samples();
                assertTrue(Math.abs(x[0]) < 1600, s.file() + " starts at " + x[0]);
                assertTrue(Math.abs(x[x.length - 1]) < 300, s.file() + " ends at " + x[x.length - 1]);
            }
        }
    }

    /** Nothing shrill: little of any of them is above 6 kHz. */
    @Test
    void noneIsHarsh() {
        List<String> wrong = new ArrayList<>();
        for (Sound s : MADE) {
            float[] bands = bands(of(s));
            float high = bands[bands.length - 1];
            if (high > 0.35f) {
                wrong.add(String.format("%s: %.0f%% above 6 kHz", s.file(), 100 * high));
            }
        }
        assertEquals(List.of(), wrong);
    }

    /** Backgrounds that follow one another, and steps on other ground, are told apart by where their pitch lies or how they come and go. */
    @Test
    void theyDifferFromEachOther() {
        List<String> alike = new ArrayList<>();
        List<float[]> pitches = all.parallelStream().map(p -> p == null ? null : bands(p)).toList();
        List<float[]> shapes = all.parallelStream().map(p -> p == null ? null : shape(p)).toList();
        for (Sound a : MADE) {
            for (Sound b : MADE) {
                if (a.ordinal() < b.ordinal() && a.loops == b.loops && a.secs == b.secs) {
                    double d = distance(pitches.get(a.ordinal()), pitches.get(b.ordinal())) + distance(shapes.get(a.ordinal()), shapes.get(b.ordinal()));
                    if (d < 0.06) {
                        alike.add(String.format("%s and %s: %.3f", a.file(), b.file(), d));
                    }
                }
            }
        }
        assertEquals(List.of(), alike);
    }

    @Test
    void theSameSoundComesOutTheSame() {
        assertArrayEquals(of(Sound.STREAM).samples(), Placeholders.of(Sound.STREAM).samples());
    }

    @Test
    void namesAreTheirOwnAndCanBeFound() {
        Set<String> names = new HashSet<>();
        for (Sound s : Sound.values()) {
            assertTrue(names.add(s.file()));
            assertSame(s, Sound.find(s.file()));
        }
        assertSame(Sound.BED_THROAT, Sound.find("Bed_Throat"));
        assertNull(Sound.find("nothing"));
    }

    private static final double[] EDGES = {60, 100, 160, 250, 400, 630, 1000, 1600, 2500, 4000, 6000, 20_000};

    /** Share of the energy between one edge and the next. */
    private static float[] bands(Pcm p) {
        float[] out = new float[EDGES.length];
        float sum = 0;
        double was = 0;
        for (int b = 0; b < EDGES.length; b++) {
            double a = 1 - Math.exp(-2 * Math.PI * Math.min(EDGES[b], 19_000) / p.rate());
            double y1 = 0;
            double y2 = 0;
            double e = 0;
            for (short v : p.samples()) {
                y1 += a * (v - y1);
                y2 += a * (y1 - y2);
                e += y2 * y2;
            }
            out[b] = (float) Math.max(0, e - was);
            sum += out[b];
            was = Math.max(was, e);
        }
        for (int b = 0; b < out.length; b++) {
            out[b] /= sum;
        }
        return out;
    }

    /** How loud each sixteenth of it is, as a share. */
    private static float[] shape(Pcm p) {
        float[] out = new float[16];
        float sum = 0;
        int each = p.samples().length / 16;
        for (int i = 0; i < 16 * each; i++) {
            out[i / each] += (float) p.samples()[i] * p.samples()[i];
            sum += (float) p.samples()[i] * p.samples()[i];
        }
        for (int i = 0; i < 16; i++) {
            out[i] /= sum;
        }
        return out;
    }

    private static double distance(float[] a, float[] b) {
        double d = 0;
        for (int i = 0; i < a.length; i++) {
            d += Math.abs(a[i] - b[i]);
        }
        return d / 2;
    }
}
