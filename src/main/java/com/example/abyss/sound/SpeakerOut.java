package com.example.abyss.sound;

import com.badlogic.gdx.utils.IntArray;
import com.example.abyss.sound.Library.Made;
import org.lwjgl.openal.AL;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.EXTEfx;
import org.lwjgl.system.MemoryUtil;

import java.nio.ShortBuffer;

/**
 * Plays sounds on the speakers, with OpenAL, on the device libGDX has opened. How loud a sound is with distance is the
 * {@link Mixer}'s to say; OpenAL only turns the way to it into left and right. Where the driver can, sounds are dulled by a
 * filter each and share one room's echo.
 */
final class SpeakerOut implements SoundOut {

    private final int[] buffers = new int[Sound.values().length];
    private final Library library;
    /** Sources that play nothing. All of them are made once. */
    private final IntArray idle = new IntArray();
    private final IntArray all = new IntArray();
    private final int[] filterOf = new int[4096];
    private final float[] orientation = new float[6];
    private final boolean effects;
    private int slot;
    private int room;

    private SpeakerOut(Library library) {
        this.library = library;
        long device = ALC10.alcGetContextsDevice(ALC10.alcGetCurrentContext());
        effects = ALC10.alcIsExtensionPresent(device, "ALC_EXT_EFX");
        AL10.alGetError();
        // A few more than are ever played at once, for those that have just been stopped.
        for (int i = 0; i < Mixer.MOST + 4; i++) {
            int s = AL10.alGenSources();
            if (AL10.alGetError() != AL10.AL_NO_ERROR) {
                break;
            }
            all.add(s);
            idle.add(s);
            AL10.alSourcef(s, AL10.AL_ROLLOFF_FACTOR, 0);
            AL10.alSourcei(s, AL10.AL_SOURCE_RELATIVE, AL10.AL_FALSE);
            if (effects && s < filterOf.length) {
                filterOf[s] = EXTEfx.alGenFilters();
                EXTEfx.alFilteri(filterOf[s], EXTEfx.AL_FILTER_TYPE, EXTEfx.AL_FILTER_LOWPASS);
            }
        }
        if (effects) {
            slot = EXTEfx.alGenAuxiliaryEffectSlots();
            room = EXTEfx.alGenEffects();
            EXTEfx.alEffecti(room, EXTEfx.AL_EFFECT_TYPE, EXTEfx.AL_EFFECT_REVERB);
            EXTEfx.alEffectf(room, EXTEfx.AL_REVERB_DECAY_TIME, 2.6f);
            EXTEfx.alEffectf(room, EXTEfx.AL_REVERB_DECAY_HFRATIO, 0.5f);
            EXTEfx.alEffectf(room, EXTEfx.AL_REVERB_GAIN, 0.32f);
            EXTEfx.alEffectf(room, EXTEfx.AL_REVERB_GAINHF, 0.6f);
            EXTEfx.alAuxiliaryEffectSloti(slot, EXTEfx.AL_EFFECTSLOT_EFFECT, room);
        }
        AL10.alGetError();
    }

    /** The speakers, or null if there are none. */
    static SpeakerOut open(Library library) {
        try {
            // Throws when libGDX found no device, or was told not to look for one.
            AL.getCapabilities();
            if (ALC10.alcGetCurrentContext() == 0) {
                return null;
            }
            SpeakerOut out = new SpeakerOut(library);
            return out.all.isEmpty() ? null : out;
        } catch (IllegalStateException | UnsatisfiedLinkError | NoClassDefFoundError e) {
            return null;
        }
    }

    /** Told of each sound that begins; null for nobody. */
    SoundFilm film;
    private int loaded;

    /** Waits until all of them are there: a film can't begin without. */
    void loads() {
        while (loaded < buffers.length) {
            int had = loaded;
            frame();
            if (loaded == had) {
                java.util.concurrent.locks.LockSupport.parkNanos(2_000_000);
            }
        }
    }

    /** How much of it is dulled and echoes at all: for the console. */
    boolean effects() {
        return effects;
    }

    @Override
    public void frame() {
        // One a frame: handing over a long one takes a moment.
        Made made = library.next();
        if (made == null) {
            return;
        }
        loaded++;
        int i = made.sound().ordinal();
        forget(i);
        Pcm pcm = made.pcm();
        if (pcm == null) {
            return; // nothing of it to be heard
        }
        ShortBuffer data = MemoryUtil.memAllocShort(pcm.samples().length);
        data.put(pcm.samples()).flip();
        int b = AL10.alGenBuffers();
        AL10.alBufferData(b, pcm.channels() == 1 ? AL10.AL_FORMAT_MONO16 : AL10.AL_FORMAT_STEREO16, data, pcm.rate());
        MemoryUtil.memFree(data);
        buffers[i] = AL10.alGetError() == AL10.AL_NO_ERROR ? b : 0;
    }

    /** A sound's old samples, before it gets new ones. */
    private void forget(int i) {
        if (buffers[i] == 0) {
            return;
        }
        for (int k = 0; k < all.size; k++) {
            if (AL10.alGetSourcei(all.get(k), AL10.AL_BUFFER) == buffers[i]) {
                AL10.alSourceStop(all.get(k));
                AL10.alSourcei(all.get(k), AL10.AL_BUFFER, 0);
            }
        }
        AL10.alDeleteBuffers(buffers[i]);
        buffers[i] = 0;
    }

    @Override
    public int start(Sound sound) {
        int b = buffers[sound.ordinal()];
        if (b == 0 || idle.isEmpty()) {
            return -1;
        }
        int s = idle.pop();
        AL10.alSourcei(s, AL10.AL_BUFFER, b);
        AL10.alSourcei(s, AL10.AL_LOOPING, sound.loops ? AL10.AL_TRUE : AL10.AL_FALSE);
        AL10.alSourcef(s, AL10.AL_GAIN, 0);
        AL10.alSourcePlay(s);
        if (film != null) {
            film.begins(sound, sound.level);
        }
        return s;
    }

    @Override
    public void set(int s, float gain, float pitch, float x, float y, float z, float dull, float echo) {
        AL10.alSourcef(s, AL10.AL_GAIN, gain);
        AL10.alSourcef(s, AL10.AL_PITCH, pitch);
        boolean round = x == 0 && y == 0 && z == 0;
        AL10.alSourcei(s, AL10.AL_SOURCE_RELATIVE, round ? AL10.AL_TRUE : AL10.AL_FALSE);
        // Kept within reach of a float's exactness, whatever the way.
        float far = Math.max(1, (float) Math.sqrt(x * x + y * y + z * z));
        AL10.alSource3f(s, AL10.AL_POSITION, x / far, y / far, z / far);
        if (effects && s < filterOf.length) {
            EXTEfx.alFilterf(filterOf[s], EXTEfx.AL_LOWPASS_GAINHF, (float) Math.pow(0.02, dull));
            EXTEfx.alFilterf(filterOf[s], EXTEfx.AL_LOWPASS_GAIN, 1 - 0.35f * dull);
            AL10.alSourcei(s, EXTEfx.AL_DIRECT_FILTER, filterOf[s]);
            org.lwjgl.openal.AL11.alSource3i(s, EXTEfx.AL_AUXILIARY_SEND_FILTER, echo > 0.02f ? slot : EXTEfx.AL_EFFECTSLOT_NULL, 0, EXTEfx.AL_FILTER_NULL);
            if (echo > 0.02f) {
                EXTEfx.alAuxiliaryEffectSlotf(slot, EXTEfx.AL_EFFECTSLOT_GAIN, Math.min(1, echo));
            }
        }
    }

    @Override
    public boolean plays(int s) {
        return AL10.alGetSourcei(s, AL10.AL_SOURCE_STATE) == AL10.AL_PLAYING;
    }

    @Override
    public void stop(int s) {
        AL10.alSourceStop(s);
        AL10.alSourcei(s, AL10.AL_BUFFER, 0);
        idle.add(s);
    }

    @Override
    public void face(float fx, float fy, float fz, float ux, float uy, float uz) {
        orientation[0] = fx;
        orientation[1] = fy;
        orientation[2] = fz;
        orientation[3] = ux;
        orientation[4] = uy;
        orientation[5] = uz;
        AL10.alListenerfv(AL10.AL_ORIENTATION, orientation);
    }

    @Override
    public void silence() {
        AL10.alListenerf(AL10.AL_GAIN, 0);
    }

    @Override
    public void dispose() {
        for (int i = 0; i < all.size; i++) {
            int s = all.get(i);
            AL10.alSourceStop(s);
            AL10.alSourcei(s, AL10.AL_BUFFER, 0);
            if (effects) {
                org.lwjgl.openal.AL11.alSource3i(s, EXTEfx.AL_AUXILIARY_SEND_FILTER, EXTEfx.AL_EFFECTSLOT_NULL, 0, EXTEfx.AL_FILTER_NULL);
                AL10.alSourcei(s, EXTEfx.AL_DIRECT_FILTER, EXTEfx.AL_FILTER_NULL);
                if (s < filterOf.length) {
                    EXTEfx.alDeleteFilters(filterOf[s]);
                }
            }
            AL10.alDeleteSources(s);
        }
        for (int i = 0; i < buffers.length; i++) {
            if (buffers[i] != 0) {
                AL10.alDeleteBuffers(buffers[i]);
                buffers[i] = 0;
            }
        }
        if (effects) {
            EXTEfx.alDeleteAuxiliaryEffectSlots(slot);
            EXTEfx.alDeleteEffects(room);
        }
    }
}
