package com.example.abyss.life;

import com.example.abyss.world.gen.Kept;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.gen.island.TownMap;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.List;
import java.util.function.DoubleSupplier;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * Ways that are looked for once for a seed: it writes down everything it is asked and what it answered ({@link #keep}), and the next time ({@link #told}) it
 * answers from that, without a look at the world. The people themselves are made anew every time, so whatever is changed about them is there at once.
 * <p>
 * An answer can depend on what was asked before it. So the list only holds as long as the same is asked in the same order from the start; the
 * first question that differs ends it with {@link Other}, and all of it is worked out again.
 */
final class KeptWalks extends Walks {

    /** It is asked something else than the last time. */
    static final class Other extends RuntimeException {
        private Other() {
            super("other questions than the last time", null, false, false);
        }
    }

    static final String NAME = "ways";
    /** What the answers depend on: the world as it is generated, and how ways are looked for in it. */
    static final Class<?>[] CODE = {KeptWalks.class, Walks.class, ProceduralGenerator.class};

    private static final byte STAND = 1, EXACT = 2, GROUND = 3, FIND = 4, FIND_PLACES = 5, WIDE = 6, FAR = 7, EASY = 8, JOINT = 9, TOWARD = 10, STREET = 11, AVOID = 12,
            ROUND = 13, FORGET = 14, CUBE = 15, BLOCK = 16;

    private final long seed;
    /** What it said the last time, or null if it is writing that down. */
    private final ByteBuffer told;
    private ByteBuffer list;
    /** Whether it is asking itself. */
    private boolean busy;

    /** One that looks for every way and writes it down. */
    KeptWalks(long seed) {
        this(seed, null);
    }

    private KeptWalks(long seed, ByteBuffer told) {
        this(seed, told, new Asked(seed), new Blocks(seed));
    }

    private KeptWalks(long seed, ByteBuffer told, Asked asked, Blocks rock) {
        super(asked, rock);
        this.seed = seed;
        this.told = told;
        list = told == null ? ByteBuffer.allocate(1 << 20) : null;
        asked.walks = this;
        asked.rock = rock;
    }

    /** One that answers as it did the last time; null if there was none, or it would find other ways now. */
    static KeptWalks told(long seed, Kept files) {
        byte[] told = files.look(NAME, seed, byte[].class, CODE);
        return told == null ? null : new KeptWalks(seed, ByteBuffer.wrap(told));
    }

    /** Everybody has asked what they wanted to know: it is kept for the next time. */
    void keep(Kept files) {
        files.keep(NAME, seed, Arrays.copyOf(list.array(), list.position()), CODE);
        list = null;
    }

    // ------------------------------------------------------------------ the list

    /** Room for some more bytes. */
    private ByteBuffer room(int bytes) {
        if (list == null) {
            throw new IllegalStateException("asked after everybody had their ways"); // it would be missing in the list
        }
        if (list.remaining() < bytes) {
            list = ByteBuffer.allocate(Math.max(list.capacity() * 2, list.position() + bytes)).put(list.flip());
        }
        return list;
    }

    /** Writes a question down, or sees whether it is the one that was asked the last time. */
    private void asks(byte what, long... about) {
        if (told == null) {
            ByteBuffer to = room(1 + 8 * about.length).put(what);
            for (long a : about) {
                to.putLong(a);
            }
            return;
        }
        if (told.remaining() < 1 + 8 * about.length || told.get() != what) {
            throw new Other();
        }
        for (long a : about) {
            if (told.getLong() != a) {
                throw new Other();
            }
        }
    }

    private static long bits(double d) {
        return Double.doubleToRawLongBits(d);
    }

    private long number(LongSupplier find, byte what, long... about) {
        if (busy) {
            return find.getAsLong();
        }
        asks(what, about);
        if (told != null) {
            return told.getLong();
        }
        busy = true;
        long out;
        try {
            out = find.getAsLong();
        } finally {
            busy = false;
        }
        room(8).putLong(out);
        return out;
    }

    private double measure(DoubleSupplier find, byte what, long... about) {
        return busy ? find.getAsDouble() : Double.longBitsToDouble(number(() -> bits(find.getAsDouble()), what, about));
    }

    private Route way(Supplier<Route> find, byte what, long... about) {
        if (busy) {
            return find.get();
        }
        asks(what, about);
        if (told != null) {
            int n = told.getInt();
            return n < 0 ? null : new Route(read(n), read(n), read(n));
        }
        busy = true;
        Route out;
        try {
            out = find.get();
        } finally {
            busy = false;
        }
        int n = out == null ? -1 : out.x.length;
        room(4 + 12 * Math.max(0, n)).putInt(n);
        if (out != null) {
            write(out.x);
            write(out.y);
            write(out.z);
        }
        return out;
    }

    private void write(float[] f) {
        list.asFloatBuffer().put(f);
        list.position(list.position() + 4 * f.length);
    }

    private float[] read(int n) {
        float[] f = new float[n];
        told.asFloatBuffer().get(f);
        told.position(told.position() + 4 * n);
        return f;
    }

    /** Something it is told, which later answers depend on. */
    private void hears(Runnable takes, byte what, long... about) {
        if (busy) {
            takes.run();
            return;
        }
        asks(what, about);
        if (told == null) {
            busy = true;
            try {
                takes.run();
            } finally {
                busy = false;
            }
        }
    }

    // ------------------------------------------------------------------ all it can be asked

    /** The world for whoever asks what is somewhere: that is written down too. */
    private static final class Asked extends Blocks {
        private KeptWalks walks;
        private Blocks rock;

        Asked(long seed) {
            super(seed);
        }

        @Override
        int cube(int qx, int qy, int qz) {
            return (int) walks.number(() -> rock.cube(qx, qy, qz), CUBE, qx, qy, qz);
        }

        @Override
        int block(int x, int y, int z) {
            return (int) walks.number(() -> rock.block(x, y, z), BLOCK, x, y, z);
        }

        @Override
        int chunks() {
            return rock.chunks();
        }
    }

    @Override
    long stand(double x, double y, double z, double within) {
        return number(() -> super.stand(x, y, z, within), STAND, bits(x), bits(y), bits(z), bits(within));
    }

    @Override
    double exact(double x, double y, double z) {
        return measure(() -> super.exact(x, y, z), EXACT, bits(x), bits(y), bits(z));
    }

    @Override
    double ground(double x, double y, double z) {
        return measure(() -> super.ground(x, y, z), GROUND, bits(x), bits(y), bits(z));
    }

    @Override
    double far(long from, long to) {
        return measure(() -> super.far(from, to), FAR, from, to);
    }

    @Override
    long joint(double x, double y, double z) {
        return number(() -> super.joint(x, y, z), JOINT, bits(x), bits(y), bits(z));
    }

    @Override
    Route find(long from, long to) {
        return way(() -> super.find(from, to), FIND, from, to);
    }

    @Override
    Route find(double[] from, double[] to) {
        return way(() -> super.find(from, to), FIND_PLACES, bits(from[0]), bits(from[1]), bits(from[2]), bits(to[0]), bits(to[1]), bits(to[2]));
    }

    @Override
    Route wide(double[] from, double[] to) {
        return way(() -> super.wide(from, to), WIDE, bits(from[0]), bits(from[1]), bits(from[2]), bits(to[0]), bits(to[1]), bits(to[2]));
    }

    @Override
    Route easy(long from, long to) {
        return way(() -> super.easy(from, to), EASY, from, to);
    }

    @Override
    Route toward(double x, double y, double z, double toX, double toY, double toZ, int most) {
        return way(() -> super.toward(x, y, z, toX, toY, toZ, most), TOWARD, bits(x), bits(y), bits(z), bits(toX), bits(toY), bits(toZ), most);
    }

    @Override
    void street(TownMap.Way w) {
        hears(() -> super.street(w), STREET, w.x().length, sum(w.x()), sum(w.y()), sum(w.z()));
    }

    private static long sum(float[] f) {
        long h = 0;
        for (float v : f) {
            h = (h ^ Float.floatToRawIntBits(v)) * 0x9E3779B97F4A7C15L;
            h ^= h >>> 29;
        }
        return h;
    }

    @Override
    void avoid(double x, double z, double wide, double deep) {
        hears(() -> super.avoid(x, z, wide, deep), AVOID, bits(x), bits(z), bits(wide), bits(deep));
    }

    @Override
    Walks round(TownMap map) {
        double[] at = map.relic();
        hears(() -> super.round(map), ROUND, at == null ? 0 : bits(at[0]), at == null ? 0 : bits(at[2]));
        return this;
    }

    @Override
    void forget() {
        hears(super::forget, FORGET);
    }
}
