package com.example.abyss.settings;

import com.badlogic.gdx.Input;
import com.example.abyss.settings.Keys.Action;
import com.example.abyss.settings.Settings.Level;
import com.example.abyss.settings.Settings.Switch;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** How somebody likes the game is kept, and no key ever does two things or none. */
class SettingsTest {

    @TempDir
    Path folder;

    @Test
    void allOfItIsKept() {
        Settings s = new Settings(folder);
        s.set(Level.VOLUME, 0.3f);
        s.set(Level.FAR, 99);
        s.set(Level.SIZE, 1.25f);
        s.set(Level.TALK, 1.6f);
        s.set(Switch.SHADOWS, false);
        s.keys.give(Action.SHOVE, -4);
        s.keep();
        Settings again = new Settings(folder);
        assertEquals(s.levels(), again.levels());
        assertEquals(1.25f, again.get(Level.SIZE));
        assertEquals(1.6f, again.get(Level.TALK));
        assertEquals(Level.FAR.most, again.get(Level.FAR));
        assertFalse(again.on(Switch.SHADOWS));
        assertTrue(again.on(Switch.GLOW));
        assertEquals(-4, again.keys.code(Action.SHOVE));
        assertEquals(s.keys.all(), again.keys.all());
    }

    @Test
    void whatMakesNoSenseInTheFileIsTheUsual() throws IOException {
        Files.writeString(folder.resolve("settings.properties"), "volume=loud\nwide=NaN\nkey.shove=" + Input.Keys.E + "\nsmooth=false\n");
        Settings s = new Settings(folder);
        assertEquals(Level.VOLUME.usual, s.get(Level.VOLUME));
        assertEquals(Level.WIDE.usual, s.get(Level.WIDE));
        assertTrue(s.keys.isUsual(), "E would take and shove");
        assertFalse(s.on(Switch.SMOOTH), "the rest counts");
    }

    @Test
    void whoGetsAnothersKeyGivesTheirs() {
        Keys k = new Keys();
        assertEquals(Action.TAKE, k.give(Action.SHOVE, Input.Keys.E));
        assertEquals(Input.Keys.F, k.code(Action.TAKE));
        assertNull(k.give(Action.SHOVE, Input.Keys.E), "it had it");
        assertNull(k.give(Action.SHOVE, Input.Keys.U));
        assertNull(k.of(Input.Keys.E));
        assertEquals(Action.values().length, k.all().stream().distinct().count());
        assertThrows(IllegalArgumentException.class, () -> k.give(Action.SHOVE, Input.Keys.ESCAPE));
        k.usual();
        assertTrue(k.isUsual());
    }

    @Test
    void oneRollsByJumpingTwiceOrWithAKeyOfItsOwn() {
        Settings s = new Settings(folder);
        Keys k = s.keys;
        assertEquals("Space twice", k.name(Action.ROLL));
        k.give(Action.JUMP, Input.Keys.U);
        assertEquals("U twice", k.name(Action.ROLL), "it goes with the key one jumps with");
        assertEquals(Action.SHOVE, k.holds(Action.ROLL, Input.Keys.F));
        assertThrows(IllegalArgumentException.class, () -> k.give(Action.ROLL, Input.Keys.F));
        assertNull(k.give(Action.ROLL, Input.Keys.C));
        assertFalse(k.rollsTwice());
        s.keep();
        assertEquals("C", new Settings(folder).keys.name(Action.ROLL));
        assertEquals(Action.SHOVE, k.give(Action.ROLL, Input.Keys.F), "now it has one to give for it");
        assertEquals(Input.Keys.C, k.code(Action.SHOVE));
        k.give(Action.ROLL, Input.Keys.U);
        assertTrue(k.rollsTwice());
        assertEquals(Input.Keys.U, k.code(Action.JUMP), "and one jumps as before");
    }

    @Test
    void theUsualKeysAreFreeAndDiffer() {
        Keys k = new Keys();
        assertEquals(Action.values().length, k.all().stream().distinct().count());
        assertTrue(k.all().stream().noneMatch(Keys::fixed));
    }

    @Test
    void hintsSayTheKeysAsTheyAre() {
        Keys k = new Keys();
        String hint = "E take   Alt+wheel or Tab: what you carry   Q: build   right click: set it down   G: drop";
        assertEquals(hint, k.hint(hint));
        k.give(Action.SHOVE, Input.Keys.E); // they change places
        k.give(Action.USE, Input.Keys.U);
        assertEquals("F take   Alt+wheel or Tab: what you carry   Q: build   U: set it down   G: drop", k.hint(hint));
        assertEquals("F take   Alt+wheel or Tab: what you carry   Q: build   right click: set it down   G: drop", k.keys(hint));
        assertEquals("Everything Grows", k.hint("Everything Grows"));
    }
}
