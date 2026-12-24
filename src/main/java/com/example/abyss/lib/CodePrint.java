package com.example.abyss.lib;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * A short text that says which code something was worked out by: another one as soon as anything changes in a class or in any of the game's it uses, however
 * far down. Nobody has to remember to count a version up. It goes by the compiled classes as they are run, so a changed comment changes nothing
 * unless it moves a line.
 */
public final class CodePrint {

    /** The game's own classes; of libraries only the version of libGDX counts, whose tables generators use. */
    private static final String OURS = "com/example/abyss/";

    /** One class: what it is made of, and which of ours it names. */
    private record Read(byte[] print, List<String> uses) {
    }

    private static final CodePrint RUNNING = new CodePrint(CodePrint::file);

    private final Map<String, Read> read = new ConcurrentHashMap<>();
    private final Function<String, byte[]> files;

    /** @param files gives the class file of a name with slashes */
    CodePrint(Function<String, byte[]> files) {
        this.files = files;
    }

    /** Of these classes and all they use, as they are running. */
    public static String of(Class<?>... roots) {
        return RUNNING.print(roots);
    }

    String print(Class<?>... roots) {
        MessageDigest sum = sha();
        for (String s : new String[]{System.getProperty("java.vm.version"), System.getProperty("os.arch"), com.badlogic.gdx.Version.VERSION}) {
            sum.update(s.getBytes(StandardCharsets.UTF_8));
        }
        for (String name : used(roots)) {
            sum.update(name.getBytes(StandardCharsets.UTF_8));
            sum.update(read.get(name).print);
        }
        return HexFormat.of().formatHex(sum.digest(), 0, 16);
    }

    /** The names of these classes and all of ours they use, in order. */
    TreeSet<String> used(Class<?>... roots) {
        TreeSet<String> all = new TreeSet<>();
        Deque<String> next = new ArrayDeque<>();
        Arrays.stream(roots).map(c -> c.getName().replace('.', '/')).forEach(next::add);
        while (!next.isEmpty()) {
            String name = next.poll();
            if (all.add(name)) {
                next.addAll(read.computeIfAbsent(name, this::read).uses);
            }
        }
        return all;
    }

    private Read read(String name) {
        byte[] bytes = files.apply(name);
        try {
            return new Read(sha().digest(bytes), uses(bytes));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static byte[] file(String name) {
        try (InputStream in = CodePrint.class.getClassLoader().getResourceAsStream(name + ".class")) {
            if (in == null) {
                throw new IllegalStateException("No class " + name);
            }
            return in.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static MessageDigest sha() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e); // every Java has it
        }
    }

    /** Which of ours a class file names: whatever it calls, makes or extends is in its table of constants. */
    private static List<String> uses(byte[] file) throws IOException {
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(file));
        in.skipNBytes(8);
        int n = in.readUnsignedShort();
        String[] texts = new String[n];
        int[] classes = new int[n];
        for (int i = 1; i < n; i++) {
            int tag = in.readUnsignedByte();
            switch (tag) {
                case 1 -> texts[i] = in.readUTF();
                case 7 -> classes[i] = in.readUnsignedShort();
                case 3, 4, 9, 10, 11, 12, 17, 18 -> in.skipNBytes(4);
                case 5, 6 -> {
                    in.skipNBytes(8);
                    i++; // these take two places
                }
                case 8, 16, 19, 20 -> in.skipNBytes(2);
                case 15 -> in.skipNBytes(3);
                default -> throw new IOException("Constant of kind " + tag);
            }
        }
        // Arrays are named like [Lcom/example/abyss/lib/MinQueue;
        return Arrays.stream(classes).filter(c -> c > 0).mapToObj(c -> texts[c]).map(s -> s.startsWith("[") ? s.replaceAll("^\\[+L?|;$", "") : s)
                .filter(s -> s.startsWith(OURS)).distinct().toList();
    }
}
