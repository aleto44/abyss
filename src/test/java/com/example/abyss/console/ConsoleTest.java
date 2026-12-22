package com.example.abyss.console;

import com.badlogic.gdx.Input.Keys;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConsoleTest {

    private final List<String> ran = new ArrayList<>();
    private final Console console = new Console(commands());

    private Commands commands() {
        Commands c = new Commands();
        c.add("tp", List.of(), "/tp <where>", "Goes there.", (args, out) -> ran.add("tp " + String.join(" ", args)),
                before -> before.isEmpty() ? List.of("edge", "oceania", "drain") : List.of());
        c.add("third", "/third", "Third person.", (args, out) -> ran.add("third"));
        return c;
    }

    private void type(String text) {
        for (char ch : text.toCharArray()) {
            console.keyTyped(ch);
        }
    }

    @Test
    void tabFillsInTheFirstSuggestionWordByWord() {
        type("/t");
        console.keyDown(Keys.TAB);
        assertEquals("/tp ", console.line());
        type("oc");
        console.keyDown(Keys.TAB);
        assertEquals("/tp oceania ", console.line());
        console.keyDown(Keys.ENTER);
        assertEquals(List.of("tp oceania"), ran);
    }

    @Test
    void arrowsMarkASuggestionAndEnterFillsItInBeforeRunning() {
        type("/tp ");
        console.keyDown(Keys.UP); // round to the last
        console.keyDown(Keys.ENTER);
        assertEquals("/tp drain ", console.line());
        assertTrue(ran.isEmpty());
        console.keyDown(Keys.ENTER);
        assertEquals(List.of("tp drain"), ran);
        assertFalse(console.isOpen());
    }

    @Test
    void enterRunsWhatWasTypedWhenNothingWasMarked() {
        type("/tp o");
        console.keyDown(Keys.ENTER);
        assertEquals(List.of("tp o"), ran);
    }

    @Test
    void upOnAnEmptyLineWalksEarlierLinesEvenThoughTheyAreCommands() {
        type("/third");
        console.keyDown(Keys.ENTER);
        type("/tp edge");
        console.keyDown(Keys.ENTER);
        console.keyDown(Keys.ENTER); // opens it empty
        console.keyDown(Keys.UP);
        assertEquals("/tp edge", console.line());
        console.keyDown(Keys.UP);
        assertEquals("/third", console.line());
        console.keyDown(Keys.DOWN);
        console.keyDown(Keys.DOWN);
        assertEquals("", console.line());
    }
}
