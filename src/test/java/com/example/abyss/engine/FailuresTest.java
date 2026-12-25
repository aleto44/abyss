package com.example.abyss.engine;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Isolated;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Reports of what went wrong. Alone, since there is one folder for them at a time. */
@Isolated
class FailuresTest {

    @TempDir
    Path folder;

    @AfterEach
    void noFolder() {
        Failures.in(null, List::of);
    }

    private long files() throws IOException {
        try (var all = Files.list(folder)) {
            return all.count();
        }
    }

    @Test
    void aCrashIsWrittenDownOnce() throws IOException {
        Failures.in(folder, () -> List.of("Player: /tp 1 2 3"));
        RuntimeException broke = new IllegalStateException("the lamp");
        Path file = Failures.crashed(broke, List.of("The world was saved"));
        String text = Files.readString(file);
        for (String has : List.of("the lamp", "The world was saved", "Player: /tp 1 2 3", "FailuresTest", "Game built")) {
            assertTrue(text.contains(has), text);
        }
        assertNull(Failures.crashed(new RuntimeException(broke), List.of()), "handed on, it is the same crash");
        assertEquals(1, files());
    }

    @Test
    void whatCannotBeToldIsSaidAndTheRestIsWritten() throws IOException {
        Failures.in(folder, () -> {
            throw new NullPointerException("no player");
        });
        String text = Files.readString(Failures.crashed(new IllegalStateException("the lamp"), List.of()));
        assertTrue(text.contains("no player") && text.contains("the lamp"), text);
    }

    @Test
    void aJobThatFailsAgainAndAgainFillsNoFolder() throws IOException {
        Failures.in(folder, List::of);
        for (int i = 0; i < 50; i++) {
            Failures.inBackground("MeshJob", new IllegalStateException("chunk"));
        }
        assertEquals(50, Failures.background());
        assertEquals(3, files());
    }
}
