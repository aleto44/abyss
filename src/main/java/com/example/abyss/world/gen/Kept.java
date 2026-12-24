package com.example.abyss.world.gen;

import com.example.abyss.lib.CodePrint;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.ObjectInputFilter;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import java.util.zip.CRC32C;
import java.util.zip.CheckedOutputStream;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.Inflater;
import java.util.zip.InflaterInputStream;

/**
 * What takes seconds to work out for a seed and always comes out the same, kept in files, so that a world begins sooner the second time. A file is only ever a
 * shortcut: one that is missing, broken, cut short, of another seed or made by other code ({@link CodePrint}) is passed over, and what it held is worked
 * out anew and written again. Nothing of a player's is in them, and they can be thrown away at any time.
 * <p>
 * The game keeps things in its own folder, the checks in {@code build/kept}. Nothing is kept until {@link #in} has said where: tests work everything out.
 */
public final class Kept {

    private static final int MAGIC = 0x4B455054; // "KEPT"
    private static final String ENDS = ".kept";
    /** The files of so many seeds stay, the last ones used: some 30 MB each. */
    private static final int SEEDS = 5;
    /** Only what this game and Java's own collections are made of is read back. */
    private static final ObjectInputFilter OURS = ObjectInputFilter.Config.createFilter("com.example.abyss.**;java.lang.*;java.util.*;!*");

    private static volatile Kept here = new Kept(null);
    private static final ExecutorService WRITER = Executors.newSingleThreadExecutor(
            Thread.ofPlatform().name("keeps").daemon().priority(Thread.MIN_PRIORITY).factory());

    private final Path in;

    /** Files in a folder; with null nothing is there, nor kept. */
    public Kept(Path folder) {
        in = folder;
    }

    /** Where the game's files are from now on. */
    public static void in(Path folder) {
        here = new Kept(folder);
    }

    /** The game's files. */
    public static Kept here() {
        return here;
    }

    public boolean on() {
        return in != null;
    }

    /**
     * What the game has kept of a seed under a name, or else what {@code make} works out, which is then kept.
     *
     * @param made what it is, a class that is {@link java.io.Serializable} with all in it, and is never written to once it is made
     * @param code the classes that work it out; those they use count by themselves
     */
    public static <T> T of(String name, long seed, Class<T> made, Supplier<T> make, Class<?>... code) {
        Kept files = here;
        T there = files.look(name, seed, made, code);
        if (there == null) {
            there = make.get();
            files.keep(name, seed, there, code);
        }
        return there;
    }

    /** What is kept of a seed under a name, or null. */
    public <T> T look(String name, long seed, Class<T> made, Class<?>... code) {
        if (in == null) {
            return null;
        }
        Path file = file(name, seed);
        try {
            ByteBuffer all = ByteBuffer.wrap(Files.readAllBytes(file));
            byte[] print = new byte[32];
            if (all.getInt() != MAGIC || all.getLong() != seed) {
                throw new IOException("not what it says it is");
            }
            all.get(print);
            if (!new String(print, StandardCharsets.US_ASCII).equals(CodePrint.of(code))) {
                return null; // from before something was changed
            }
            int length = all.getInt();
            if (length != all.remaining() - Long.BYTES) {
                throw new IOException("cut short");
            }
            CRC32C sum = new CRC32C();
            sum.update(all.array(), 0, all.position() + length);
            if (sum.getValue() != all.getLong(all.position() + length)) {
                throw new IOException("damaged");
            }
            Object out;
            try (ObjectInputStream o = new ObjectInputStream(new BufferedInputStream(new InflaterInputStream(
                    new ByteArrayInputStream(all.array(), all.position(), length), new Inflater(), 1 << 16), 1 << 16))) {
                o.setObjectInputFilter(OURS);
                out = o.readObject();
            }
            use(file);
            return made.cast(out);
        } catch (NoSuchFileException e) {
            return null;
        } catch (IOException | ClassNotFoundException | RuntimeException | LinkageError | StackOverflowError e) {
            System.err.println("[kept] " + file.getFileName() + " is made anew: " + e);
            return null;
        }
    }

    /** Keeps something, on a thread of its own. */
    public void keep(String name, long seed, Object made, Class<?>... code) {
        if (in == null) {
            return;
        }
        WRITER.execute(() -> {
            Path file = file(name, seed);
            Path next = file.resolveSibling(file.getFileName() + "." + ProcessHandle.current().pid() + ".new"); // another game may be at the same
            try {
                Files.createDirectories(in);
                write(next, seed, CodePrint.of(code), made);
                Files.move(next, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                tidy();
            } catch (IOException | RuntimeException | LinkageError | StackOverflowError e) {
                System.err.println("[kept] " + file.getFileName() + " couldn't be written: " + e);
                try {
                    Files.deleteIfExists(next);
                } catch (IOException left) {
                    // Tidied up another time.
                }
            }
        });
    }

    /** Waits until all that is to be kept so far is written; for checks. */
    public static boolean settle(int seconds) {
        try {
            WRITER.submit(() -> { }).get(seconds, TimeUnit.SECONDS);
            return true;
        } catch (InterruptedException | java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException e) {
            return false;
        }
    }

    private Path file(String name, long seed) {
        return in.resolve(seed + "-" + name + ENDS);
    }

    private static void write(Path to, long seed, String print, Object made) throws IOException {
        java.io.ByteArrayOutputStream body = new java.io.ByteArrayOutputStream(1 << 20);
        Deflater fast = new Deflater(Deflater.BEST_SPEED);
        try (ObjectOutputStream o = new ObjectOutputStream(new BufferedOutputStream(new DeflaterOutputStream(body, fast, 1 << 16), 1 << 16))) {
            o.writeObject(made);
        } finally {
            fast.end();
        }
        try (OutputStream file = Files.newOutputStream(to)) {
            CheckedOutputStream summed = new CheckedOutputStream(new BufferedOutputStream(file, 1 << 16), new CRC32C());
            DataOutputStream out = new DataOutputStream(summed);
            out.writeInt(MAGIC);
            out.writeLong(seed);
            out.write(print.getBytes(StandardCharsets.US_ASCII));
            out.writeInt(body.size());
            body.writeTo(out);
            out.writeLong(summed.getChecksum().getValue());
            out.flush();
        }
    }

    /** Throws away what is kept of seeds nobody has used for long, and what was left half written a day ago. */
    private void tidy() throws IOException {
        List<Path> files;
        try (var all = Files.list(in)) {
            files = all.filter(f -> f.getFileName().toString().matches("-?\\d+-\\w+\\" + ENDS + "(\\.\\d+\\.new)?")).toList();
        }
        List<String> seeds = files.stream().filter(f -> f.toString().endsWith(ENDS)).sorted(Comparator.comparingLong(Kept::used).reversed())
                .map(Kept::seed).distinct().limit(SEEDS).toList();
        for (Path f : files) {
            if (f.toString().endsWith(ENDS) ? !seeds.contains(seed(f)) : used(f) < System.currentTimeMillis() - TimeUnit.DAYS.toMillis(1)) {
                Files.deleteIfExists(f);
            }
        }
    }

    /** Notes that a file is in use now. */
    private static void use(Path f) {
        try {
            Files.setLastModifiedTime(f, FileTime.fromMillis(System.currentTimeMillis()));
        } catch (IOException e) {
            // Somebody else has it open: it counts as used by them.
        }
    }

    private static long used(Path f) {
        try {
            return Files.getLastModifiedTime(f).toMillis();
        } catch (IOException e) {
            return 0; // gone meanwhile
        }
    }

    private static String seed(Path f) {
        String name = f.getFileName().toString();
        return name.substring(0, name.indexOf('-', 1));
    }
}
