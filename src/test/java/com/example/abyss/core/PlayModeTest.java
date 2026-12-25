package com.example.abyss.core;

import com.badlogic.gdx.Input;
import com.example.abyss.entity.Player;
import com.example.abyss.item.Hint;
import com.example.abyss.item.Journal;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Party;
import com.example.abyss.play.Play;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.edit.Regrowth;
import com.example.abyss.world.edit.WorldEdits;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.power.Powers;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What is saved of a player, and who gets the keys while they write. */
class PlayModeTest {

    private static PlayMode mode() {
        return mode(Party.ALONE);
    }

    private static PlayMode mode(Party party) {
        World world = new World();
        Air air = new Air(42);
        WorldEdits edits = new WorldEdits();
        world.keepEdits(edits, air::age);
        Regrowth regrowth = new Regrowth(world, edits, (x, y, z) -> false, (x, y, z) -> { });
        PlayMode m = new PlayMode(new Play(world, new Player(0, 10, 0), air, new Powers(world, air, regrowth, (x, y, z) -> false, regrowth::changed), 42, party));
        m.play.finds.close();
        return m;
    }

    /** Who a world was made for is in its save, and a world from before that was asked is for one. */
    @Test
    void whoItWasMadeForIsSaved() {
        for (Party p : Party.values()) {
            assertEquals(p, Party.of(mode(p).keep().get("party")));
        }
        assertEquals(Party.ALONE, Party.of(null));
        assertEquals(Party.ALONE, Party.of(new byte[]{'?'}));
    }

    @Test
    void theBookIsSavedAndAnOlderSaveMakesOne() {
        PlayMode a = mode();
        a.play.book.witnessed(Hint.EDGE_FALLS);
        a.play.book.note("THE_EDGE", "mind the gap");
        a.play.master.met(Kind.HEARTWOOD);
        a.play.own.learn(Kind.JOINT_PICK);
        a.play.own.been(-1000);
        Map<String, byte[]> saved = a.keep();
        PlayMode b = mode();
        b.restore(saved, 42);
        assertEquals(List.of(Hint.EDGE_FALLS), b.play.book.hints(Layer.THE_EDGE));
        assertEquals(1, b.play.book.notes("THE_EDGE").size());
        assertEquals(List.of(Kind.HEARTWOOD), b.play.master.artifacts());
        // From before there was a book.
        saved.remove("book");
        PlayMode c = mode();
        c.restore(saved, 42);
        assertEquals(List.of(Kind.JOINT_PICK), c.play.book.artifacts());
        assertTrue(c.play.book.hints(Layer.THE_EDGE).isEmpty());
        assertEquals(java.util.Set.of(Layer.forY(-1000)), c.play.book.layers());
    }

    @Test
    void howColdAndWetTheyAreIsSavedAndAnOlderSaveIsWarm() {
        PlayMode a = mode();
        a.play.chills(0.6f, 0.8f);
        Map<String, byte[]> saved = a.keep();
        PlayMode b = mode();
        b.restore(saved, 42);
        assertEquals(0.6f, b.play.cold());
        assertEquals(0.8f, b.play.wet());
        saved.remove("body");
        PlayMode c = mode();
        c.restore(saved, 42);
        assertEquals(0, c.play.cold());
    }

    @Test
    void whatIsTypedIsThePensOnlyWhileItWrites() {
        PlayMode m = mode();
        PlayMode.Pen pen = new PlayMode.Pen(m);
        String falls = Journal.key(Hint.EDGE_FALLS);
        m.play.book.witnessed(Hint.EDGE_FALLS);
        assertFalse(pen.keyDown(Input.Keys.F));
        m.play.read();
        assertFalse(pen.keyDown(Input.Keys.F), "nobody writes yet");
        assertFalse(pen.writes());
        m.play.reading.writes(falls, true);
        assertTrue(pen.keyDown(Input.Keys.SLASH), "it doesn't open the console");
        assertTrue(pen.keyTyped('/'));
        assertTrue(pen.writes());
        assertTrue(pen.keyDown(Input.Keys.ENTER));
        assertEquals("/", m.play.book.line(falls).getLast().text());
        assertTrue(pen.keyTyped('\n'), "that Enter doesn't open the console either");
        assertTrue(pen.writes(), "nor does it do anything else in the same frame");
        assertFalse(pen.writes());
        assertTrue(m.play.isOpen());
        m.play.reading.writes(falls, true);
        pen.keyTyped('x');
        pen.keyDown(Input.Keys.ESCAPE);
        assertEquals(4, m.play.book.line(falls).size(), "dropped");
        assertTrue(m.play.isOpen(), "Esc only put the pen down");
    }
}
