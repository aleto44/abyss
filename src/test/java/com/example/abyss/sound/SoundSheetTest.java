package com.example.abyss.sound;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/** The sound design page ({@code docs/game/mockups/sound.html}) has every sound of the game, and nothing that isn't in it. */
class SoundSheetTest {

    private static final Path FOLDER = Path.of("docs/game/mockups");

    private static Set<String> game() {
        return Arrays.stream(Sound.values()).map(Sound::file).collect(Collectors.toCollection(TreeSet::new));
    }

    @Test
    void thePageListsEachSoundOnce() throws IOException {
        String page = Files.readString(FOLDER.resolve("sound.html"));
        String begins = "<script type=\"text/plain\" id=\"list\">";
        int from = page.indexOf(begins) + begins.length();
        List<String> named = new ArrayList<>();
        for (String line : page.substring(from, page.indexOf("</script>", from)).lines().toList()) {
            if (!line.isBlank() && !line.startsWith("#")) {
                String[] parts = line.split("\\|");
                named.add(parts[0].strip());
                assertTrue(parts.length > 1 && !parts[1].isBlank(), "say when it is heard: " + line);
                assertTrue(parts.length < 3 || Set.of("", "liked", "again").contains(parts[2].strip()), "no such state: " + line);
            }
        }
        assertEquals(game(), new TreeSet<>(named), "write a line for a new sound into the block #list of sound.html, take out one that is gone");
        assertEquals(new TreeSet<>(named).size(), named.size(), "one is there twice");
    }

    @Test
    void whatItPlaysWasMadeFromTheseSounds() throws IOException {
        Set<String> silent = new TreeSet<>();
        Set<String> all = new TreeSet<>();
        for (String line : Files.readAllLines(FOLDER.resolve("sound.js"))) {
            if (line.startsWith("\"")) {
                String name = line.substring(1, line.indexOf('"', 1));
                all.add(name);
                if (line.contains("{k:\"silent\"")) {
                    silent.add(name);
                }
            }
        }
        assertEquals(game(), all, "run ./gradlew soundSheet");
        Library library = new Library(null, p -> { });
        assertEquals(Arrays.stream(Sound.values()).filter(s -> s.recipe == null && library.get(s).pcm() == null).map(Sound::file).collect(Collectors.toCollection(TreeSet::new)), silent,
                "run ./gradlew soundSheet");
    }
}
