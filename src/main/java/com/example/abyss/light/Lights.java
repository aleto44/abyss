package com.example.abyss.light;

import com.badlogic.gdx.utils.LongMap;
import com.example.abyss.engine.jobs.JobSystem;
import com.example.abyss.world.World;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.chunk.ChunkPos;
import com.example.abyss.world.edit.WorldEdits;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.voxel.VoxelData;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Supplier;

/**
 * All lights that aren't the sky's: lamps that stay where they are ({@link #add}), and those that are carried, thrown or alive, which say
 * anew every frame where they are ({@link #moving}). It is one list for items, the player, the townspeople and creatures, for drawing and for
 * the game, which may ask how lit a place is and by what ({@link #at}).
 * <p>
 * <b>How they are drawn.</b> For a lamp that stays, a worker finds out once which blocks round it see it ({@link Reach}). Those of all lamps
 * are added up in three boxes round the camera, each of {@value #WIDE} × {@value #HIGH} × {@value #WIDE} cells: of one block close by, of 4
 * and of 16 further off ({@link Sink#brick}). However many lamps there are, a pixel looks up one place in one box, so a lit town costs no
 * more than one lamp. A box is made of bricks of {@value #BRICK} cells a side; only those a lamp shines into are ever worked out, and again
 * when a lamp is lit or put out or a block changes. A light that moves can't be worked out beforehand: the shader looks from each pixel to
 * it, through the blocks round the camera ({@link Sink#solids}).
 * <p>
 * Lamps far off shine on blocks that aren't loaded: those are made on a worker, looked at and let go.
 * <p>
 * Main thread only, apart from the jobs.
 */
public final class Lights {

    public static final int LEVELS = 3;
    public static final int BRICK = 16;
    static final int BRICKS_WIDE = 10;
    static final int BRICKS_HIGH = 6;
    /** Cells across a box. */
    public static final int WIDE = BRICKS_WIDE * BRICK;
    public static final int HIGH = BRICKS_HIGH * BRICK;
    private static final int SLOTS = BRICKS_WIDE * BRICKS_WIDE * BRICKS_HIGH;
    /** Blocks along a cell of each level. */
    public static final int[] CELL = {1, 4, 16};
    /** The brightest light in the boxes; it is kept as the root of its share of this. */
    public static final float BRIGHTEST = 4f;
    /** Chunks each way round the camera whose blocks moving lights are stopped by. */
    public static final int SOLID_CHUNKS = 8;
    /** Most lights that move and shine at once, and how far from the camera they do. */
    public static final int MOVING = 18;
    private static final double MOVING_SEEN = 100;
    /** How far off what somebody carries still lights up what is round it, as wide as the abyss: a patch of light that goes along the rock. */
    private static final double CARRIED_SEEN = 2400;
    /** How many of the {@value #MOVING} are kept for those. */
    private static final int FAR_ONES = 6;
    /** Bricks and chunks handed to the graphics card in a frame, at most. */
    private static final int SENT = 24;
    private static final int JOBS = 12;
    private static final long PRIORITY = 30;

    /** Who draws: gets the boxes' bricks and the blocks that stop light. */
    public interface Sink {
        /**
         * A brick's cells, x fastest, then z, then y, four bytes each: {@code colour} is the root of the light and whether the cell is open, {@code way}
         * where it comes from, as signed bytes, as long as the light is strong, and whether a lamp that burns is there itself. Both null: it is dark there.
         *
         * @param x the brick's place in the box, 0 to {@value #BRICKS_WIDE}
         */
        void brick(int level, int x, int y, int z, byte[] colour, byte[] way);

        /** A chunk's bits ({@link Solids}) and its place among the {@value #SOLID_CHUNKS} each way. */
        void solids(int x, int y, int z, int[] bits);
    }

    /** What {@link #at} finds. */
    public static final class Lit {
        /** How strongly lamps light the place: about 1.4 next to a lantern, 0.6 at 5 blocks, 0.2 at 10, 0 in the dark. */
        public float level;
        /** Whose light is the strongest there, or null; and where that comes from. */
        public Object by;
        public double x;
        public double y;
        public double z;
        private float most;

        void clear() {
            level = most = 0;
            by = null;
        }

        private void add(float light, Object whose, double lx, double ly, double lz) {
            level += light;
            if (light > most) {
                most = light;
                by = whose;
                x = lx;
                y = ly;
                z = lz;
            }
        }
    }

    /** One of the boxes round the camera. */
    private static final class Box {
        /** The brick with the least coordinates in it. */
        int bx;
        int by;
        int bz;
        boolean placed;
        /** Which lamps shine into a brick, by its place. */
        final LongMap<List<Lamp>> lamps = new LongMap<>();
        final boolean[] filled = new boolean[SLOTS];
        final boolean[] dirty = new boolean[SLOTS];
        final boolean[] working = new boolean[SLOTS];
        /** Counts up when what a slot shows is another brick. */
        final int[] turn = new int[SLOTS];
        final ArrayDeque<Integer> todo = new ArrayDeque<>();
    }

    private record Done(int level, int slot, int turn, byte[] colour, byte[] way) {
    }

    private record Known(long pos, int[] bits, Chunk chunk, int version, boolean made) {
    }

    private record Scratch(ProceduralGenerator generator, VoxelData voxels) {
    }

    private final World world;
    private final JobSystem jobs;
    private final ThreadLocal<Scratch> scratch;
    private final Box[] boxes = {new Box(), new Box(), new Box()};
    private final List<Lamp> all = new ArrayList<>();
    /** Lamps whose surroundings aren't all known yet. */
    private final ArrayDeque<Lamp> waiting = new ArrayDeque<>();
    private final ConcurrentLinkedQueue<Lamp> reached = new ConcurrentLinkedQueue<>();
    private final ConcurrentLinkedQueue<Done> done = new ConcurrentLinkedQueue<>();
    private final LongMap<int[]> solids = new LongMap<>();
    private final LongMap<Boolean> asked = new LongMap<>();
    private final ConcurrentLinkedQueue<Known> known = new ConcurrentLinkedQueue<>();
    private int inFlight;

    /** Which chunk each place of the window of solid blocks shows, and which of them are still to be sent. */
    private final long[] solidShown = new long[SOLID_CHUNKS * SOLID_CHUNKS * SOLID_CHUNKS];
    private final boolean[] solidStale = new boolean[solidShown.length];
    private int solidsToSend;
    private int sx = Integer.MIN_VALUE;
    private int sy;
    private int sz;

    /** Moving lights of the frame, eight numbers each: x, y, z from the world's middle, reach, colour, distance. */
    private double[] mover = new double[8 * 32];
    private Object[] moverBy = new Object[32];
    private final java.util.BitSet carried = new java.util.BitSet();
    /** How much of what is carried shows far off. */
    private float dark;
    private int movers;
    /** Of the frame before: what the game asks between frames. */
    private double[] shone = new double[8 * 32];
    private Object[] shoneBy = new Object[32];
    private int shones;
    private double cx;
    private double cy;
    private double cz;

    /** What {@link #chosen} fills: where from the world's middle and how far, four numbers each, and three for the colour. */
    public final float[] places = new float[4 * MOVING];
    public final float[] colours = new float[3 * MOVING];
    /** Which of {@link #mover} they are. */
    private final int[] picked = new int[MOVING];

    public Lights(World world, JobSystem jobs, Supplier<ProceduralGenerator> generators) {
        this.world = world;
        this.jobs = jobs;
        scratch = ThreadLocal.withInitial(() -> new Scratch(generators.get(), new VoxelData()));
        world.watch(new World.Watcher() {
            @Override
            public void loaded(Chunk chunk) {
                chunkLoaded(chunk);
            }

            @Override
            public void changed(int x, int y, int z) {
                blockChanged(x, y, z);
            }
        });
        Arrays.fill(solidShown, Long.MIN_VALUE);
    }

    // ------------------------------------------------------------------ lamps

    /** Puts up a lamp that isn't lit yet. */
    public Lamp add(double x, double y, double z, float r, float g, float b, float far) {
        Lamp lamp = new Lamp(x, y, z, r, g, b, far);
        all.add(lamp);
        return lamp;
    }

    /** Lights a lamp or puts it out. */
    public void light(Lamp lamp, boolean on) {
        if (lamp.lit == on || lamp.gone) {
            return;
        }
        lamp.lit = on;
        for (int level = 0; level < LEVELS; level++) {
            each(level, lamp, on ? 1 : -1);
        }
        if (on) {
            want(lamp);
        }
    }

    public void remove(Lamp lamp) {
        light(lamp, false);
        lamp.gone = true;
        all.remove(lamp);
    }

    /** Puts a lamp into the bricks it shines into, or takes it out, and has them worked out again; 0 for only that. */
    private void each(int level, Lamp lamp, int what) {
        Box box = boxes[level];
        int size = BRICK * CELL[level];
        int r = Reach.radius(lamp.far);
        int x1 = Math.floorDiv((int) Math.floor(lamp.x) + r, size);
        int y1 = Math.floorDiv((int) Math.floor(lamp.y) + r, size);
        int z1 = Math.floorDiv((int) Math.floor(lamp.z) + r, size);
        for (int y = Math.floorDiv((int) Math.floor(lamp.y) - r, size); y <= y1; y++) {
            for (int z = Math.floorDiv((int) Math.floor(lamp.z) - r, size); z <= z1; z++) {
                for (int x = Math.floorDiv((int) Math.floor(lamp.x) - r, size); x <= x1; x++) {
                    long key = ChunkPos.pack(x, y, z);
                    List<Lamp> there = box.lamps.get(key);
                    if (what > 0) {
                        if (there == null) {
                            box.lamps.put(key, there = new ArrayList<>(4));
                        }
                        there.add(lamp);
                    } else if (what < 0 && there != null) {
                        there.remove(lamp);
                        if (there.isEmpty()) {
                            box.lamps.remove(key);
                        }
                    }
                    if (what <= 0 || lamp.reach != null) {
                        soil(box, x, y, z);
                    }
                }
            }
        }
    }

    private static int slot(int x, int y, int z) {
        return (Math.floorMod(y, BRICKS_HIGH) * BRICKS_WIDE + Math.floorMod(z, BRICKS_WIDE)) * BRICKS_WIDE + Math.floorMod(x, BRICKS_WIDE);
    }

    private static boolean holds(Box box, int x, int y, int z) {
        return box.placed && x >= box.bx && x < box.bx + BRICKS_WIDE && y >= box.by && y < box.by + BRICKS_HIGH && z >= box.bz && z < box.bz + BRICKS_WIDE;
    }

    /** A brick shows what isn't so any more. */
    private void soil(Box box, int x, int y, int z) {
        if (holds(box, x, y, z)) {
            int slot = slot(x, y, z);
            if (!box.dirty[slot]) {
                box.dirty[slot] = true;
                box.todo.add(slot);
            }
        }
    }

    /** Has it found out what a lamp lights, if anybody can see that. */
    private void want(Lamp lamp) {
        if (lamp.lit && lamp.stale && !lamp.waits && !lamp.working && inBox(lamp)) {
            lamp.waits = true;
            waiting.add(lamp);
        }
    }

    private boolean inBox(Lamp lamp) {
        int size = BRICK * CELL[LEVELS - 1];
        return holds(boxes[LEVELS - 1], Math.floorDiv((int) Math.floor(lamp.x), size), Math.floorDiv((int) Math.floor(lamp.y), size), Math.floorDiv((int) Math.floor(lamp.z), size));
    }

    /** A lamp somebody says every frame burns. */
    private static final class Said {
        Lamp lamp;
        int frame;
    }

    private final java.util.Map<Object, Said> said = new java.util.HashMap<>();
    private int frame;

    /**
     * A light that keeps its place as long as it burns: whoever has it says so every frame, and it goes out when they don't.
     *
     * @param key which light it is, always the same thing for the same one
     * @param by  whose it is, for whoever asks what lights a place
     */
    public void still(Object key, double x, double y, double z, float r, float g, float b, float far, Object by) {
        still(key, x, y, z, r, g, b, far, 0.8, by);
    }

    /** The same, with the flames in the world's blocks round it that glow because of it, this far each way. */
    public void still(Object key, double x, double y, double z, float r, float g, float b, float far, double glows, Object by) {
        if (far <= 0) {
            return;
        }
        Said s = said.computeIfAbsent(key, k -> new Said());
        s.frame = frame;
        Lamp l = s.lamp;
        if (l == null || squared(l.x - x, l.y - y, l.z - z) > 0.0025 || l.r != r || l.g != g || l.b != b || l.far != far) {
            if (l != null) {
                remove(l);
            }
            s.lamp = l = add(x, y, z, r, g, b, far);
            l.by = by;
            l.glows(x - glows, y - glows, z - glows, x + glows, y + glows, z + glows);
            light(l, true);
        }
    }

    // ------------------------------------------------------------------ lights that move

    /** A new frame: whatever moves says again where it is. */
    public void begin() {
        double[] m = shone;
        shone = mover;
        mover = m;
        Object[] b = shoneBy;
        shoneBy = moverBy;
        moverBy = b;
        shones = movers;
        movers = 0;
        carried.clear();
        if (!said.isEmpty()) {
            said.values().removeIf(s -> {
                if (s.frame != frame) {
                    remove(s.lamp);
                }
                return s.frame != frame;
            });
        }
        frame++;
    }

    /**
     * A light that may be somewhere else in the next frame.
     *
     * @param far how far it reaches, in blocks; nothing for 0
     * @param by  whose it is, for whoever asks what lights a place
     */
    public void moving(double x, double y, double z, float r, float g, float b, float far, Object by) {
        if (far <= 0) {
            return;
        }
        if (movers == moverBy.length) {
            mover = Arrays.copyOf(mover, mover.length * 2);
            moverBy = Arrays.copyOf(moverBy, movers * 2);
        }
        int i = movers * 8;
        mover[i] = x;
        mover[i + 1] = y;
        mover[i + 2] = z;
        mover[i + 3] = far;
        mover[i + 4] = r;
        mover[i + 5] = g;
        mover[i + 6] = b;
        moverBy[movers++] = by;
    }

    /** The same for a light somebody goes about with: that is to be seen from much further off, as far as it is dark ({@code dark}, 0 to 1). By day it is like any other. */
    public void carried(double x, double y, double z, float r, float g, float b, float far, float dark, Object by) {
        if (far > 0) {
            this.dark = dark;
            carried.set(movers, dark > 0);
            moving(x, y, z, r, g, b, far, by);
        }
    }

    /** Picks the moving lights that matter most to who stands there, into {@link #places} and {@link #colours}; says how many. */
    public int chosen(double x, double y, double z) {
        for (int i = 0; i < movers; i++) {
            double dx = mover[i * 8] - x;
            double dy = mover[i * 8 + 1] - y;
            double dz = mover[i * 8 + 2] - z;
            double away = Math.sqrt(dx * dx + dy * dy + dz * dz);
            // Those far off give way to those close by, and are let go of slowly.
            mover[i * 8 + 7] = Math.max(0, away - mover[i * 8 + 3]);
        }
        // What is carried far off has places of its own, or a few glowing creatures close by would put it out.
        int near = chosen(0, MOVING - FAR_ONES, 0, MOVING_SEEN, 12);
        return chosen(near, FAR_ONES, MOVING_SEEN, CARRIED_SEEN, 150);
    }

    /** The nearest so many of those from one distance to another, after the {@code k} there are already; the last of them fade over {@code fades} blocks. Says how many there are then. */
    private int chosen(int k, int room, double from, double to, double fades) {
        boolean far = from > 0;
        double limit = to;
        double last = from;
        int lastAt = -1;
        int first = k;
        while (true) {
            int best = -1;
            for (int i = 0; i < movers; i++) {
                double a = mover[i * 8 + 7];
                if (a < to && (!far || carried.get(i)) && (a > last || a == last && i > lastAt) && (best < 0 || a < mover[best * 8 + 7])) {
                    best = i;
                }
            }
            if (best < 0) {
                break;
            }
            last = mover[best * 8 + 7];
            lastAt = best;
            if (k == first + room) {
                limit = last;
                break;
            }
            picked[k++] = best;
        }
        for (int n = first; n < k; n++) {
            int m = picked[n] * 8;
            double a = mover[m + 7];
            float share = (float) Math.clamp((limit - a) / Math.min(fades, limit * 0.2 + 1e-3), 0, 1);
            System.arraycopy(new float[]{(float) mover[m], (float) mover[m + 1], (float) mover[m + 2], (float) mover[m + 3]}, 0, places, n * 4, 4);
            if (far) {
                // The blocks there aren't on the card, and the ground is rough: it is lit all round. The glow is wider and stronger the further off it is, or nothing of it would be left:
                // that, and no flame, is what is seen of a light across the abyss.
                float f = (float) Math.min(1, (a - MOVING_SEEN) / 240);
                double wide = mover[m + 3] * (1 + 2.4 * f) + Math.max(0, a - 700) * 0.035;
                places[n * 4 + 3] = (float) -wide;
                share *= (1 + 2.2f * f + (float) Math.max(0, a - 400) / 350) * dark;
            } else if (carried.get(picked[n]) && limit == to) {
                share = 1; // it goes over into the far ones
            }
            for (int c = 0; c < 3; c++) {
                colours[n * 3 + c] = (float) mover[m + 4 + c] * share;
            }
        }
        return k;
    }

    // ------------------------------------------------------------------ asking

    /** How lit a place is by lamps and lights that move, and by what most; not by the sky. */
    public Lit at(double x, double y, double z, Lit out) {
        out.clear();
        int bx = (int) Math.floor(x);
        int by = (int) Math.floor(y);
        int bz = (int) Math.floor(z);
        List<Lamp> near = boxes[0].lamps.get(ChunkPos.pack(bx >> 4, by >> 4, bz >> 4));
        if (near != null) {
            for (Lamp lamp : near) {
                Reach reach = lamp.reach;
                float full;
                if (reach != null) {
                    full = reach.at(bx, by, bz);
                } else {
                    full = Reach.falloff(squared(lamp.x - x, lamp.y - y, lamp.z - z), lamp.far);
                    if (full > 0.004f && !clear(x, y, z, lamp.x, lamp.y, lamp.z)) {
                        full = 0;
                    }
                }
                if (full > 0) {
                    out.add(full * Math.max(lamp.r, Math.max(lamp.g, lamp.b)), lamp.by == null ? lamp : lamp.by, lamp.x, lamp.y, lamp.z);
                }
            }
        }
        // While a frame's lights are being said, those of the one before are complete.
        for (int i = 0; i < shones; i++) {
            double lx = shone[i * 8];
            double ly = shone[i * 8 + 1];
            double lz = shone[i * 8 + 2];
            float full = Reach.falloff(squared(lx - x, ly - y, lz - z), (float) shone[i * 8 + 3]);
            if (full > 0.004f && clear(x, y, z, lx, ly, lz)) {
                out.add(full * (float) Math.max(shone[i * 8 + 4], Math.max(shone[i * 8 + 5], shone[i * 8 + 6])), shoneBy[i], lx, ly, lz);
            }
        }
        return out;
    }

    /** One light of the moment, as {@link #around} tells of it. */
    public interface Seen {
        void light(double x, double y, double z, float far, float strong, Object by);
    }

    /** Tells of every light that burns within so many blocks of a place, whatever is between: lamps and those that move. */
    public void around(double x, double y, double z, double within, Seen seen) {
        for (Lamp lamp : all) {
            if (lamp.lit && squared(lamp.x - x, lamp.y - y, lamp.z - z) < within * within) {
                seen.light(lamp.x, lamp.y, lamp.z, lamp.far, Math.max(lamp.r, Math.max(lamp.g, lamp.b)), lamp.by == null ? lamp : lamp.by);
            }
        }
        for (int i = 0; i < shones; i++) {
            if (squared(shone[i * 8] - x, shone[i * 8 + 1] - y, shone[i * 8 + 2] - z) < within * within) {
                seen.light(shone[i * 8], shone[i * 8 + 1], shone[i * 8 + 2], (float) shone[i * 8 + 3],
                        (float) Math.max(shone[i * 8 + 4], Math.max(shone[i * 8 + 5], shone[i * 8 + 6])), shoneBy[i]);
            }
        }
    }

    /** A lamp that burns and stays where it is, as {@link #burning} tells of it. */
    public interface Burning {
        void lamp(double x, double y, double z, float far, float r, float g, float b);
    }

    /** Tells of every lamp that stays where it is and lights something by now, within so many blocks of a place. */
    public void burning(double x, double y, double z, double within, Burning seen) {
        for (int i = 0; i < all.size(); i++) {
            Lamp lamp = all.get(i);
            if (lamp.lit && lamp.reach != null && squared(lamp.x - x, lamp.y - y, lamp.z - z) < within * within) {
                seen.lamp(lamp.x, lamp.y, lamp.z, lamp.far, lamp.r, lamp.g, lamp.b);
            }
        }
    }

    /** How strongly a light that reaches {@code far} shines so far off, the distance squared, on what is turned to it. */
    public static float falloff(double squared, float far) {
        return Reach.falloff(squared, far);
    }

    private static double squared(double x, double y, double z) {
        return x * x + y * y + z * z;
    }

    /** Whether light gets from one place to another: no block in between stops it. The blocks both are in don't count. */
    public boolean clear(double x, double y, double z, double tx, double ty, double tz) {
        double dx = tx - x;
        double dy = ty - y;
        double dz = tz - z;
        int m = (int) Math.floor(x);
        int k = (int) Math.floor(y);
        int j = (int) Math.floor(z);
        int em = (int) Math.floor(tx);
        int ek = (int) Math.floor(ty);
        int ej = (int) Math.floor(tz);
        double im = 1 / Math.max(1e-9, Math.abs(dx));
        double ik = 1 / Math.max(1e-9, Math.abs(dy));
        double ij = 1 / Math.max(1e-9, Math.abs(dz));
        double tm = (dx > 0 ? m + 1 - x : x - m) * im;
        double tk = (dy > 0 ? k + 1 - y : y - k) * ik;
        double tj = (dz > 0 ? j + 1 - z : z - j) * ij;
        Chunk chunk = null;
        long at = Long.MIN_VALUE;
        for (int steps = 0; steps < 400; steps++) {
            if (Math.min(tm, Math.min(tk, tj)) >= 1) {
                return true;
            }
            if (tm < tk && tm < tj) {
                m += dx > 0 ? 1 : -1;
                tm += im;
            } else if (tk < tj) {
                k += dy > 0 ? 1 : -1;
                tk += ik;
            } else {
                j += dz > 0 ? 1 : -1;
                tj += ij;
            }
            if (m == em && k == ek && j == ej) {
                return true;
            }
            long pos = ChunkPos.pack(m >> 5, k >> 5, j >> 5);
            if (pos != at) {
                at = pos;
                chunk = world.getChunk(pos);
            }
            if (chunk != null && Solids.stops(chunk, m & 31, k & 31, j & 31)) {
                return false;
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ every frame

    /** Has the boxes follow the camera and hands what is new to {@code sink}. */
    public void update(double x, double y, double z, Sink sink) {
        cx = x;
        cy = y;
        cz = z;
        boolean far = false;
        for (int level = 0; level < LEVELS; level++) {
            far |= follow(level, sink);
        }
        if (far) { // the largest box has moved: other lamps are to be seen
            for (Lamp lamp : all) {
                want(lamp);
            }
        }
        takeKnown();
        reachOut();
        for (Lamp lamp; (lamp = reached.poll()) != null; ) {
            inFlight--;
            lamp.working = false;
            if (lamp.lit) {
                for (int level = 0; level < LEVELS; level++) {
                    each(level, lamp, 0);
                }
            }
            want(lamp);
        }
        int sent = 0;
        for (Done d; sent < SENT && (d = done.poll()) != null; ) {
            inFlight--;
            Box box = boxes[d.level];
            box.working[d.slot] = false;
            if (box.turn[d.slot] == d.turn && !(d.colour == null && !box.filled[d.slot])) {
                send(sink, d.level, d.slot, d.colour, d.way);
                box.filled[d.slot] = d.colour != null;
                sent++;
            }
        }
        for (int level = 0; level < LEVELS; level++) {
            work(level);
        }
        sendSolids(sink, SENT - sent + 8);
    }

    private static void send(Sink sink, int level, int slot, byte[] colour, byte[] way) {
        sink.brick(level, slot % BRICKS_WIDE, slot / (BRICKS_WIDE * BRICKS_WIDE), slot / BRICKS_WIDE % BRICKS_WIDE, colour, way);
    }

    /** Whether nothing is left to be worked out or sent: for pictures. */
    public boolean settled() {
        return inFlight == 0 && waiting.isEmpty() && done.isEmpty() && reached.isEmpty() && solidsToSend == 0
                && boxes[0].todo.isEmpty() && boxes[1].todo.isEmpty() && boxes[2].todo.isEmpty();
    }

    /** Where the middle of a level's box is along an axis, 0 to 2. */
    public float middle(int level, int axis) {
        Box box = boxes[level];
        int size = BRICK * CELL[level];
        return switch (axis) {
            case 0 -> (box.bx + BRICKS_WIDE / 2f) * size;
            case 1 -> (box.by + BRICKS_HIGH / 2f) * size;
            default -> (box.bz + BRICKS_WIDE / 2f) * size;
        };
    }

    /** Whether any lamp lights anything in the boxes. */
    public boolean any() {
        return boxes[LEVELS - 1].lamps.size > 0;
    }

    private static int first(double at, int size, int across, int was, boolean placed) {
        double from = at / size - across / 2.0;
        // Only once the camera is well into the next brick, or it would come and go with every step.
        return placed && Math.abs(from - was) < 0.8 ? was : (int) Math.round(from);
    }

    private boolean follow(int level, Sink sink) {
        Box box = boxes[level];
        int size = BRICK * CELL[level];
        int bx = first(cx, size, BRICKS_WIDE, box.bx, box.placed);
        int by = first(cy, size, BRICKS_HIGH, box.by, box.placed);
        int bz = first(cz, size, BRICKS_WIDE, box.bz, box.placed);
        if (box.placed && bx == box.bx && by == box.by && bz == box.bz) {
            return false;
        }
        int ox = box.bx;
        int oy = box.by;
        int oz = box.bz;
        boolean had = box.placed;
        box.bx = bx;
        box.by = by;
        box.bz = bz;
        box.placed = true;
        for (int y = by; y < by + BRICKS_HIGH; y++) {
            for (int z = bz; z < bz + BRICKS_WIDE; z++) {
                for (int x = bx; x < bx + BRICKS_WIDE; x++) {
                    if (had && x >= ox && x < ox + BRICKS_WIDE && y >= oy && y < oy + BRICKS_HIGH && z >= oz && z < oz + BRICKS_WIDE) {
                        continue;
                    }
                    int slot = slot(x, y, z);
                    box.turn[slot]++;
                    if (box.filled[slot]) {
                        send(sink, level, slot, null, null);
                        box.filled[slot] = false;
                    }
                    if (box.lamps.containsKey(ChunkPos.pack(x, y, z))) {
                        soil(box, x, y, z);
                    }
                }
            }
        }
        return level == LEVELS - 1;
    }

    /** Works out bricks that show what isn't so any more. */
    private void work(int level) {
        Box box = boxes[level];
        for (int n = box.todo.size(); n > 0 && inFlight < JOBS * 2; n--) {
            int slot = box.todo.poll();
            if (box.working[slot]) { // again once that is done
                box.todo.add(slot);
                continue;
            }
            box.dirty[slot] = false;
            int x = box.bx + Math.floorMod(slot % BRICKS_WIDE - box.bx, BRICKS_WIDE);
            int z = box.bz + Math.floorMod(slot / BRICKS_WIDE % BRICKS_WIDE - box.bz, BRICKS_WIDE);
            int y = box.by + Math.floorMod(slot / (BRICKS_WIDE * BRICKS_WIDE) - box.by, BRICKS_HIGH);
            List<Lamp> there = box.lamps.get(ChunkPos.pack(x, y, z));
            List<Lamp> lamps = new ArrayList<>();
            if (there != null) {
                for (Lamp lamp : there) {
                    if (lamp.reach != null) {
                        lamps.add(lamp);
                    }
                }
            }
            box.working[slot] = true;
            inFlight++;
            int turn = box.turn[slot];
            if (lamps.isEmpty()) {
                done.add(new Done(level, slot, turn, null, null));
                continue;
            }
            int[] bits = level == 0 ? solids.get(ChunkPos.pack(x >> 1, y >> 1, z >> 1)) : null;
            jobs.submit(new JobSystem.Job(PRIORITY + level) {
                @Override
                protected void execute() {
                    done.add(sum(level, slot, turn, x * BRICK, y * BRICK, z * BRICK, lamps, bits));
                }
            });
        }
    }

    /** Adds up what lamps shine into a brick, whose first cell is number (x0, y0, z0) of its level. */
    private static Done sum(int level, int slot, int turn, int x0, int y0, int z0, List<Lamp> lamps, int[] bits) {
        byte[] colour = new byte[BRICK * BRICK * BRICK * 4];
        byte[] way = new byte[colour.length];
        float cell = CELL[level];
        boolean any = false;
        for (int k = 0, i = 0; k < BRICK; k++) {
            for (int j = 0; j < BRICK; j++) {
                for (int m = 0; m < BRICK; m++, i += 4) {
                    int x = x0 + m;
                    int y = y0 + k;
                    int z = z0 + j;
                    if (bits != null && Solids.at(bits, x, y, z)) {
                        continue;
                    }
                    colour[i + 3] = (byte) 255;
                    float r = 0;
                    float g = 0;
                    float b = 0;
                    float wx = 0;
                    float wy = 0;
                    float wz = 0;
                    float all = 0;
                    for (int l = 0; l < lamps.size(); l++) {
                        Lamp lamp = lamps.get(l);
                        float light = level == 0 ? lamp.reach.at(x, y, z) : lamp.reach.atCoarse(level, x, y, z);
                        if (light <= 0) {
                            continue;
                        }
                        r += light * lamp.r;
                        g += light * lamp.g;
                        b += light * lamp.b;
                        float dx = (float) (lamp.x - (x + 0.5) * cell);
                        float dy = (float) (lamp.y - (y + 0.5) * cell);
                        float dz = (float) (lamp.z - (z + 0.5) * cell);
                        // Within a coarse cell it comes from all sides.
                        float d = light / (float) Math.sqrt(dx * dx + dy * dy + dz * dz + cell * cell * 0.3f);
                        wx += dx * d;
                        wy += dy * d;
                        wz += dz * d;
                        all += light;
                    }
                    if (all <= 0) {
                        continue;
                    }
                    any = true;
                    float strong = Math.min(1, (float) Math.sqrt(Math.max(r, Math.max(g, b)) / BRIGHTEST)) / all * 127;
                    colour[i] = root(r);
                    colour[i + 1] = root(g);
                    colour[i + 2] = root(b);
                    way[i] = (byte) (wx * strong);
                    way[i + 1] = (byte) (wy * strong);
                    way[i + 2] = (byte) (wz * strong);
                }
            }
        }
        // Where a flame itself is, for it to glow.
        for (int l = 0; l < lamps.size(); l++) {
            Lamp lamp = lamps.get(l);
            int mx = Math.min(BRICK - 1, (int) Math.floor((lamp.gx1 - 0.01f) / cell) - x0);
            int mj = Math.min(BRICK - 1, (int) Math.floor((lamp.gz1 - 0.01f) / cell) - z0);
            int mk = Math.min(BRICK - 1, (int) Math.floor((lamp.gy1 - 0.01f) / cell) - y0);
            for (int k = Math.max(0, (int) Math.floor((lamp.gy0 + 0.01f) / cell) - y0); k <= mk; k++) {
                for (int j = Math.max(0, (int) Math.floor((lamp.gz0 + 0.01f) / cell) - z0); j <= mj; j++) {
                    for (int m = Math.max(0, (int) Math.floor((lamp.gx0 + 0.01f) / cell) - x0); m <= mx; m++) {
                        way[((k * BRICK + j) * BRICK + m) * 4 + 3] = 127;
                        any = true;
                    }
                }
            }
        }
        return any ? new Done(level, slot, turn, colour, way) : new Done(level, slot, turn, null, null);
    }

    private static byte root(float light) {
        return (byte) Math.min(255, Math.round(255 * (float) Math.sqrt(light / BRIGHTEST)));
    }

    // ------------------------------------------------------------------ the blocks that stop light

    /** Starts working out what lamps light whose surroundings are known by now, and asks for those of the others. */
    private void reachOut() {
        for (int n = Math.min(waiting.size(), 48); n > 0 && inFlight < JOBS; n--) {
            Lamp lamp = waiting.poll();
            if (!lamp.lit || !inBox(lamp)) {
                lamp.waits = false;
                continue;
            }
            int r = Reach.radius(lamp.far);
            int x0 = (int) Math.floor(lamp.x) - r >> 5;
            int y0 = (int) Math.floor(lamp.y) - r >> 5;
            int z0 = (int) Math.floor(lamp.z) - r >> 5;
            int acrossX = ((int) Math.floor(lamp.x) + r >> 5) - x0 + 1;
            int acrossY = ((int) Math.floor(lamp.y) + r >> 5) - y0 + 1;
            int acrossZ = ((int) Math.floor(lamp.z) + r >> 5) - z0 + 1;
            int[][] round = new int[acrossX * acrossY * acrossZ][];
            boolean whole = true;
            for (int i = 0; i < round.length; i++) {
                round[i] = solidsOf(x0 + i % acrossX, y0 + i / (acrossX * acrossZ), z0 + i / acrossX % acrossZ, true);
                whole &= round[i] != null;
            }
            if (!whole) {
                waiting.add(lamp);
                continue;
            }
            lamp.waits = false;
            lamp.stale = false;
            lamp.working = true;
            inFlight++;
            jobs.submit(new JobSystem.Job(PRIORITY) {
                @Override
                protected void execute() {
                    try {
                        lamp.reach = new Reach(lamp.x, lamp.y, lamp.z, lamp.far, round, acrossX, acrossZ);
                    } finally {
                        reached.add(lamp);
                    }
                }
            });
        }
    }

    /** The bits of a chunk, or null while they aren't known: then they will be, made for it if {@code make} and the chunk isn't loaded. */
    private int[] solidsOf(int x, int y, int z, boolean make) {
        long pos = ChunkPos.pack(x, y, z);
        int[] bits = solids.get(pos);
        if (bits != null || asked.containsKey(pos)) {
            return bits;
        }
        Chunk chunk = world.getChunk(pos);
        if (chunk != null) {
            look(chunk);
        } else if (make) {
            asked.put(pos, true);
            jobs.submit(new JobSystem.Job(PRIORITY + 20) {
                @Override
                protected void execute() {
                    Scratch s = scratch.get();
                    s.generator.generateInto(s.voxels, x, y, z);
                    byte[] blocks = s.voxels.getBlocks();
                    Chunk made = Chunk.fromBlocks(x, y, z, blocks, s.voxels.fine().finish(blocks));
                    known.add(new Known(pos, Solids.of(made), made, made.version(), true));
                }
            });
        }
        return null;
    }

    private void look(Chunk chunk) {
        asked.put(chunk.pos(), true);
        int version = chunk.version();
        jobs.submit(new JobSystem.Job(PRIORITY - 1) {
            @Override
            protected void execute() {
                known.add(new Known(chunk.pos(), Solids.of(chunk), chunk, version, false));
            }
        });
    }

    private void takeKnown() {
        for (Known k; (k = known.poll()) != null; ) {
            asked.remove(k.pos);
            Chunk now = world.getChunk(k.pos);
            if (now != null && (now != k.chunk || now.version() != k.version)) {
                look(now); // it has been loaded, or something in it has changed, since
                continue;
            }
            int[] bits = k.bits;
            WorldEdits edits = world.edits();
            if (k.made && edits != null) {
                edits.applyTo(k.chunk);
                if (k.chunk.version() != k.version) {
                    bits = Solids.of(k.chunk);
                }
            }
            put(k.pos, bits);
        }
    }

    private void put(long pos, int[] bits) {
        int[] before = solids.put(pos, bits);
        int x = ChunkPos.x(pos);
        int y = ChunkPos.y(pos);
        int z = ChunkPos.z(pos);
        if (before != null && !Arrays.equals(before, bits)) {
            for (int i = 0; i < 8; i++) {
                shaken(x * 2 + (i & 1), y * 2 + (i >> 1 & 1), z * 2 + (i >> 2));
            }
        }
        if (before == null || !Arrays.equals(before, bits)) {
            solidsChanged(x, y, z);
        }
    }

    /** Blocks in a brick are other than they were: the lamps that shine into it light other things now. */
    private void shaken(int bx, int by, int bz) {
        List<Lamp> there = boxes[0].lamps.get(ChunkPos.pack(bx, by, bz));
        if (there != null) {
            for (Lamp lamp : there) {
                lamp.stale = true;
                want(lamp);
            }
        }
    }

    private void chunkLoaded(Chunk chunk) {
        long pos = chunk.pos();
        boolean seen = solidShown[solidSlot(ChunkPos.x(pos), ChunkPos.y(pos), ChunkPos.z(pos))] == pos;
        if ((seen || solids.containsKey(pos)) && !asked.containsKey(pos)) {
            look(chunk);
        }
    }

    private void blockChanged(int x, int y, int z) {
        long pos = ChunkPos.pack(x >> 5, y >> 5, z >> 5);
        int[] bits = solids.get(pos);
        Chunk chunk = world.getChunk(pos);
        if (bits == null || chunk == null) {
            return;
        }
        boolean stops = Solids.stops(chunk, x & 31, y & 31, z & 31);
        if (stops == Solids.at(bits, x, y, z)) {
            return;
        }
        bits = bits.clone(); // a worker may be reading the old ones
        bits[(y & 31) << 5 | z & 31] ^= 1 << (x & 31);
        solids.put(pos, bits);
        solidsChanged(x >> 5, y >> 5, z >> 5);
        shaken(x >> 4, y >> 4, z >> 4);
    }

    private static int solidSlot(int x, int y, int z) {
        return ((y & SOLID_CHUNKS - 1) * SOLID_CHUNKS + (z & SOLID_CHUNKS - 1)) * SOLID_CHUNKS + (x & SOLID_CHUNKS - 1);
    }

    private void solidsChanged(int x, int y, int z) {
        int slot = solidSlot(x, y, z);
        if (solidShown[slot] == ChunkPos.pack(x, y, z) && !solidStale[slot]) {
            solidStale[slot] = true;
            solidsToSend++;
        }
    }

    /** Keeps the window of solid blocks round the camera, and sends so many chunks of it that are new. */
    private void sendSolids(Sink sink, int most) {
        int x = (int) Math.round(cx / 32) - SOLID_CHUNKS / 2;
        int y = (int) Math.round(cy / 32) - SOLID_CHUNKS / 2;
        int z = (int) Math.round(cz / 32) - SOLID_CHUNKS / 2;
        if (x != sx || y != sy || z != sz) {
            sx = x;
            sy = y;
            sz = z;
            solidsToSend = 0;
            for (int i = 0; i < solidShown.length; i++) {
                int wx = x + (i % SOLID_CHUNKS - x & SOLID_CHUNKS - 1);
                int wz = z + (i / SOLID_CHUNKS % SOLID_CHUNKS - z & SOLID_CHUNKS - 1);
                int wy = y + (i / (SOLID_CHUNKS * SOLID_CHUNKS) - y & SOLID_CHUNKS - 1);
                long pos = ChunkPos.pack(wx, wy, wz);
                if (solidShown[i] != pos) {
                    solidShown[i] = pos;
                    solidStale[i] = true;
                }
                solidsToSend += solidStale[i] ? 1 : 0;
            }
            if (solids.size > 6000) {
                forget();
            }
        }
        if (solidsToSend == 0) {
            return;
        }
        for (int i = 0; i < solidShown.length && most > 0; i++) {
            if (!solidStale[i]) {
                continue;
            }
            long pos = solidShown[i];
            int[] bits = solidsOf(ChunkPos.x(pos), ChunkPos.y(pos), ChunkPos.z(pos), false);
            if (bits == null && !asked.containsKey(pos)) {
                bits = Solids.NONE; // not loaded: nothing of it is drawn from here either, and it is sent when it comes
                solidStale[i] = false;
                solidsToSend--;
                sink.solids(i % SOLID_CHUNKS, i / (SOLID_CHUNKS * SOLID_CHUNKS), i / SOLID_CHUNKS % SOLID_CHUNKS, bits);
                most--;
            } else if (bits != null) {
                solidStale[i] = false;
                solidsToSend--;
                sink.solids(i % SOLID_CHUNKS, i / (SOLID_CHUNKS * SOLID_CHUNKS), i / SOLID_CHUNKS % SOLID_CHUNKS, bits);
                most--;
            }
        }
    }

    /** Drops what is known of blocks far from the camera and from any lamp that burns. */
    private void forget() {
        LongMap<int[]> kept = new LongMap<>();
        for (LongMap.Entry<int[]> e : solids.entries()) {
            double dx = ChunkPos.x(e.key) * 32 + 16 - cx;
            double dy = ChunkPos.y(e.key) * 32 + 16 - cy;
            double dz = ChunkPos.z(e.key) * 32 + 16 - cz;
            if (dx * dx + dy * dy + dz * dz < 400 * 400) {
                kept.put(e.key, e.value);
            }
        }
        solids.clear();
        solids.putAll(kept);
    }
}
