package com.example.abyss.play;

import com.example.abyss.item.Creature;
import com.example.abyss.item.Haven;
import com.example.abyss.item.Hint;
import com.example.abyss.item.Journal;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Rarity;
import com.example.abyss.play.BookPainter.Box;
import com.example.abyss.play.BookPainter.What;
import com.example.abyss.world.gen.Layer;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** How the knowledge book is laid out, painted and written in. */
class PagesTest {

    private static final Pages.Measure SAME = new Pages.Measure() {
        @Override
        public double row(Pages.Row r) {
            return 58;
        }

        @Override
        public double note(Pages.Note n) {
            return 32;
        }
    };

    private static Pages.Group group(String page, Rarity r, int rows, int notes) {
        List<Pages.Row> all = new ArrayList<>();
        for (int i = 0; i < rows; i++) {
            all.add(new Pages.Row(page + i, Kind.LAMP, null, null, "Thing " + i, List.of()));
        }
        List<Pages.Note> n = new ArrayList<>();
        for (int i = 0; i < notes; i++) {
            n.add(new Pages.Note(page + "n" + i, List.of()));
        }
        return new Pages.Group(page, page, r, 7, 5, all, n);
    }

    @Test
    void aSlipComesWithItsFirstEntry() {
        Journal j = new Journal("Alex");
        assertTrue(Pages.slips(j).isEmpty());
        assertNull(Pages.leads(j, null));
        j.met(Kind.LAMP);
        assertEquals(List.of("tools"), Pages.slips(j).stream().map(Pages.Slip::id).toList());
        j.met(Kind.HEARTWOOD);
        j.been(Layer.THE_THROAT);
        assertEquals(List.of("artifacts", "augments", "tools", "THE_THROAT"), Pages.slips(j).stream().map(Pages.Slip::id).toList());
        assertEquals("augments", Pages.leads(j, "artifacts"));
        assertEquals("THE_THROAT", Pages.leads(j, null));
        assertEquals("tools", Pages.leads(j, "tools"));
    }

    /** After the town's ledger a beginner's book has slips for what was in it, and the lights come up under the artifacts though they know none. */
    @Test
    void theLedgerOpensSections() {
        Journal ledger = new Journal("");
        com.example.abyss.item.Ledger.begin(ledger, false);
        Journal j = new Journal("Alex");
        j.copy(ledger);
        assertEquals(List.of("artifacts", "lights", "tools", "town", "THE_EDGE"), Pages.slips(j).stream().map(Pages.Slip::id).toList());
        assertEquals("lights", Pages.leads(j, "artifacts"));
        assertTrue(Pages.groups(j, "lights").getFirst().rows().stream().allMatch(r -> r.light() != null));
        assertTrue(Pages.groups(j, "THE_EDGE").getFirst().rows().stream().allMatch(r -> r.light() == null));
        j.met(Kind.HEARTWOOD);
        assertEquals("augments", Pages.leads(j, "artifacts"));
    }

    @Test
    void everyRarityBeginsAPageAndNothingIsLost() {
        for (int common : new int[]{1, 5, 6, 7, 8, 12, 126}) {
            for (int notes : new int[]{0, 2, 4, 30}) {
                List<Pages.Group> groups = List.of(group("a", Rarity.COMMON, common, notes), group("b", Rarity.RARE, 32, 1));
                List<Pages.Leaf> leaves = Pages.leaves(groups, 452, 34, SAME);
                assertEquals(0, leaves.size() % 2);
                for (Pages.Group g : groups) {
                    List<Pages.Leaf> its = leaves.stream().filter(l -> l != null && l.group() == g).toList();
                    assertEquals(g.rows(), its.stream().flatMap(l -> l.rows().stream()).toList());
                    assertEquals(g.notes(), its.stream().flatMap(l -> l.notes().stream()).toList());
                    assertEquals(1, its.stream().filter(Pages.Leaf::first).count());
                    assertTrue(its.getFirst().first());
                    assertEquals(1, its.stream().filter(Pages.Leaf::blank).count(), "one place to write");
                    assertTrue(its.stream().allMatch(l -> l.rows().size() * 58 + l.notes().size() * 32 <= 452));
                }
            }
        }
    }

    @Test
    void everythingInTheBookHasADrawing() {
        for (Kind k : Kind.values()) {
            if (Journal.about(k) != null) {
                assertTrue(BookPainter.draws(k), k.toString());
            }
        }
        for (Creature c : Creature.values()) {
            assertTrue(BookPainter.draws(c), c.toString());
        }
        for (Haven h : Haven.values()) {
            assertTrue(BookPainter.draws(h), h.toString());
        }
    }

    /** With all there is to say of a layer the shelter still stands on its first page, and there is paper left to write on. */
    @Test
    void aShelterStandsUnderWhatItsLayerIsLike() {
        com.badlogic.gdx.utils.GdxNativesLoader.load();
        for (Haven h : Haven.values()) {
            Journal j = new Journal("Alex");
            for (Hint i : Hint.values()) {
                j.witnessed(i);
            }
            assertTrue(Pages.groups(j, h.layer.name()).getFirst().rows().stream().allMatch(Pages.Row::hint), "not before they have come to it");
            j.found(h, true);
            List<Pages.Row> rows = Pages.groups(j, h.layer.name()).getFirst().rows();
            assertEquals(h, rows.getLast().haven());
            assertEquals(j.hints(h.layer).size() + 1, rows.size());
            Reading r = new Reading(j);
            r.opens();
            r.slip(h.layer.name());
            List<Box> all = paint(j, r);
            find(all, What.LINE, Journal.key(h), 0);
            assertTrue(all.stream().anyMatch(b -> b.what() == What.PAGE));
        }
    }

    private static List<Box> paint(Journal j, Reading r) {
        List<Pages.Group> groups = r.at == null ? List.of() : Pages.groups(j, r.at);
        BookPainter.Drawn d = new BookPainter().paint(new BookPainter.Scene(1, j.owner, Pages.slips(j), r.at, groups, r.page, r.pen, r.writing.toString(), r.cut, r.from, r.to));
        d.pixels().dispose();
        r.sheets = d.sheets();
        return d.boxes();
    }

    private static Box find(List<Box> all, What w, String key, int nr) {
        return all.stream().filter(b -> b.what() == w && b.key().equals(key) && b.nr() == nr).findFirst().orElseThrow();
    }

    private static void click(Reading r, List<Box> all, Box b) {
        r.press(all, b.x() + b.w() / 2, b.y() + b.h() / 2);
        r.release();
    }

    private static void type(Reading r, String what) {
        what.chars().forEach(c -> r.type((char) c));
    }

    @Test
    void thePenWritesOnThePaper() {
        com.badlogic.gdx.utils.GdxNativesLoader.load();
        Journal j = new Journal("Alex");
        j.witnessed(Hint.EDGE_FALLS);
        j.met(Kind.LAMP);
        String falls = Journal.key(Hint.EDGE_FALLS);
        Reading r = new Reading(j);
        r.opens();
        r.slip("THE_EDGE");
        List<Box> all = paint(j, r);
        click(r, all, find(all, What.WORD, falls, 1));
        assertTrue(r.writes());
        type(r, "a  bx\bc");
        all = paint(j, r);
        assertEquals(3, j.line(falls).size(), "not before the pen is put down");
        r.done();
        assertEquals("bc", j.line(falls).getLast().text());
        assertEquals(5, j.line(falls).size());
        // Dropped again: nothing.
        r.writes(falls, true);
        type(r, "no");
        r.forget();
        assertEquals(5, j.line(falls).size());
        // On blank paper.
        all = paint(j, r);
        Box blank = all.stream().filter(b -> b.what() == What.PAGE).findFirst().orElseThrow();
        click(r, all, blank);
        type(r, "north side");
        // A click elsewhere puts it down as well.
        click(r, all, find(all, What.SLIP, "tools", 0));
        assertFalse(r.writes());
        assertEquals("tools", r.at);
        assertEquals(1, j.notes("THE_EDGE").size());
    }

    @Test
    void draggingCrossesOutAndBack() {
        com.badlogic.gdx.utils.GdxNativesLoader.load();
        Journal j = new Journal("Alex");
        j.witnessed(Hint.EDGE_FALLS);
        String falls = Journal.key(Hint.EDGE_FALLS);
        Reading r = new Reading(j);
        r.opens();
        List<Box> all = paint(j, r);
        for (boolean cut : new boolean[]{true, false}) {
            Box a = find(all, What.WORD, falls, 0);
            Box b = find(all, What.WORD, falls, 1);
            r.press(all, a.x() + 5, a.y() + 8);
            r.drag(all, b.x() + 12, b.y() + 8);
            r.release();
            assertEquals(List.of(cut, cut, false), j.line(falls).stream().map(Journal.Word::cut).toList());
            assertFalse(r.writes());
        }
    }

    @Test
    void itIsLeafedThrough() {
        com.badlogic.gdx.utils.GdxNativesLoader.load();
        Journal j = new Journal("Alex");
        for (Kind k : Kind.values()) {
            j.met(k);
        }
        Reading r = new Reading(j);
        r.opens();
        r.slip("artifacts");
        assertEquals("utility", r.at);
        List<Box> all = paint(j, r);
        assertTrue(all.stream().filter(b -> b.what() == What.FLAG).count() > 1);
        assertTrue(all.stream().noneMatch(b -> b.what() == What.BACK));
        click(r, all, all.stream().filter(b -> b.what() == What.ON).findFirst().orElseThrow());
        assertEquals(1, r.page);
        r.leaf(-1);
        r.leaf(-1);
        assertEquals(0, r.page);
        r.leaf(99);
        assertEquals(0, r.page);
    }
}
