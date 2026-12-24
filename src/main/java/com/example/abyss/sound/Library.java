package com.example.abyss.sound;

import org.lwjgl.stb.STBVorbis;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.libc.LibCStdlib;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.UnsupportedAudioFileException;
import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.ShortBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Consumer;

/**
 * Every sound's samples: from the file that is named after it if there is one ({@link Sound}), else its placeholder. They are read
 * and made on a thread of their own that gives way to everything else, and picked up one by one with {@link #next}.
 */
final class Library {

    static final String FOLDER = "/sounds/";
    private static final String[] ENDINGS = {".wav", ".ogg"};

    /**
     * @param pcm  null if there is neither a file nor a placeholder
     * @param from the file it came from, or null for its placeholder
     */
    record Made(Sound sound, Pcm pcm, String from) {
    }

    /** A folder to try sounds out in, looked at first; may be null, and need not be there. */
    private final Path own;
    private final Consumer<String> problems;
    private final Queue<Made> made = new ConcurrentLinkedQueue<>();
    private final String[] from = new String[Sound.values().length];
    private volatile Thread working;

    Library(Path own, Consumer<String> problems) {
        this.own = own;
        this.problems = problems;
    }

    /** Reads and makes all of them, again if they were before. */
    void load() {
        Thread t = Thread.ofPlatform().name("sounds").daemon().priority(Thread.MIN_PRIORITY).unstarted(() -> {
            for (Sound s : Sound.values()) {
                if (Thread.currentThread() != working) {
                    return; // asked again meanwhile
                }
                made.add(get(s));
            }
        });
        made.clear();
        working = t;
        t.start();
    }

    /** The next one that is ready, or null. */
    Made next() {
        Made m = made.poll();
        if (m != null) {
            from[m.sound.ordinal()] = m.from;
        }
        return m;
    }

    /** The file a sound came from, or null for its placeholder. */
    String from(Sound s) {
        return from[s.ordinal()];
    }

    Made get(Sound s) {
        for (String ending : ENDINGS) {
            String name = s.file() + ending;
            try {
                byte[] data = own != null && Files.isRegularFile(own.resolve(name)) ? Files.readAllBytes(own.resolve(name)) : null;
                String where = own + "/" + name;
                if (data == null) {
                    try (InputStream in = Library.class.getResourceAsStream(FOLDER + name)) {
                        data = in == null ? null : in.readAllBytes();
                        where = name;
                    }
                }
                if (data != null) {
                    Pcm pcm = ending.equals(".wav") ? wav(data) : ogg(data);
                    return new Made(s, s.placed ? pcm.mono() : pcm, where); // only one channel can come from somewhere
                }
            } catch (IOException e) {
                problems.accept(name + " can't be used, so its placeholder is: " + e.getMessage());
            }
        }
        return new Made(s, Placeholders.of(s), null);
    }

    static Pcm wav(byte[] data) throws IOException {
        try (AudioInputStream in = AudioSystem.getAudioInputStream(new BufferedInputStream(new ByteArrayInputStream(data)))) {
            AudioFormat f = in.getFormat();
            AudioFormat want = new AudioFormat(f.getSampleRate(), 16, f.getChannels(), true, false);
            byte[] bytes;
            try (AudioInputStream as = AudioSystem.getAudioInputStream(want, in)) {
                bytes = as.readAllBytes();
            }
            short[] out = new short[bytes.length / 2];
            for (int i = 0; i < out.length; i++) {
                out[i] = (short) (bytes[2 * i] & 255 | bytes[2 * i + 1] << 8);
            }
            return checked(new Pcm(out, f.getChannels(), Math.round(f.getSampleRate())));
        } catch (UnsupportedAudioFileException | IllegalArgumentException e) {
            throw new IOException("not a WAV this can read (" + e.getMessage() + ")", e);
        }
    }

    static Pcm ogg(byte[] data) throws IOException {
        ByteBuffer in = MemoryUtil.memAlloc(data.length);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            in.put(data).flip();
            IntBuffer channels = stack.mallocInt(1);
            IntBuffer rate = stack.mallocInt(1);
            ShortBuffer pcm = STBVorbis.stb_vorbis_decode_memory(in, channels, rate);
            if (pcm == null) {
                throw new IOException("not an Ogg Vorbis file this can read");
            }
            short[] out = new short[pcm.remaining()];
            pcm.get(out);
            LibCStdlib.free(pcm);
            return checked(new Pcm(out, channels.get(0), rate.get(0)));
        } finally {
            MemoryUtil.memFree(in);
        }
    }

    private static Pcm checked(Pcm p) throws IOException {
        if (p.channels() < 1 || p.channels() > 2) {
            throw new IOException("it has " + p.channels() + " channels, not one or two");
        }
        if (p.samples().length < p.channels()) {
            throw new IOException("there is nothing in it");
        }
        return p;
    }
}
