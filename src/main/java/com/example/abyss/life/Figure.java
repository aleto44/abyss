package com.example.abyss.life;

import com.example.abyss.model.Cubes;
import com.example.abyss.model.ModelMesher;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Something alive, or a thing it uses, made of tiny cubes: rigid pieces that turn about joints. It has a mesh in three
 * sizes of cube for three distances, one for all its pieces, each vertex knowing its joint. What it looks like at a
 * moment is a matrix per joint ({@link Stage}). Read-only once made; the meshes are built the first time they are asked for.
 */
public final class Figure {

    /** Sizes of cube: the finest, twice that, four times. */
    public static final int LODS = 3;

    /** The quads of one size: four vertices of two ints: x | y &lt;&lt; 8 | z &lt;&lt; 16 | face &lt;&lt; 24, then colour | ao &lt;&lt; 8 | joint &lt;&lt; 16. */
    public record Mesh(int[] vertices, float originX, float originY, float originZ, float cube) {
    }

    private final float[][] pivots;
    private final int[] colours;
    private final Mesh[] meshes = new Mesh[LODS];

    Figure(Sculpt s, float cube) {
        pivots = s.joints.toArray(new float[0][]);
        Map<Integer, Integer> slots = new HashMap<>();
        List<Integer> palette = new ArrayList<>();
        for (int l = 0; l < LODS; l++) {
            meshes[l] = build(s, cube * (1 << l), slots, palette);
        }
        colours = palette.stream().mapToInt(Integer::intValue).toArray();
        if (colours.length > Stage.COLOURS) {
            throw new IllegalStateException(colours.length + " colours");
        }
    }

    public int joints() {
        return pivots.length;
    }

    public float[] pivot(int joint) {
        return pivots[joint];
    }

    /** Its colours, by slot: RGB, and in the top seven bits how much it glows. */
    public int[] colours() {
        return colours;
    }

    /** Its colours with some exchanged for others: from, to, from, to. */
    public int[] dyed(int... pairs) {
        int[] out = colours.clone();
        for (int i = 0; i < out.length; i++) {
            for (int k = 0; k < pairs.length; k += 2) {
                if (colours[i] == pairs[k]) {
                    out[i] = pairs[k + 1];
                }
            }
        }
        return out;
    }

    public Mesh mesh(int lod) {
        return meshes[lod];
    }

    private record Grid(int x0, int y0, int z0, int sizeX, int sizeY, int sizeZ, byte[] cubes) implements Cubes {
        @Override
        public int cube(int x, int y, int z) {
            return x < 0 || y < 0 || z < 0 || x >= sizeX || y >= sizeY || z >= sizeZ ? 0 : cubes[(y * sizeZ + z) * sizeX + x];
        }

        @Override
        public boolean visible(int cube) {
            return cube != 0;
        }

        @Override
        public boolean opaque(int cube) {
            return cube != 0;
        }
    }

    private static Mesh build(Sculpt s, float c, Map<Integer, Integer> slots, List<Integer> palette) {
        int[] out = new int[0];
        int[] low = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE};
        Grid[] grids = new Grid[s.joints.size()];
        for (int j = 0; j < grids.length; j++) {
            grids[j] = grid(s, j, c, slots, palette);
            if (grids[j] != null) {
                low[0] = Math.min(low[0], grids[j].x0);
                low[1] = Math.min(low[1], grids[j].y0);
                low[2] = Math.min(low[2], grids[j].z0);
            }
        }
        for (int j = 0; j < grids.length; j++) {
            Grid g = grids[j];
            if (g == null) {
                continue;
            }
            int[] quads = ModelMesher.mesh(g);
            int shift = g.x0 - low[0] | g.y0 - low[1] << 8 | g.z0 - low[2] << 16;
            int from = out.length;
            out = Arrays.copyOf(out, from + quads.length);
            for (int i = 0; i < quads.length; i += 2) {
                out[from + i] = quads[i] + shift;
                // The grid's cubes count colours from 1.
                out[from + i + 1] = quads[i + 1] - 1 | j << 16;
            }
            if (g.x0 - low[0] + g.sizeX > 255 || g.y0 - low[1] + g.sizeY > 255 || g.z0 - low[2] + g.sizeZ > 255) {
                throw new IllegalStateException("too big: " + g.sizeX + " " + g.sizeY + " " + g.sizeZ);
            }
        }
        return new Mesh(out, low[0] * c, low[1] * c, low[2] * c, c);
    }

    private static Grid grid(Sculpt s, int joint, float c, Map<Integer, Integer> slots, List<Integer> palette) {
        float[] b = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        for (Sculpt.Put p : s.puts) {
            if (p.joint() == joint) {
                Sculpt.Form f = p.form();
                b[0] = Math.min(b[0], f.x0());
                b[1] = Math.min(b[1], f.y0());
                b[2] = Math.min(b[2], f.z0());
                b[3] = Math.max(b[3], f.x1());
                b[4] = Math.max(b[4], f.y1());
                b[5] = Math.max(b[5], f.z1());
            }
        }
        if (b[0] > b[3]) {
            return null;
        }
        int x0 = (int) Math.floor(b[0] / c);
        int y0 = (int) Math.floor(b[1] / c);
        int z0 = (int) Math.floor(b[2] / c);
        int sx = (int) Math.ceil(b[3] / c) - x0 + 1;
        int sy = (int) Math.ceil(b[4] / c) - y0 + 1;
        int sz = (int) Math.ceil(b[5] / c) - z0 + 1;
        byte[] cubes = new byte[sx * sy * sz];
        for (Sculpt.Put p : s.puts) {
            if (p.joint() != joint) {
                continue;
            }
            Sculpt.Form f = p.form();
            // Something thinner than a cube still shows as a row of them.
            float slack = Math.max(0, c * 0.25f - 0.18f);
            for (int y = Math.max(0, (int) Math.floor(f.y0() / c) - y0); y <= Math.min(sy - 1, (int) Math.ceil(f.y1() / c) - y0); y++) {
                for (int z = Math.max(0, (int) Math.floor(f.z0() / c) - z0); z <= Math.min(sz - 1, (int) Math.ceil(f.z1() / c) - z0); z++) {
                    for (int x = Math.max(0, (int) Math.floor(f.x0() / c) - x0); x <= Math.min(sx - 1, (int) Math.ceil(f.x1() / c) - x0); x++) {
                        int i = (y * sz + z) * sx + x;
                        if (cubes[i] != 0 && p.mode() == Sculpt.Mode.FILL || cubes[i] == 0 && p.mode() == Sculpt.Mode.PAINT) {
                            continue;
                        }
                        float px = (x + x0 + 0.5f) * c;
                        float py = (y + y0 + 0.5f) * c;
                        float pz = (z + z0 + 0.5f) * c;
                        if (f.solid().at(px, py, pz) > slack) {
                            continue;
                        }
                        if (p.mode() == Sculpt.Mode.CUT) {
                            cubes[i] = 0;
                            continue;
                        }
                        int colour = p.paint().at(px, py, pz);
                        if (colour != Sculpt.NONE) {
                            cubes[i] = (byte) (slots.computeIfAbsent(colour, k -> {
                                palette.add(k);
                                return palette.size() - 1;
                            }) + 1);
                        }
                    }
                }
            }
        }
        return new Grid(x0, y0, z0, sx, sy, sz, cubes);
    }
}
