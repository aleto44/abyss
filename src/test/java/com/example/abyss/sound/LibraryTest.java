package com.example.abyss.sound;

import com.example.abyss.entity.Player;
import com.example.abyss.settings.Settings;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LibraryTest {

    @TempDir
    Path folder;

    private final List<String> problems = new ArrayList<>();

    private void wav(String name, int channels, int frames) throws IOException {
        byte[] data = new byte[frames * channels * 2];
        for (int i = 0; i < frames; i++) {
            data[i * channels * 2 + 1] = 32; // 8192 on the left, nothing on the right
        }
        AudioFormat f = new AudioFormat(22_050, 16, channels, true, false);
        AudioSystem.write(new AudioInputStream(new ByteArrayInputStream(data), f, frames), AudioFileFormat.Type.WAVE, folder.resolve(name).toFile());
    }

    @Test
    void aFileNamedAfterASoundReplacesItsPlaceholder() throws IOException {
        Library library = new Library(folder, problems::add);
        assertNull(library.get(Sound.STEP_STONE).from());
        wav("step-stone.wav", 2, 500);
        Library.Made m = library.get(Sound.STEP_STONE);
        assertTrue(m.from().endsWith("step-stone.wav"));
        assertEquals(1, m.pcm().channels(), "what comes from somewhere has one channel");
        assertEquals(500, m.pcm().samples().length);
        assertEquals(4096, m.pcm().samples()[3]);
        assertEquals(22_050, m.pcm().rate());
        wav("bed-throat.wav", 2, 500);
        assertEquals(2, library.get(Sound.BED_THROAT).pcm().channels(), "a background may have two");
        assertEquals(List.of(), problems);
    }

    /** What nobody would know if it were made of tones is silent, until there is a file. */
    @Test
    void theAnimalsAndPeopleOfTheTownWaitForARecording() throws IOException {
        Library library = new Library(folder, problems::add);
        for (Sound s : List.of(Sound.DOG_BARKS, Sound.HEN_CLUCKS, Sound.TOWN_VOICE, Sound.TOWN_MURMUR)) {
            assertNull(library.get(s).pcm(), s::file);
        }
        wav("dog-barks.wav", 1, 500);
        assertEquals(500, library.get(Sound.DOG_BARKS).pcm().samples().length);
        assertEquals(List.of(), problems);
    }

    @Test
    void aFileThatCannotBeReadIsToldOfAndThePlaceholderPlays() throws IOException {
        Files.writeString(folder.resolve("land.wav"), "this is no sound");
        Files.writeString(folder.resolve("swim.ogg"), "nor is this");
        Library library = new Library(folder, problems::add);
        assertNull(library.get(Sound.LAND).from());
        assertNull(library.get(Sound.SWIM).from());
        assertEquals(2, problems.size(), problems::toString);
    }

    @Test
    void withoutADeviceAllOfItIsQuiet() {
        Soundscape s = new Soundscape(42, true, folder, new Settings(), problems::add);
        assertFalse(s.audible());
        Player p = new Player(0, 10, 0);
        Air air = new Air(42);
        s.tick(new World(), p, air, 1f / 60);
        s.frame(air, 1, 0, 0, 0, 1, 0, false, 1f / 60);
        s.play(Sound.LAND, 1);
        s.placed(1, 0, 0, 0);
        s.silence();
        s.reload();
        s.hush(true);
        // Who will one day listen still can.
        assertEquals(1, s.noises().reaching(5, 0, 0, air.age()).size());
        assertEquals(0, s.noises().reaching(500, 0, 0, air.age()).size());
        s.dispose();
        assertEquals(1, problems.size(), problems::toString);
    }

    @Test
    void theVolumeIsKept() {
        Soundscape s = new Soundscape(42, false, folder, new Settings(folder), problems::add);
        s.setVolume(0.3f);
        assertEquals(0.3f, new Settings(folder).get(Settings.Level.VOLUME));
    }

    @Test
    void noisesAreForgotten() {
        Noises n = new Noises();
        n.add(Sound.LAND, 0, 0, 0, 1, 10);
        assertEquals(1, n.reaching(3, 0, 0, 11).size());
        assertEquals(0, n.reaching(3, 0, 0, 10 + Noises.KEPT + 0.1).size());
    }
}
