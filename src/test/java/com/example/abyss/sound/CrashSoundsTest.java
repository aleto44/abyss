package com.example.abyss.sound;

import com.example.abyss.item.Kind;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.edit.Regrowth;
import com.example.abyss.world.edit.WorldEdits;
import com.example.abyss.world.power.Crash;
import com.example.abyss.world.power.Powers;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CrashSoundsTest {

    private static final float DT = 1 / 60f;

    private record Told(Sound sound, float loud, float pitch) {
    }

    private final List<Told> told = new ArrayList<>();
    private final CrashSounds sounds = new CrashSounds((s, x, y, z, loud, pitch) -> told.add(new Told(s, loud, pitch)));

    @Test
    void whateverComesDownSoundsLikeWhatItIsMadeOf() {
        for (VoxelType t : VoxelType.values()) {
            for (Crash.What w : Crash.What.values()) {
                for (float big : new float[]{0.05f, 0.5f, 1}) {
                    sounds.heard(w, t, 0, 0, 0, big);
                }
            }
        }
        for (Told t : told) {
            assertTrue(t.loud > 0 && t.loud <= 1 && t.pitch > 0.45f && t.pitch < 1.5f, t.toString());
        }
        assertEquals(Sound.ROCK_LANDS, CrashSounds.lands(VoxelType.RUBBLE));
        assertEquals(Sound.ROCK_LANDS, CrashSounds.lands(VoxelType.STONE));
        assertEquals(Sound.TIMBER_LANDS, CrashSounds.lands(VoxelType.BARK));
        assertEquals(Sound.EARTH_LANDS, CrashSounds.lands(VoxelType.LEAVES));
    }

    @Test
    void aBiggerBlastIsLouderLowerAndGoesFurther() {
        sounds.heard(Crash.What.BLAST, VoxelType.STONE, 0, 0, 0, 0.3f);
        sounds.heard(Crash.What.BLAST, VoxelType.STONE, 0, 0, 0, 1);
        assertEquals(List.of(Sound.BLAST, Sound.BLAST_ROLLS, Sound.BLAST, Sound.BLAST_ROLLS), told.stream().map(Told::sound).toList());
        assertTrue(told.get(0).loud < told.get(2).loud);
        assertTrue(Sound.BLAST_ROLLS.carries(told.get(1).loud) < Sound.BLAST_ROLLS.carries(told.get(3).loud));
        // Near by the crack covers the roll; far off the roll is all there is.
        assertTrue(Sound.BLAST.left(300) == 0 && Sound.BLAST_ROLLS.left(300) > 0);
    }

    @Test
    void everythingThatIsHandledIsMadeOfSomething() {
        for (Kind k : Kind.values()) {
            assertNotNull(Matter.of(k), k.name());
            assertTrue(Matter.pitch(k) > 0.5f && Matter.pitch(k) < 1.6f, k + " " + Matter.pitch(k));
        }
        assertEquals(Matter.METAL, Matter.of(Kind.HAMMER));
    }

    /** Adds up what the mixer plays, sample by sample, as speakers would. */
    private static final class Sum implements SoundOut {
        private static final class Voice {
            final Sound sound;
            final short[] x;
            double at;
            float gain;
            float pitch = 1;

            Voice(Sound s, short[] x) {
                sound = s;
                this.x = x;
            }
        }

        final Map<Sound, short[]> made = new HashMap<>();
        final Map<Integer, Voice> voices = new HashMap<>();
        int next;

        @Override
        public int start(Sound s) {
            voices.put(next, new Voice(s, made.computeIfAbsent(s, k -> Placeholders.of(k).samples())));
            return next++;
        }

        @Override
        public void set(int id, float gain, float pitch, float x, float y, float z, float dull, float echo) {
            voices.get(id).gain = gain;
            voices.get(id).pitch = pitch;
        }

        @Override
        public boolean plays(int id) {
            return voices.containsKey(id);
        }

        @Override
        public void stop(int id) {
            voices.remove(id);
        }

        @Override
        public void face(float fx, float fy, float fz, float ux, float uy, float uz) {
        }

        /** The most any sample is in the next so many seconds, and what they come to on the whole. */
        float[] frame(float dt) {
            float[] sum = new float[Math.round(dt * Synth.RATE)];
            voices.values().removeIf(v -> {
                for (int i = 0; i < sum.length; i++, v.at += v.pitch) {
                    if (v.at >= v.x.length) {
                        if (!v.sound.loops) {
                            return true;
                        }
                        v.at -= v.x.length;
                    }
                    sum[i] += v.x[(int) v.at] / 32767f * v.gain;
                }
                return false;
            });
            float peak = 0;
            float all = 0;
            for (float s : sum) {
                peak = Math.max(peak, Math.abs(s));
                all += s * s;
            }
            return new float[]{peak, all / sum.length};
        }

        long of(Sound s) {
            return voices.values().stream().filter(v -> v.sound == s).count();
        }
    }

    /** Powder goes off ten blocks from somebody on a busy street, and all the rubble comes down round them. */
    @Test
    void aBlastNearByIsTheLoudestThingThereAndTheRestGoesOn() {
        int floor = 0;
        World world = new World();
        WorldEdits edits = new WorldEdits();
        Air air = new Air(42);
        world.keepEdits(edits, air::age);
        Regrowth regrowth = new Regrowth(world, edits, (x, y, z) -> false, (x, y, z) -> { });
        Powers powers = new Powers(world, air, regrowth, (x, y, z) -> false, regrowth::changed);
        for (int cx = -3; cx <= 3; cx++) {
            for (int cz = -3; cz <= 3; cz++) {
                for (int cy = -2; cy <= 1; cy++) {
                    world.putChunk(Chunk.uniform(cx, cy, cz, cy < 0 ? VoxelType.STONE : VoxelType.AIR));
                }
            }
        }
        Mixer mixer = new Mixer();
        mixer.volume = 0.8f;
        Sum out = new Sum();
        Map<Sound, Integer> times = new HashMap<>();
        powers.setCrash(new CrashSounds((s, x, y, z, loud, pitch) -> {
            times.merge(s, 1, Integer::sum);
            mixer.once(s, x, y, z, loud, pitch);
        }));
        float[] peaks = new float[16];
        double[] loud = new double[16];
        int most = 0;
        for (int f = 0; f < 60 * 16; f++) {
            mixer.hold(Sound.BED_SURFACE, 1, 1);
            mixer.hold(Sound.WIND, 0.4f, 1);
            mixer.hold(Sound.FIRE, 1, 3, 1, 2, 1, 1);
            mixer.hold(Sound.CART, 2, 8, 1, 5, 1, 1);
            if (f % 40 == 0) {
                mixer.once(Sound.TOWN_HAMMER, 6, 1, -4, 1, 1);
            }
            if (f == 180) {
                powers.blast(10, floor - 1, 0, 6);
            }
            powers.tick(DT);
            CrashSounds.passes(mixer, powers.debris(), 0, floor + 1.6, 0);
            mixer.frame(DT, 0, floor + 1.6, 0, out);
            float[] now = out.frame(DT);
            peaks[f / 60] = Math.max(peaks[f / 60], now[0]);
            loud[f / 60] += now[1] / 60;
            most = Math.max(most, out.voices.size());
            assertEquals(1, out.of(Sound.BED_SURFACE), "the background goes on");
            assertTrue(out.of(Sound.FIRE) == 1 && out.of(Sound.CART) == 1, "and what is near by");
        }
        StringBuilder said = new StringBuilder("A blast ten blocks off, second by second: ");
        for (int s = 0; s < peaks.length; s++) {
            said.append(String.format("%.2f (%.0f dB) ", peaks[s], 10 * Math.log10(loud[s])));
        }
        System.out.println(said + "; " + most + " at once; " + times);
        assertEquals(1, times.get(Sound.BLAST));
        assertEquals(1, times.get(Sound.BLAST_ROLLS));
        assertTrue(times.get(Sound.ROCK_LANDS) > 5, times::toString);
        for (float p : peaks) {
            assertTrue(p < 1, "it is cut off at the top: " + said);
        }
        for (int s = 0; s < 16; s++) {
            assertTrue(s == 3 || loud[s] < loud[3], "louder than the blast in second " + s + ": " + said);
        }
        assertTrue(most <= Mixer.MOST - 6, "at once: " + most);
        assertTrue(loud[15] < loud[1] * 2, "afterwards it is as it was: " + said);
    }
}
