package com.example.abyss.item;

import com.example.abyss.world.gen.Layer;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JournalTest {

    private static final String FALLS = Journal.key(Hint.EDGE_FALLS);

    private static String text(Journal j, String key) {
        return j.line(key).stream().map(w -> w.cut() ? "-" + w.text() + "-" : w.text()).collect(Collectors.joining(" "));
    }

    @Test
    void holdsOnlyWhatWasMetInTheOrderItWasMet() {
        Journal j = new Journal("Alex");
        assertTrue(j.empty());
        assertTrue(j.met(Kind.JOINT_PICK));
        assertTrue(j.met(Kind.ENDLESS_ROPE));
        assertFalse(j.met(Kind.JOINT_PICK));
        assertFalse(j.met(Kind.COINS), "money is nothing to write down");
        assertTrue(j.met(Kind.LAMP));
        assertEquals(List.of(Kind.JOINT_PICK, Kind.ENDLESS_ROPE), j.artifacts());
        assertEquals(List.of(Kind.LAMP), j.tools());
        assertFalse(j.been(Layer.SURFACE));
        assertTrue(j.layers().isEmpty());
        j.witnessed(Hint.THROAT_BREATHES);
        assertEquals(List.of(Hint.THROAT_BREATHES), j.hints(Layer.THE_THROAT));
        assertTrue(j.hints(Layer.THE_EDGE).isEmpty());
    }

    @Test
    void everyArtifactHasAShortNoteAndEveryLayerSaysHowItGrows() {
        for (Kind k : Kind.values()) {
            if (k.artifact()) {
                assertNotNull(Journal.about(k), k + " has nothing in the book");
            }
            if (Journal.about(k) != null) {
                assertTrue(Journal.about(k).length() <= 60, k + " says too much");
            }
        }
        for (Layer l : Layer.values()) {
            assertEquals(l != Layer.SURFACE, Hint.grows(l) != null, l.toString());
        }
    }

    @Test
    void linesAreWrittenOnAndCrossedOut() {
        Journal j = new Journal("Alex");
        j.witnessed(Hint.EDGE_FALLS);
        j.write(FALLS, "  not   me ");
        assertEquals("Falling kills most. not me", text(j, FALLS));
        assertEquals("Alex", j.line(FALLS).getLast().who());
        assertEquals(Journal.PRINT, j.line(FALLS).getFirst().who());
        j.strike(FALLS, 2, 0);
        assertEquals("-Falling- -kills- -most.- not me", text(j, FALLS));
        j.strike(FALLS, 2, 3); // some are: all of them are, then
        assertEquals("-Falling- -kills- -most.- -not- me", text(j, FALLS));
        j.strike(FALLS, 0, 3);
        assertEquals("Falling kills most. not me", text(j, FALLS));
        j.note("THE_EDGE", " ");
        assertTrue(j.notes("THE_EDGE").isEmpty());
        j.note("THE_EDGE", "x".repeat(500));
        assertEquals(Journal.NOTE, text(j, j.notes("THE_EDGE").getFirst()).length());
    }

    @Test
    void twoBooksShareWhatIsInThem() {
        Journal mine = new Journal("Alex");
        Journal wrens = new Journal("Wren");
        mine.met(Kind.JOINT_PICK);
        wrens.met(Kind.ENDLESS_ROPE);
        wrens.witnessed(Hint.EDGE_FALLS);
        wrens.write(FALLS, "saw it twice");
        wrens.note("THE_EDGE", "good ledge");
        wrens.strike(FALLS, 0, 0); // the book's own word: stays struck in hers only
        assertTrue(mine.copy(wrens));
        assertFalse(mine.copy(wrens), "there is nothing new");
        assertEquals(List.of(Kind.JOINT_PICK, Kind.ENDLESS_ROPE), mine.artifacts());
        assertEquals("Falling kills most. saw it twice", text(mine, FALLS));
        String note = mine.notes("THE_EDGE").getFirst();
        assertEquals("good ledge", text(mine, note));
        // What she strikes of her own is struck for others; what they strike of hers isn't, for her.
        mine.strike(note, 0, 0);
        assertFalse(wrens.copy(mine) && text(wrens, note).contains("-"));
        assertEquals("good ledge", text(wrens, note));
        wrens.strike(FALLS, 3, 5);
        assertTrue(mine.copy(wrens));
        assertEquals("Falling kills most. -saw- -it- -twice-", text(mine, FALLS));
        // Both write behind the same line.
        mine.write(FALLS, "I know");
        wrens.copy(mine);
        assertTrue(text(wrens, FALLS).endsWith("I know"));
    }

    @Test
    void whatLivesWhereTheyHaveNeverBeenIsNotCopied() {
        Journal ledger = new Journal("");
        ledger.saw(Creature.LISTENER, true);
        ledger.saw(Creature.CURTAIN_CAT, true);
        Journal mine = new Journal("Alex");
        mine.been(Layer.FOREST_DEPTHS);
        mine.copy(ledger);
        assertEquals(List.of(Creature.CURTAIN_CAT), mine.creatures(Layer.FOREST_DEPTHS));
        assertEquals(List.of(), mine.creatures(Layer.CLOUD_FLOOR));
        assertFalse(mine.layers().contains(Layer.CLOUD_FLOOR));
        mine.been(Layer.CLOUD_FLOOR);
        mine.copy(ledger);
        assertEquals("Blind. Strikes at the last sound.", text(mine, Journal.key(Creature.LISTENER)));
    }

    @Test
    void aShelterIsDrawnFromOutsideAndNotedFromInside() {
        Journal j = new Journal("Alex");
        assertNull(j.haven(Layer.OCEANIA));
        assertTrue(j.found(Haven.TIDE_HOUSE, false));
        assertFalse(j.found(Haven.TIDE_HOUSE, false));
        assertEquals(Haven.TIDE_HOUSE, j.haven(Layer.OCEANIA));
        String key = Journal.key(Haven.TIDE_HOUSE);
        assertEquals("", text(j, key));
        j.write(key, "door is round the side");
        assertTrue(j.found(Haven.TIDE_HOUSE, true));
        assertEquals(Haven.TIDE_HOUSE.note + " door is round the side", text(j, key));
        assertFalse(j.found(Haven.TIDE_HOUSE, false), "what they know they don't forget");
        // And from one book into another.
        Journal wrens = new Journal("Wren");
        wrens.found(Haven.TIDE_HOUSE, false);
        assertTrue(wrens.copy(j));
        assertFalse(wrens.copy(j), "there is nothing new");
        assertEquals(Haven.TIDE_HOUSE, wrens.haven(Layer.OCEANIA));
        assertEquals(text(j, key), text(wrens, key));
    }

    @Test
    void everyLayerWithAShelterHasOneShortNoteOfIt() {
        for (Haven h : Haven.values()) {
            assertEquals(h, Haven.in(h.layer));
            assertTrue(!h.note.isEmpty() && h.note.length() <= 60, h + " says too much");
        }
    }

    @Test
    void isKept() throws IOException {
        Journal j = new Journal("Alex");
        j.met(Kind.HEARTWOOD);
        j.met(Kind.COIL);
        j.been(Layer.THE_EDGE);
        j.witnessed(Hint.EDGE_FALLS);
        j.saw(Creature.GOAT, false);
        j.found(Haven.STOVEPIPE, true);
        j.found(Haven.LOW_LAMP, false);
        j.write(FALLS, "ja, wirklich – ünd so");
        j.strike(FALLS, 1, 1);
        j.note("tools", "buy rope");
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        j.write(new DataOutputStream(bytes));
        Journal k = new Journal("Alex");
        k.read(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray())));
        assertEquals(j.artifacts(), k.artifacts());
        assertEquals(j.tools(), k.tools());
        assertEquals(j.layers(), k.layers());
        assertEquals(j.creatures(Layer.THE_EDGE), k.creatures(Layer.THE_EDGE));
        assertEquals(Haven.STOVEPIPE, k.haven(Layer.THE_EDGE));
        assertEquals(Haven.STOVEPIPE.note, text(k, Journal.key(Haven.STOVEPIPE)));
        assertEquals("", text(k, Journal.key(Haven.LOW_LAMP)));
        assertEquals(j.line(FALLS), k.line(FALLS));
        assertEquals("buy rope", text(k, k.notes("tools").getFirst()));
    }

    @Test
    void oneFromWhenPairsHadAnEntryIsReadWithoutThem() throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bytes);
        out.writeByte(2);
        out.writeInt(1);
        out.writeUTF("GAS_SAILS");
        out.writeInt(1);
        out.writeUTF("GLIDER_MEMBRANE");
        out.writeInt(0); // tools, layers, hints, creatures
        out.writeInt(0);
        out.writeInt(0);
        out.writeInt(0);
        out.writeInt(1);
        out.writeUTF("pairs-UNIQUE");
        out.writeUTF("n-7");
        out.writeInt(2);
        for (String key : List.of("p-GAS_SAILS", "n-7")) {
            out.writeUTF(key);
            out.writeInt(1);
            out.writeUTF("mine");
            out.writeUTF("Alex");
            out.writeLong(1);
            out.writeBoolean(false);
        }
        out.writeLong(8);
        Journal j = new Journal("Alex");
        j.read(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray())));
        assertEquals(List.of(Kind.GLIDER_MEMBRANE), j.artifacts());
        assertEquals("mine", text(j, j.notes("augments-UNIQUE").getFirst()), "what they wrote there stands with the augments now");
    }
}
