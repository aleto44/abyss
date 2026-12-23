package com.example.abyss.sound;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class MixerTest {

    private static final float DT = 1f / 60;

    /** Speakers that only keep count. */
    static final class Count implements SoundOut {
        final Map<Integer, Sound> playing = new HashMap<>();
        final Map<Integer, Float> gain = new HashMap<>();
        final Map<Integer, float[]> way = new HashMap<>();
        int started;
        int most;

        @Override
        public int start(Sound sound) {
            playing.put(started, sound);
            most = Math.max(most, playing.size());
            return started++;
        }

        @Override
        public void set(int id, float g, float pitch, float x, float y, float z, float dull, float echo) {
            assertTrue(playing.containsKey(id));
            gain.put(id, g);
            way.put(id, new float[]{x, y, z});
        }

        @Override
        public boolean plays(int id) {
            return playing.containsKey(id);
        }

        @Override
        public void stop(int id) {
            playing.remove(id);
            gain.remove(id);
        }

        @Override
        public void face(float fx, float fy, float fz, float ux, float uy, float uz) {
        }

        /** How loud a sound is in all. */
        float of(Sound s) {
            float sum = 0;
            for (Map.Entry<Integer, Sound> e : playing.entrySet()) {
                sum += e.getValue() == s ? gain.getOrDefault(e.getKey(), 0f) : 0;
            }
            return sum;
        }
    }

    private final Mixer mixer = new Mixer();
    private final Count out = new Count();

    private void frame() {
        mixer.frame(DT, 0, 0, 0, out);
    }

    @Test
    void whatIsHeldFadesInAndFadesOutWhenItIsNoLonger() {
        float before = 0;
        for (int i = 0; i < 240; i++) {
            mixer.hold(Sound.WIND, 1, 1);
            frame();
            float now = out.of(Sound.WIND);
            assertTrue(now >= before - 1e-6 && now - before < 0.02f, "it comes slowly");
            before = now;
        }
        assertEquals(Sound.WIND.level, before, 1e-3);
        assertEquals(1, out.started);
        for (int i = 0; i < 240; i++) {
            frame();
            float now = out.of(Sound.WIND);
            assertTrue(now <= before + 1e-6 && before - now < 0.02f, "and goes slowly");
            before = now;
        }
        assertEquals(0, out.playing.size());
        assertEquals(0, mixer.voices());
    }

    @Test
    void oneBackgroundGivesWayToAnotherWithoutAGap() {
        for (int i = 0; i < 600; i++) {
            float t = Math.clamp((i - 200) / 200f, 0, 1);
            mixer.hold(Sound.BED_THROAT, 1 - t, 1);
            mixer.hold(Sound.BED_ABOVE_CLOUD, t, 1);
            frame();
            if (i > 180) {
                float both = out.of(Sound.BED_THROAT) / Sound.BED_THROAT.level + out.of(Sound.BED_ABOVE_CLOUD) / Sound.BED_ABOVE_CLOUD.level;
                assertTrue(both > 0.75f && both < 1.1f, "at " + i + ": " + both);
            }
        }
        assertEquals(0, out.of(Sound.BED_THROAT));
    }

    @Test
    void whatIsFurtherAwayIsQuieterAndPastItsReachNothing() {
        float before = 1;
        for (double away = 1; away < Sound.STREAM.far; away += 2) {
            float left = Sound.STREAM.left(away);
            assertTrue(left > 0 && left <= before);
            before = left;
        }
        assertEquals(0, Sound.STREAM.left(Sound.STREAM.far));
        mixer.once(Sound.LAND, 1000, 0, 0, 1, 1);
        frame();
        assertEquals(0, out.started);
    }

    @Test
    void theWayToASoundIsFromTheEarsEvenFarDown() {
        mixer.once(Sound.LAND, 3, -12_000, 4, 1, 1);
        mixer.frame(DT, 0, -12_000.5, 4, out);
        assertArrayEquals(new float[]{3, 0.5f, 0}, out.way.get(0), 1e-4f);
    }

    @Test
    void onlySoManyAreHeardTheLoudestAndTheOthersWaitTheirTurn() {
        for (int f = 0; f < 120; f++) {
            for (int i = 0; i < 100; i++) {
                mixer.hold(Sound.STREAM, i, 4 + i * 0.3, 0, 0, 1, 1);
            }
            frame();
        }
        assertTrue(out.most <= Mixer.MOST);
        assertEquals(Mixer.MOST, out.playing.size());
        for (float[] w : out.way.values()) {
            assertTrue(w[0] < 4 + (Mixer.MOST + 8) * 0.3, "a far one is heard before a near one: " + w[0]);
        }
        // The near ones stop: the far ones take their places.
        for (int f = 0; f < 120; f++) {
            for (int i = 60; i < 100; i++) {
                mixer.hold(Sound.STREAM, i, 4 + i * 0.3, 0, 0, 1, 1);
            }
            frame();
        }
        assertEquals(Mixer.MOST, out.playing.size());
    }

    @Test
    void aCrowdOfTheSameSoundIsAFew() {
        for (int f = 0; f < 30; f++) {
            for (int i = 0; i < 20; i++) {
                mixer.once(Sound.TOWN_HAMMER, i, 0, 0, 1, 1);
            }
            frame();
        }
        assertTrue(out.most <= Mixer.SAME, out.most + " hammers at once");
    }

    @Test
    void whatHappensOnceIsOverWhenItHasPlayed() {
        mixer.once(Sound.STEP_STONE, 0, -1, 0, 1, 1);
        frame();
        assertEquals(1, out.playing.size());
        out.playing.clear();
        frame();
        assertEquals(0, mixer.voices());
        assertEquals(1, out.started);
    }

    @Test
    void mutedNothingPlaysAndItComesBack() {
        mixer.volume = 0;
        for (int i = 0; i < 60; i++) {
            mixer.hold(Sound.WIND, 1, 1);
            frame();
        }
        assertEquals(0, out.started);
        mixer.volume = 0.5f;
        for (int i = 0; i < 200; i++) {
            mixer.hold(Sound.WIND, 1, 1);
            frame();
        }
        assertEquals(Sound.WIND.level / 2, out.of(Sound.WIND), 1e-3);
    }
}
