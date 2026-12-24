package com.example.abyss.sound;

import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.air.Breath;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.dome.DomeGenerator;
import com.example.abyss.world.gen.island.Waterfalls;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class AmbienceTest {

    private final float[] beds = new float[Sound.values().length];

    @Test
    void everyLayerHasABackgroundOfItsOwn() {
        Set<Sound> seen = EnumSet.noneOf(Sound.class);
        for (Layer l : Layer.values()) {
            float y = (l.getYStart() + l.getYEnd()) / 2f;
            Ambience.beds(y, beds);
            Sound s = Ambience.bed(l, y);
            assertEquals(1, beds[s.ordinal()], l + " in its middle");
            assertTrue(seen.add(s), l + " has another's");
        }
    }

    @Test
    void backgroundsAddUpAndNeverJump() {
        float[] last = new float[beds.length];
        for (float y = Layer.SURFACE.getYEnd() + 200; y > Layer.THE_SOURCE.getYEnd(); y -= 1) {
            Ambience.beds(y, beds);
            float sum = 0;
            float moved = 0;
            for (int i = 0; i < beds.length; i++) {
                sum += beds[i];
                moved = Math.max(moved, Math.abs(beds[i] - last[i]));
            }
            assertEquals(1, sum, 1e-4, "at " + y);
            // The cloud deck itself is where the one ends and the other begins; the mixer's fade is all there is there.
            boolean deck = y < Layer.CLOUD_FLOOR.getYStart() && y > Layer.CLOUD_FLOOR.getYEnd();
            assertTrue(moved < 0.02f || deck || y > Layer.SURFACE.getYEnd() + 199, "jumps at " + y);
            System.arraycopy(beds, 0, last, 0, beds.length);
        }
    }

    /** What is held after a second at a place. */
    private static MixerTest.Count heard(float breath, double x, double y, double z, float closed, boolean under, World world, List<Waterfalls.Sheet> falls) {
        return heard(12, breath, x, y, z, closed, under, world, falls);
    }

    private static MixerTest.Count heard(double hour, float breath, double x, double y, double z, float closed, boolean under, World world, List<Waterfalls.Sheet> falls) {
        Mixer mixer = new Mixer();
        MixerTest.Count out = new MixerTest.Count();
        Air air = new Air(42);
        air.day.hold(hour, false);
        air.setTime(breath);
        Waters waters = new Waters();
        Noises noises = new Noises();
        Ambience a = new Ambience(falls);
        for (int i = 0; i < 180; i++) {
            waters.tick(world, x, y, z);
            a.frame(mixer, noises, air, waters, x, y, z, closed, under);
            mixer.frame(1f / 60, x, y, z, out);
        }
        return out;
    }

    private static float at(Breath.Stage stage) {
        for (float t = 0; t < Breath.PERIOD; t += 0.5f) {
            if (Breath.stage(t) == stage && Breath.stage(t + 5) == stage) {
                return t + 5;
            }
        }
        throw new AssertionError(stage.toString());
    }

    @Test
    void theBreathIsHeardAsItGoes() {
        double y = -3200; // in the Throat's middle
        MixerTest.Count out = heard(at(Breath.Stage.OUT_BREATH) + 30, 0, y, 0, 0, false, new World(), List.of());
        MixerTest.Count in = heard(at(Breath.Stage.IN_BREATH) + 30, 0, y, 0, 0, false, new World(), List.of());
        assertTrue(out.of(Sound.BREATH_OUT) > 0.05f && out.of(Sound.BREATH_IN) == 0, "out");
        assertTrue(in.of(Sound.BREATH_IN) > 0.05f && in.of(Sound.BREATH_OUT) == 0, "in");
        float cave = heard(at(Breath.Stage.OUT_BREATH) + 30, 0, y, 0, 1, false, new World(), List.of()).of(Sound.BREATH_OUT);
        assertTrue(cave < out.of(Sound.BREATH_OUT) * 0.4f, "little of it in a cave");
    }

    @Test
    void theNightHasABackgroundOfItsOwn() {
        double[] places = {60, -1000, -3200};
        Sound[] night = {Sound.BED_NIGHT, Sound.BED_NIGHT, Sound.BED_NIGHT_BELOW};
        for (int i = 0; i < places.length; i++) {
            MixerTest.Count noon = heard(12, 0, 3000, places[i], 0, 0, false, new World(), List.of());
            MixerTest.Count dark = heard(0, 0, 3000, places[i], 0, 0, false, new World(), List.of());
            assertEquals(0, noon.of(night[i]), "at noon at " + places[i]);
            assertTrue(dark.of(night[i]) > 0.1f, "at midnight at " + places[i]);
        }
        Sound day = Sound.BED_SURFACE;
        assertTrue(heard(0, 0, 3000, 60, 0, 0, false, new World(), List.of()).of(day) < heard(12, 0, 3000, 60, 0, 0, false, new World(), List.of()).of(day) * 0.7f);
        assertEquals(0, heard(0, 0, 3000, -13_000, 0, 0, false, new World(), List.of()).of(Sound.BED_NIGHT_BELOW), "it makes no odds down there");
    }

    @Test
    void theEruptionIsHeardLowDownOnly() {
        float t = at(Breath.Stage.ERUPTION);
        assertTrue(heard(t, 3000, -11_900, 0, 0, false, new World(), List.of()).of(Sound.ERUPTION) > 0.1f);
        assertEquals(0, heard(t, 0, -1000, 0, 0, false, new World(), List.of()).of(Sound.ERUPTION));
    }

    @Test
    void aCaveHasItsOwnAndLessOfTheLayers() {
        MixerTest.Count open = heard(0, 3000, -1000, 0, 0, false, new World(), List.of());
        MixerTest.Count shut = heard(0, 3000, -1000, 0, 1, false, new World(), List.of());
        assertEquals(0, open.of(Sound.BED_CAVE));
        assertTrue(shut.of(Sound.BED_CAVE) > 0.2f);
        assertTrue(shut.of(Sound.BED_FOREST) < open.of(Sound.BED_FOREST) * 0.5f);
    }

    @Test
    void theSeaIsHeardOverItAndTheWhirlpoolFromAfar() {
        MixerTest.Count shore = heard(20, 5000, DomeGenerator.SEA + 8, 0, 0, false, new World(), List.of());
        assertTrue(shore.of(Sound.SEA) > 0.05f);
        assertEquals(0, shore.of(Sound.WHIRLPOOL));
        assertTrue(heard(20, 700, DomeGenerator.SEA + 8, 0, 0, false, new World(), List.of()).of(Sound.WHIRLPOOL) > 0.01f);
    }

    @Test
    void waterIsHeardFromWhereItIsAndByHowItMoves() {
        World world = new World();
        for (int cx = -1; cx <= 1; cx++) {
            for (int cy = -34; cy <= -30; cy++) {
                for (int cz = -1; cz <= 1; cz++) {
                    world.putChunk(Chunk.uniform(cx, cy, cz, VoxelType.AIR));
                }
            }
        }
        for (int x = 4; x < 10; x++) {
            for (int z = 4; z < 10; z++) {
                world.setBlock(x, -1010, z, VoxelType.WATER);
            }
        }
        MixerTest.Count still = heard(0, 2, -1008, 6, 0, false, world, List.of());
        assertTrue(still.of(Sound.LAPPING) > 0.02f);
        assertEquals(0, still.of(Sound.STREAM));
        for (int x = 4; x < 7; x++) {
            for (int z = 4; z < 10; z++) {
                world.setBlock(x, -1009, z, VoxelType.WATER);
            }
        }
        MixerTest.Count runs = heard(0, 2, -1008, 6, 0, false, world, List.of());
        assertTrue(runs.of(Sound.STREAM) > 0.05f);
        assertEquals(0, runs.of(Sound.LAPPING));
        world.setBlock(-5, -1005, 0, VoxelType.FALLING_WATER);
        assertTrue(heard(0, 2, -1008, 6, 0, false, world, List.of()).of(Sound.WATERFALL) > 0.1f);
    }

    @Test
    void theIslandsFallsAreHeardAlongTheirWholeLength() {
        List<Waterfalls.Sheet> falls = Waterfalls.forSeed(42);
        Waterfalls.Sheet s = falls.stream().filter(f -> !f.rapid()).max(java.util.Comparator.comparingDouble(f -> f.top() - f.bottom())).orElseThrow();
        for (float part : new float[]{0.1f, 0.5f}) {
            double y = s.top() - (s.top() - s.bottom()) * part;
            double out = s.back((float) (s.top() - y)) + 20;
            assertTrue(heard(0, s.ox() + s.ux() * out, y, s.oz() + s.uz() * out, 0, false, new World(), falls).of(Sound.WATERFALL) > 0.05f, "at " + part);
        }
    }
}
