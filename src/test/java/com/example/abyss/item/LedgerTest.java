package com.example.abyss.item;

import com.example.abyss.world.gen.Layer;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What the town's ledger holds before anybody has written in it, and that it gets into every book once and does nothing to what is there. */
class LedgerTest {

    private static final String EDGE = Layer.THE_EDGE.name();

    private static Journal ledger() {
        Journal l = new Journal("");
        Ledger.begin(l, false);
        return l;
    }

    private static String text(Journal j, String key) {
        return j.line(key).stream().map(w -> w.cut() ? "-" + w.text() + "-" : w.text()).collect(Collectors.joining(" "));
    }

    private static Journal kept(Journal j) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        j.write(new DataOutputStream(bytes));
        Journal k = new Journal(j.owner);
        k.read(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray())));
        return k;
    }

    @Test
    void tellsWhatTheTownKnowsAndNothingDeeper() {
        Journal mine = new Journal("Alex");
        assertTrue(mine.copy(ledger()));
        assertEquals(5, mine.lights().size(), "every light, and the blue");
        assertTrue(mine.artifacts().isEmpty() && mine.pairs().isEmpty(), "it names no artifact");
        assertEquals(Set.of(Layer.THE_EDGE), mine.layers());
        assertFalse(mine.notes(Journal.TOWN).isEmpty() || mine.notes(Journal.LIGHTS).isEmpty() || mine.notes(EDGE).isEmpty() || mine.tools().isEmpty());
        for (Layer l : Layer.values()) {
            if (l != Layer.THE_EDGE) {
                assertTrue(mine.creatures(l).isEmpty() && mine.notes(l.name()).isEmpty() && mine.hints(l).stream().allMatch(Hint::light), l.toString());
            }
        }
        // No note was cut off for being too long, and none gives an artifact away.
        for (String page : List.of(Journal.TOWN, Journal.LIGHTS, EDGE)) {
            for (String key : mine.notes(page)) {
                String says = text(mine, key);
                assertTrue(says.length() < Journal.NOTE && says.matches(".*[.?!]"), says);
                for (Kind k : Kind.values()) {
                    assertFalse(k.artifact() && says.toLowerCase().contains(k.label.toLowerCase()), says);
                }
            }
        }
    }

    /** That there is one for everybody is for a party to find out. */
    @Test
    void saysNothingOfHowManyThereAre() {
        String gold = text(ledger(), Journal.key(Hint.LIGHT_GOLD)).toLowerCase();
        assertFalse(gold.matches(".*(one|only|every|each|all|enough).*"), gold);
    }

    /** Where nobody is made again it doesn't promise that anybody is. */
    @Test
    void saysNothingOfWakingInAHardWorld() {
        Journal hard = new Journal("");
        Ledger.begin(hard, true);
        assertEquals(ledger().notes(Journal.TOWN).size(), hard.notes(Journal.TOWN).size());
        for (String key : hard.notes(Journal.TOWN)) {
            assertFalse(text(hard, key).toLowerCase().matches(".*(wake|bleed|blood).*"), text(hard, key));
            assertTrue(text(hard, key).length() < Journal.NOTE);
        }
        assertTrue(ledger().notes(Journal.TOWN).stream().anyMatch(k -> text(ledger(), k).contains("wake")));
    }

    @Test
    void beginningAgainChangesNothing() throws IOException {
        Journal l = kept(ledger());
        int before = l.changes();
        Ledger.begin(l, false);
        assertEquals(before, l.changes());
    }

    @Test
    void aLedgerFromBeforeGetsItToo() throws IOException {
        Journal old = new Journal("");
        Journal wren = new Journal("Wren");
        wren.note(Journal.TOWN, "The soup is good on Mondays.");
        wren.met(Kind.HEARTWOOD);
        old.copy(wren);
        old = kept(old);
        Ledger.begin(old, false);
        assertEquals("The soup is good on Mondays.", text(old, old.notes(Journal.TOWN).getFirst()));
        assertEquals(ledger().notes(Journal.TOWN).size() + 1, old.notes(Journal.TOWN).size());
        assertEquals(List.of(Kind.HEARTWOOD), old.artifacts());
    }

    @Test
    void whatOneWroteStaysAndWhatOneStruckStaysStruck() {
        Journal l = ledger();
        Journal mine = new Journal("Alex");
        mine.met(Kind.LAMP);
        mine.write(Journal.key(Kind.LAMP), "oil!");
        mine.witnessed(Hint.EDGE_FALLS);
        mine.strike(Journal.key(Hint.EDGE_FALLS), 0, 2);
        mine.note(EDGE, "dry ledge");
        assertTrue(mine.copy(l));
        assertTrue(text(mine, Journal.key(Kind.LAMP)).endsWith("oil!"));
        assertEquals("-Falling- -kills- -most.-", text(mine, Journal.key(Hint.EDGE_FALLS)));
        assertEquals("dry ledge", text(mine, mine.notes(EDGE).getFirst()));
        String bas = mine.notes(EDGE).get(1);
        mine.strike(bas, 0, 0);
        mine.write(bas, "I counted");
        String now = text(mine, bas);
        assertFalse(mine.copy(l), "a second time there is nothing");
        l.copy(mine);
        mine.copy(l);
        assertEquals(now, text(mine, bas));
        assertEquals(l.notes(EDGE).size(), mine.notes(EDGE).size());
    }

    /** Everybody in a party gets the same, whoever comes first, and so does somebody who comes later, together with what the others wrote. */
    @Test
    void itIsThereForEverybody() {
        Journal l = ledger();
        Journal bo = new Journal("Bo");
        Journal cleo = new Journal("Cleo");
        bo.copy(l);
        bo.note(Journal.TOWN, "meet at the inn");
        l.copy(bo);
        cleo.copy(l);
        assertEquals(Set.copyOf(bo.notes(Journal.TOWN)), Set.copyOf(cleo.notes(Journal.TOWN)));
        assertEquals(bo.lights(), cleo.lights());
        bo.copy(cleo); // and from one book to another nothing comes twice
        assertEquals(cleo.notes(Journal.TOWN).size(), bo.notes(Journal.TOWN).size());
    }
}
