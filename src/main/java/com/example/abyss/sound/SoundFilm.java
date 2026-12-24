package com.example.abyss.sound;

import org.lwjgl.openal.AL;
import org.lwjgl.openal.ALC;
import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.ALCCapabilities;
import org.lwjgl.openal.SOFTLoopback;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.ArrayList;
import java.util.Locale;

/**
 * Speakers for a film: OpenAL plays into memory instead of on a device, so much for each picture however long that takes to draw, and it is
 * written to {@code sound.wav}, with {@code sounds.txt} beside it, which says when each sound began, and {@code playing.txt}, with what played all along. It is mixed as it is for ears, echoes and all.
 */
public final class SoundFilm {

    private static final int RATE = 44_100;

    private final long device;
    private final long context;
    private final Path folder;
    private final ByteArrayOutputStream kept = new ByteArrayOutputStream();
    private final List<String> began = new ArrayList<>();
    private final List<String> playing = new ArrayList<>();
    private int noted = -1;
    private boolean keeps;
    /** Samples owed to a picture that isn't a whole number of them long. */
    private double owed;

    private SoundFilm(long device, long context, Path folder) {
        this.device = device;
        this.context = context;
        this.folder = folder;
    }

    /** One that writes to a folder, or null if OpenAL can't do that here. From then on it is what plays. */
    public static SoundFilm open(Path folder) {
        try {
            long device = SOFTLoopback.alcLoopbackOpenDeviceSOFT((CharSequence) null);
            if (device == 0) {
                return null;
            }
            ALCCapabilities can = ALC.createCapabilities(device);
            long context = ALC10.alcCreateContext(device, new int[]{SOFTLoopback.ALC_FORMAT_CHANNELS_SOFT, SOFTLoopback.ALC_STEREO_SOFT,
                    SOFTLoopback.ALC_FORMAT_TYPE_SOFT, SOFTLoopback.ALC_SHORT_SOFT, ALC10.ALC_FREQUENCY, RATE, 0});
            if (context == 0) {
                ALC10.alcCloseDevice(device);
                return null;
            }
            ALC10.alcMakeContextCurrent(context);
            AL.createCapabilities(can);
            return new SoundFilm(device, context, folder);
        } catch (IllegalStateException | UnsatisfiedLinkError | NullPointerException e) {
            return null;
        }
    }

    /** Whether what is played from now on goes into the film. */
    public void keeps(boolean on) {
        keeps = on;
    }

    void begins(Sound s, float gain) {
        if (keeps) {
            began.add(String.format(Locale.ROOT, "%6.2f  %s  %.2f", kept.size() / 4.0 / RATE, s.file(), gain));
        }
    }

    /** What goes on at the moment and how loud, every half second: what was already playing when the film began is in no other line. */
    void plays(List<String> all) {
        int now = kept.size() / 4 / (RATE / 2);
        if (keeps && now > noted) {
            noted = now;
            playing.add(String.format(Locale.ROOT, "%6.1f  %s", now / 2.0, String.join(", ", all)));
        }
    }

    /** Plays on for as long as a picture lasts. */
    void frame(float dt) {
        owed += dt * (double) RATE;
        int n = (int) Math.round(owed);
        owed -= n;
        short[] out = new short[n * 2];
        SOFTLoopback.alcRenderSamplesSOFT(device, out, n);
        if (keeps) {
            for (short v : out) {
                kept.write(v);
                kept.write(v >> 8);
            }
        }
    }

    void close() {
        ALC10.alcMakeContextCurrent(0);
        ALC10.alcDestroyContext(context);
        ALC10.alcCloseDevice(device);
        try {
            javax.sound.sampled.AudioFormat f = new javax.sound.sampled.AudioFormat(RATE, 16, 2, true, false);
            javax.sound.sampled.AudioSystem.write(new javax.sound.sampled.AudioInputStream(new java.io.ByteArrayInputStream(kept.toByteArray()), f, kept.size() / 4),
                    javax.sound.sampled.AudioFileFormat.Type.WAVE, folder.resolve("sound.wav").toFile());
            Files.write(folder.resolve("sounds.txt"), began);
            Files.write(folder.resolve("playing.txt"), playing);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
