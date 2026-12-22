package com.example.abyss.world.gen.island;

import java.util.ArrayList;
import java.util.List;

/**
 * The valleys of the town slope and the basins of the lakes in them. The slope is a ramp that falls
 * evenly to the pit all round: left alone, rain runs down it side by side and never gathers. So a few
 * shallow vales wind down it from the foot of the crater wall to the pit's lip, one beside the
 * head of each staircase (people settle where there is water) and some between. In each lies a lake, on a
 * bench of level ground, and above some of those, under the wall, a smaller tarn that runs down into it.
 * <p>
 * This only shapes the ground. {@link IslandWater} finds the basins, fills them and lets them overflow
 * as it does with any hollow. Read-only once built.
 */
final class Vales {

    /** The natural ground, without vales. */
    interface Ground {
        float at(float x, float z);
    }

    /** Where the slope starts and ends in a direction. */
    interface Ring {
        /** The pit's radius, then the foot of the crater wall. */
        float[] at(float dx, float dz);
    }

    /** How deep a vale is, and how far to either side of its middle it reaches. */
    private static final float DEPTH = 22f;
    private static final float WIDTH = 190f;
    /** The middles of vales are kept every this many blocks out from the axis, from {@link #INNER} on. */
    private static final int STEP = 4;
    private static final int INNER = 900;
    private static final int OUTER = 1900;
    private static final int COUNT = (OUTER - INNER) / STEP + 1;
    /** How far along the lip from a staircase's head its vale comes out: clear of the town's plot, and of the lifts on the lip. */
    private static final float BESIDE = 200f;
    /** How far past the foot of the crater wall a vale runs out. */
    private static final float RUN_OUT = 80f;
    /** How far past its shore a basin shapes the ground, as a share of its size, and how high its rim stands. */
    private static final float SHORE = 1.9f;
    private static final float RIM = 2.4f;
    /**
     * Lakes stand at multiples of this, where distant voxels of up to as many blocks have their tops too: else a
     * step would show across a lake where one voxel size meets the next.
     */
    private static final int LEVELS = 8;
    /** Most steps along the vale a lake is moved to find such a height. */
    private static final int SLIDE = 10;
    /** Half the width of the gap in the rim a lake spills through. */
    private static final float SPILL = 9f;

    private static final class Vale {
        final float[] x = new float[COUNT];
        final float[] z = new float[COUNT];
        /** How much of its depth it has there, 0..1. */
        final float[] deep = new float[COUNT];
        final List<Basin> basins = new ArrayList<>();
    }

    /**
     * A lake's bed: an oval round (x, z), {@code r} from the axis, with bays and points: {@code out} blocks to
     * either side along (ux, uz), roughly the way the slope falls, and {@code along} across it. {@code level} is
     * the ground's height at its spill; {@code wave} has how far its shore wavers 2, 3 and 5 times round and from where.
     */
    private record Basin(float x, float z, float r, float ux, float uz, float out, float along, float level, float depth, float[] wave) {
    }

    private final List<Vale> vales = new ArrayList<>();
    private final Ground bumps;

    /** @param bumps the ground's small bumps, which the banks of the lakes keep */
    Vales(int seed, double[] stairHeads, Ground ground, Ground bumps, Ring ring) {
        this.bumps = bumps;
        int n = stairHeads.length;
        for (int i = 0; i < n; i++) {
            double gap = stairHeads[(i + 1) % n] - stairHeads[i];
            gap -= 2 * Math.PI * Math.floor(gap / (2 * Math.PI));
            int h = IslandShape.mix(seed, i, 0x7A1E);
            double first = stairHeads[i] + BESIDE / IslandShape.PIT_RADIUS;
            // Leaning away from the town as it climbs, so the lake lies beside the town and not in it.
            add(IslandShape.mix(h, 1), first, 150f, ground, ring);
            if (unit(h, 4) < 0.6f) {
                float lean = 220f * (unit(h, 14) - 0.5f);
                add(IslandShape.mix(h, 2), first + (gap - 0.7) * (0.5 + 0.12 * unit(h, 22)), lean, ground, ring);
            }
        }
    }

    /** Ten bits of a hash as 0..1. */
    private static float unit(int hash, int shift) {
        return (hash >>> shift & 1023) / 1023f;
    }

    private void add(int hash, double angle, float lean, Ground ground, Ring ring) {
        Vale v = new Vale();
        float amp = 16f + 16f * unit(hash, 2);
        float phase = 6.28f * unit(hash, 12);
        for (int k = 0; k < COUNT; k++) {
            float r = INNER + k * STEP;
            float[] edge = ring.at((float) Math.cos(angle), (float) Math.sin(angle));
            float u = (r - edge[0]) / (edge[1] - edge[0]);
            float up = IslandShape.clamp01(u);
            // Starts out of the lip where it was put, and swings more the further up it is.
            float side = lean * (float) Math.sqrt(up) + amp * Math.min(1f, 3f * up) * (float) Math.sin(r / 70f + phase);
            double a = angle + side / r;
            v.x[k] = (float) Math.cos(a) * r;
            v.z[k] = (float) Math.sin(a) * r;
            v.deep[k] = 1f - IslandShape.smoothstep(edge[1] - 60f, edge[1] + RUN_OUT, r);
        }
        vales.add(v);
        float[] edge = ring.at((float) Math.cos(angle), (float) Math.sin(angle));
        float width = edge[1] - edge[0];
        int h = IslandShape.mix(hash, 0x1A3E);
        float out = 34f + 20f * unit(h, 2);
        basin(v, edge[0] + (0.30f + 0.18f * unit(h, 12)) * width, out, out * (1.35f + 0.6f * unit(h, 20)), 8f + 5f * unit(h, 7), h, ground);
        int t = IslandShape.mix(hash, 0x7A21);
        if (unit(t, 3) < 0.55f) {
            out = 22f + 9f * unit(t, 9);
            basin(v, edge[0] + (0.84f + 0.07f * unit(t, 13)) * width, out, out * (1.2f + 0.5f * unit(t, 21)), 6f + 3f * unit(t, 17), t, ground);
        }
    }

    private void basin(Vale v, float r, float out, float along, float depth, int hash, Ground ground) {
        // Slid along the vale to where a surface at a multiple of LEVELS fits the ground best.
        int wanted = Math.round((r - INNER) / STEP);
        int k = wanted;
        float level = 0f;
        float best = Float.MAX_VALUE;
        for (int i = 0; i <= 2 * SLIDE; i++) {
            int at = wanted + ((i & 1) == 0 ? i / 2 : -(i + 1) / 2);
            float fits = bench(v, at, out, ground);
            float surface = LEVELS * Math.round(fits / LEVELS);
            float off = Math.abs(fits - surface) + 0.05f * Math.abs(at - wanted);
            if (off < best) {
                best = off;
                k = at;
                level = surface - 0.5f; // the topmost block of water is the one under the surface
            }
        }
        float x = v.x[k];
        float z = v.z[k];
        float from = (float) Math.sqrt(x * x + z * z);
        double way = Math.atan2(z, x) + 0.9 * (unit(hash, 5) - 0.5);
        int w = IslandShape.mix(hash, 0x5A0E);
        int p = IslandShape.mix(hash, 0x5A0F);
        float[] wave = {0.16f * unit(w, 1), 6.28f * unit(p, 1), 0.05f + 0.11f * unit(w, 11), 6.28f * unit(p, 11),
                0.03f + 0.06f * unit(w, 21), 6.28f * unit(p, 21)};
        v.basins.add(new Basin(x, z, from, (float) Math.cos(way), (float) Math.sin(way), out, along, level, depth, wave));
    }

    /**
     * The height of a lake's surface that suits the ground round a point of a vale. A bit lower than the ground's
     * middle: more of the bench is cut into the slope than built out from it.
     */
    private static float bench(Vale v, int k, float out, Ground ground) {
        float sum = 0f;
        for (int i = 0; i < 16; i++) {
            double a = i * Math.PI / 8;
            float px = v.x[k] + 0.7f * out * (float) Math.cos(a);
            float pz = v.z[k] + 0.7f * out * (float) Math.sin(a);
            sum += ground.at(px, pz) - cut(v, px, pz);
        }
        return sum / 16f - 0.1f * out;
    }

    /** The middles of the lakes' basins, x and z of each. */
    List<float[]> lakes() {
        return vales.stream().flatMap(v -> v.basins.stream()).map(b -> new float[]{b.x, b.z}).toList();
    }

    /** How far a vale lowers the ground at (x, z). */
    private static float cut(Vale v, float x, float z) {
        float d = distance(v, x, z);
        if (d >= WIDTH) {
            return 0f;
        }
        float in = 1f - d / WIDTH; // steepest at the bottom, so water gathers there
        float r = (float) Math.sqrt(x * x + z * z);
        return DEPTH * in * in * v.deep[Math.max(0, Math.min(COUNT - 1, Math.round((r - INNER) / STEP)))];
    }

    /** Blocks from (x, z) to the middle of a vale as far out from the axis. */
    private static float distance(Vale v, float x, float z) {
        float at = Math.max(0f, Math.min(COUNT - 1.001f, ((float) Math.sqrt(x * x + z * z) - INNER) / STEP));
        int k = (int) at;
        float t = at - k;
        float dx = x - v.x[k] - t * (v.x[k + 1] - v.x[k]);
        float dz = z - v.z[k] - t * (v.z[k + 1] - v.z[k]);
        return (float) Math.sqrt(dx * dx + dz * dz);
    }

    /** The ground's height at (x, z), {@code r} blocks from the axis, where it would be {@code h} without vales. */
    float shape(float x, float z, float r, float h) {
        if (r < INNER || r > OUTER) {
            return h;
        }
        for (Vale v : vales) {
            int k = Math.min(COUNT - 1, (int) ((r - INNER) / STEP));
            float dx = x - v.x[k];
            float dz = z - v.z[k];
            float far = dx * dx + dz * dz;
            if (far > 330f * 330f) {
                continue; // neither it nor its lakes reach here
            }
            if (far < (WIDTH + 2 * STEP) * (WIDTH + 2 * STEP)) {
                h -= cut(v, x, z);
            }
            for (Basin b : v.basins) {
                h = basin(v, b, x, z, r, h);
            }
        }
        return h;
    }

    private float basin(Vale v, Basin b, float x, float z, float r, float h) {
        float dx = x - b.x;
        float dz = z - b.z;
        float a = dx * b.ux + dz * b.uz;
        float l = dz * b.ux - dx * b.uz;
        float d = (float) Math.sqrt(a * a + l * l);
        if (d > (1f + SHORE) * 1.3f * b.along) {
            return h;
        }
        // Distance from the middle as a share of the shore's there. Further off the bays and points fade out.
        float q = (float) Math.sqrt(a * a / (b.out * b.out) + l * l / (b.along * b.along));
        float round = (float) Math.atan2(l, a);
        float[] w = b.wave;
        float shore = w[0] * (float) Math.sin(2 * round + w[1]) + w[2] * (float) Math.sin(3 * round + w[3])
                + w[4] * (float) Math.sin(5 * round + w[5]) + 0.03f * (float) Math.sin(9 * round + w[1] + w[3]);
        q /= 1f + shore * IslandShape.smoothstep(2.2f, 1f, q);
        if (q >= 1f + SHORE) {
            return h;
        }
        if (q < 1f) {
            return b.level - 0.3f - b.depth * (float) Math.pow(1f - q * q, 0.8);
        }
        // The rim, with a gap where the vale goes on down: there the lake spills.
        float rim = RIM * Math.min(1f, (q - 1f) / 0.12f) + 0.8f * bumps.at(x, z) * IslandShape.smoothstep(1.1f, 1.5f, q);
        float gap = 0f;
        if (r < b.r) {
            float side = distance(v, x, z) / SPILL;
            gap = (float) Math.exp(-side * side);
            rim *= 1f - gap;
        }
        float keep = 1f - IslandShape.smoothstep(1.15f, 1f + SHORE, q);
        float shaped = h + (b.level + rim - h) * keep;
        // Nothing in the gap stands higher than the lake, or that would dam it up.
        return shaped - gap * Math.max(0f, shaped - b.level);
    }
}
