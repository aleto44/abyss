package com.example.abyss.life;

import com.example.abyss.model.Cubes;
import com.example.abyss.model.ModelMesher;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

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

    /** What may bend has no faces wider than so many cubes. */
    private static final int FOLDS = 3;
    private final float[][] pivots;
    private final int[] colours;
    private final Mesh[] meshes = new Mesh[LODS];

    Figure(Sculpt s, float cube) {
        this(s, cube, false);
    }

    /**
     * @param helped whether other threads may make some of the pieces. Never while a class is being set up, as for a constant: what the figure is made of is
     *               mostly written in that class, so they would wait for the class, and it for them, for ever.
     */
    Figure(Sculpt s, float cube, boolean helped) {
        pivots = s.joints.toArray(new float[0][]);
        Map<Integer, Integer> slots = new HashMap<>();
        List<Integer> palette = new ArrayList<>();
        int joints = pivots.length;
        // Each piece in each size by itself.
        IntStream all = IntStream.range(0, LODS * joints);
        Piece[] pieces = (helped ? all.parallel() : all).mapToObj(k -> piece(s, k % joints, cube * (1 << k / joints))).toArray(Piece[]::new);
        for (int l = 0; l < LODS; l++) {
            meshes[l] = build(Arrays.copyOfRange(pieces, l * joints, (l + 1) * joints), cube * (1 << l), slots, palette);
        }
        colours = palette.stream().mapToInt(Integer::intValue).toArray();
        if (colours.length > Stage.COLOURS) {
            throw new IllegalStateException(colours.length + " colours");
        }
    }

    /** A figure like another, with other cubes. */
    Figure(Figure like, int[] colours, Mesh[] meshes) {
        pivots = like.pivots;
        this.colours = colours;
        System.arraycopy(meshes, 0, this.meshes, 0, LODS);
    }

    public int joints() {
        return pivots.length;
    }

    /** Whether it is somebody, whose clothes hang on a joint of their own. */
    boolean hangs() {
        return pivots.length >= Look.JOINTS;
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

    /** What turns about one joint, in one size: its cubes, their quads, and its colours in the order they were first used, which both count from 1. */
    private record Piece(Grid grid, int[] quads, List<Integer> colours) {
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

    /** Puts the pieces of one size together, with one set of colours. */
    private static Mesh build(Piece[] pieces, float c, Map<Integer, Integer> slots, List<Integer> palette) {
        int[] out = new int[0];
        int[] low = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE};
        for (Piece p : pieces) {
            if (p != null) {
                low[0] = Math.min(low[0], p.grid.x0);
                low[1] = Math.min(low[1], p.grid.y0);
                low[2] = Math.min(low[2], p.grid.z0);
            }
        }
        for (int j = 0; j < pieces.length; j++) {
            if (pieces[j] == null) {
                continue;
            }
            Grid g = pieces[j].grid;
            int[] quads = pieces[j].quads;
            int[] slot = pieces[j].colours.stream().mapToInt(rgb -> slots.computeIfAbsent(rgb, k -> {
                if (palette.size() == Stage.COLOURS) {
                    return nearest(palette, k); // somebody with everything grown into them: as good as the same
                }
                palette.add(k);
                return palette.size() - 1;
            })).toArray();
            int shift = g.x0 - low[0] | g.y0 - low[1] << 8 | g.z0 - low[2] << 16;
            int from = out.length;
            out = Arrays.copyOf(out, from + quads.length);
            for (int i = 0; i < quads.length; i += 2) {
                out[from + i] = quads[i] + shift;
                out[from + i + 1] = quads[i + 1] & ~0xFF | slot[(quads[i + 1] & 0xFF) - 1] | j << 16;
            }
            if (g.x0 - low[0] + g.sizeX > 255 || g.y0 - low[1] + g.sizeY > 255 || g.z0 - low[2] + g.sizeZ > 255) {
                throw new IllegalStateException("too big: " + g.sizeX + " " + g.sizeY + " " + g.sizeZ);
            }
        }
        return new Mesh(out, low[0] * c, low[1] * c, low[2] * c, c);
    }

    private static int nearest(List<Integer> palette, int rgb) {
        int best = 0;
        int least = Integer.MAX_VALUE;
        for (int i = 0; i < palette.size(); i++) {
            int off = 0;
            for (int c = 0; c <= 24; c += 8) {
                int d = (palette.get(i) >>> c & 255) - (rgb >>> c & 255);
                off += d * d;
            }
            if (off < least) {
                least = off;
                best = i;
            }
        }
        return best;
    }

    private static Piece piece(Sculpt s, int joint, float c) {
        List<Integer> colours = new ArrayList<>();
        Grid g = grid(s, joint, c, colours);
        return g == null ? null : new Piece(g, joint == Look.SKIRT && s.joints() >= Look.JOINTS ? ModelMesher.mesh(g, FOLDS) : ModelMesher.mesh(g), colours);
    }

    private static Grid grid(Sculpt s, int joint, float c, List<Integer> colours) {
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
        int last = Sculpt.NONE;
        byte slot = 0;
        for (Sculpt.Put p : s.puts) {
            if (p.joint() != joint) {
                continue;
            }
            Sculpt.Form f = p.form();
            // Something thinner than a cube still shows as a row of them.
            float slack = Math.max(0, c * 0.25f - 0.18f);
            int fromX = Math.max(0, (int) Math.floor(f.x0() / c) - x0);
            int fromZ = Math.max(0, (int) Math.floor(f.z0() / c) - z0);
            int toX = Math.min(sx - 1, (int) Math.ceil(f.x1() / c) - x0);
            int toY = Math.min(sy - 1, (int) Math.ceil(f.y1() / c) - y0);
            int toZ = Math.min(sz - 1, (int) Math.ceil(f.z1() / c) - z0);
            for (int y = Math.max(0, (int) Math.floor(f.y0() / c) - y0); y <= toY; y++) {
                for (int z = fromZ; z <= toZ; z++) {
                    for (int x = fromX; x <= toX; x++) {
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
                            if (colour != last) {
                                int known = colours.indexOf(colour);
                                if (known < 0) {
                                    known = colours.size();
                                    colours.add(colour);
                                }
                                last = colour;
                                slot = (byte) (known + 1);
                            }
                            cubes[i] = slot;
                        }
                    }
                }
            }
        }
        return new Grid(x0, y0, z0, sx, sy, sz, cubes);
    }
}
