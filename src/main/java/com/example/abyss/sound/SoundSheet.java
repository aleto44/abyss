package com.example.abyss.sound;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Locale;

/**
 * Writes every sound of the game into {@code docs/game/mockups/sound.js}, for the page beside it to play: {@code ./gradlew soundSheet}.
 * Needs ffmpeg. One line a sound: whether it is a placeholder, a file or silent, how loud it is in the game, and an MP3 of it.
 */
public final class SoundSheet {

    /** Of what goes on and on, so many seconds are enough to know it. */
    private static final double LONGEST = 5;
    private static final double FADES = 0.25;

    private SoundSheet() {
    }

    public static void main(String[] args) throws IOException {
        Library library = new Library(null, System.err::println);
        List<String> lines = Arrays.stream(Sound.values()).parallel().map(s -> line(s, library.get(s))).toList();
        Path to = Path.of(args[0]);
        Files.writeString(to, "// Made by ./gradlew soundSheet. Don't edit it: the words are in sound.html.\nself.SOUNDS={\n" + String.join(",\n", lines) + "\n};\n");
        System.out.println(lines.size() + " sounds in " + to + ", " + Files.size(to) / 1024 + " KB");
    }

    private static String line(Sound s, Library.Made made) {
        String kind = made.pcm() == null ? "silent" : made.from() == null ? "placeholder" : "file";
        String sound = made.pcm() == null ? "" : ",m:\"" + Base64.getEncoder().encodeToString(mp3(cut(made.pcm().mono(), s.loops))) + "\"";
        return String.format(Locale.ROOT, "\"%s\":{k:\"%s\",v:%.2f%s}", s.file(), kind, s.level, sound);
    }

    private static Pcm cut(Pcm p, boolean loops) {
        int n = Math.min(p.samples().length, (int) (LONGEST * p.rate()));
        short[] out = Arrays.copyOf(p.samples(), n);
        int fade = loops ? (int) (FADES * p.rate()) : 0;
        for (int i = 0; i < fade && i < n; i++) {
            out[i] = (short) (out[i] * i / fade);
            out[n - 1 - i] = (short) (out[n - 1 - i] * i / fade);
        }
        return new Pcm(out, 1, p.rate());
    }

    private static byte[] mp3(Pcm p) {
        ByteBuffer raw = ByteBuffer.allocate(p.samples().length * 2).order(ByteOrder.LITTLE_ENDIAN);
        raw.asShortBuffer().put(p.samples());
        try {
            Path in = Files.createTempFile("sound", ".raw");
            try {
                Files.write(in, raw.array());
                Process ffmpeg = new ProcessBuilder("ffmpeg", "-loglevel", "error", "-f", "s16le", "-ar", "" + p.rate(), "-ac", "1", "-i", in.toString(),
                        "-ar", "24000", "-b:a", "40k", "-map_metadata", "-1", "-fflags", "+bitexact", "-f", "mp3", "-").redirectError(ProcessBuilder.Redirect.INHERIT).start();
                byte[] out = ffmpeg.getInputStream().readAllBytes();
                if (ffmpeg.waitFor() != 0) {
                    throw new IOException("ffmpeg could not make an MP3");
                }
                return out;
            } finally {
                Files.delete(in);
            }
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }
}
