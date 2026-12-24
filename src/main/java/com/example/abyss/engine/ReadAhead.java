package com.example.abyss.engine;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.jar.JarFile;
import java.util.stream.Stream;

/**
 * Reads the game's classes from the disk before anything needs them, on a thread of its own. Java reads a class when it is first used, which is in the
 * middle of a frame for all that comes with the people, a bag or a storm; and where a virus scanner looks into every file that is opened, a few dozen of
 * them take longer than a frame may. They are only read: what a class sets up it still does when it is first used.
 */
public final class ReadAhead {

    private static final String CLASS = ".class";

    private ReadAhead() {
    }

    /** Begins to read all classes that lie where this one does, a folder or a jar. */
    public static void classes(Class<?> of) {
        Thread.ofPlatform().name("read ahead").daemon().priority(Thread.MIN_PRIORITY).start(() -> {
            try {
                for (String name : names(Path.of(of.getProtectionDomain().getCodeSource().getLocation().toURI()))) {
                    read(name, of.getClassLoader());
                }
            } catch (IOException | URISyntaxException | RuntimeException e) {
                System.err.println("[read ahead] classes are read as they are needed: " + e);
            }
        });
    }

    private static List<String> names(Path from) throws IOException {
        if (Files.isDirectory(from)) {
            try (Stream<Path> files = Files.walk(from)) {
                return files.map(f -> from.relativize(f).toString().replace('\\', '/')).filter(f -> f.endsWith(CLASS)).toList();
            }
        }
        try (JarFile jar = new JarFile(from.toFile())) {
            return jar.stream().map(e -> e.getName()).filter(f -> f.endsWith(CLASS)).toList();
        }
    }

    private static void read(String file, ClassLoader loader) {
        try {
            Class.forName(file.substring(0, file.length() - CLASS.length()).replace('/', '.'), false, loader);
        } catch (ClassNotFoundException | LinkageError e) {
            // Whoever needs it will say so.
        }
    }
}
