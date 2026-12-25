package com.example.abyss.life;

import com.example.abyss.item.Injuries.Part;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What armor does with a blow, where a blow is to be seen on it, and that every armor is one that can be worn. */
class ArmorTest {

    private static final Item IRON = new Item(Kind.PLATES);

    /** The number 1 finds no gap, and lands on the covered half of an arm when it is even. */
    private static Armor.Met meets(Item worn, Part at, Cut.Way way, boolean heavy) {
        return Armor.meets(worn, at, false, at.arm() ? 2 : 1, way, heavy, 0.2f);
    }

    @Test
    void everyArmorIsWornInThePlaceOfACoat() {
        for (Kind k : Kind.values()) {
            assertEquals(k.armor(), Armor.of(k) != null, k.label);
            assertTrue(!k.armor() || k.part == Kind.Part.BODY && k.sort == Kind.Sort.CLOTHES, k.label);
        }
        assertNull(Armor.of((Item) null));
        assertNull(Armor.of(new Item(Kind.GREATCOAT)));
    }

    @Test
    void ironTurnsEdgesAndPointsAndLetsWeightThrough() {
        Armor.Met cut = meets(IRON, Part.BODY, Cut.Way.EDGE, false);
        Armor.Met arrow = meets(IRON, Part.BODY, Cut.Way.POINT, false);
        Armor.Met pick = meets(IRON, Part.BODY, Cut.Way.PICK, true);
        Armor.Met hammer = meets(IRON, Part.BODY, Cut.Way.WEIGHT, true);
        assertTrue(cut.bounces() && cut.felt() < 0.25f);
        assertTrue(arrow.bounces() && arrow.felt() < 0.25f);
        assertTrue(!pick.bounces() && pick.felt() > 0.9f);
        assertTrue(hammer.bounces() && hammer.felt() > 0.8f && hammer.felt() < 1);
        assertEquals(Hide.Trace.DENT, hammer.trace());
    }

    /** The table in {@code docs/game/fighting.md}, row by row: who does better against what. */
    @Test
    void eachIsGoodForWhatItIsMadeOf() {
        Item quilt = new Item(Kind.QUILT);
        Item hide = new Item(Kind.BOILED);
        for (boolean heavy : new boolean[]{false, true}) {
            float cloth = meets(quilt, Part.BODY, Cut.Way.EDGE, heavy).felt();
            float leather = meets(hide, Part.BODY, Cut.Way.EDGE, heavy).felt();
            float iron = meets(IRON, Part.BODY, Cut.Way.EDGE, heavy).felt();
            assertTrue(cloth < 0.8f && leather < cloth && iron < leather, "blades " + cloth + " " + leather + " " + iron);
            cloth = meets(quilt, Part.BODY, Cut.Way.WEIGHT, heavy).felt();
            leather = meets(hide, Part.BODY, Cut.Way.WEIGHT, heavy).felt();
            iron = meets(IRON, Part.BODY, Cut.Way.WEIGHT, heavy).felt();
            assertTrue(cloth < leather && cloth < iron && leather < 0.95f, "weight " + cloth + " " + leather + " " + iron);
        }
        assertEquals(1, meets(quilt, Part.BODY, Cut.Way.POINT, false).felt());
        assertTrue(meets(hide, Part.BODY, Cut.Way.POINT, false).bounces());
        assertEquals(1, meets(hide, Part.BODY, Cut.Way.POINT, true).felt());
        for (boolean big : new boolean[]{false, true}) {
            float cloth = Armor.bitten(quilt, Part.BODY, false, 1, big, false).felt();
            float leather = Armor.bitten(hide, Part.BODY, false, 1, big, false).felt();
            float iron = Armor.bitten(IRON, Part.BODY, false, 1, big, false).felt();
            assertTrue(big ? cloth > leather && leather > iron : cloth < 0.2f && leather < cloth && iron < 0.2f, "teeth " + cloth + " " + leather + " " + iron);
        }
        assertTrue(Armor.bitten(IRON, Part.BODY, false, 1, true, true).felt() > 0.4f, "the biggest jaws bend iron");
        assertTrue(Armor.QUILT.hot() > Armor.PLATES.hot() && Armor.BOILED.hot() == 1);
        assertTrue(Armor.QUILT.drinks() && !Armor.BOILED.drinks() && Armor.PLATES.sinks() > 0);
        assertTrue(Armor.QUILT.heard(true, false) == 1 && Armor.BOILED.heard(true, false) < Armor.PLATES.heard(true, false));
        assertEquals(0, Armor.QUILT.stiff() + Armor.BOILED.stiff());
        assertTrue(com.example.abyss.item.Numbers.warms(Kind.QUILT, 0) > 0.4f && com.example.abyss.item.Numbers.warms(Kind.QUILT, 1) < 0);
    }

    @Test
    void allOfThemShowWhereTheyWereHit() {
        for (Armor a : Armor.values()) {
            Item worn = new Item(a.kind);
            java.util.Set<String> seen = new java.util.HashSet<>();
            for (float w : new float[]{0, 0.3f, 0.9f}) {
                Outfit o = Outfit.player(java.util.Map.of(), 0.5f, null, worn.marked(0, w).marked(2, w));
                assertEquals(w > 0.6f, o.dents(Armor.Place.FRONT) > Outfit.HOLED);
                assertEquals(0, o.dents(Armor.Place.BACK));
                seen.add(o.key());
                assertNotNull(o.figure());
            }
            assertEquals(3, seen.size(), a + "");
        }
    }

    @Test
    void headLegsAndForearmsAreOpenAndSoIsAGap() {
        for (Part p : new Part[]{Part.HEAD, Part.LEFT_LEG, Part.RIGHT_LEG}) {
            for (int dice = 0; dice < 40; dice++) {
                assertNull(Armor.meets(IRON, p, false, dice, Cut.Way.EDGE, false, 0), p.label);
            }
        }
        int arm = 0;
        int cuts = 0;
        int thrusts = 0;
        for (int dice = 0; dice < 840; dice++) {
            arm += Armor.meets(IRON, Part.LEFT_ARM, false, dice, Cut.Way.EDGE, false, 0) == null ? 1 : 0;
            cuts += Armor.meets(IRON, Part.BODY, false, dice, Cut.Way.EDGE, false, 0) == null ? 1 : 0;
            thrusts += Armor.meets(IRON, Part.BODY, false, dice, Cut.Way.POINT, false, 0) == null ? 1 : 0;
        }
        assertEquals(420, arm);
        assertTrue(cuts > 0 && thrusts > 1.5 * cuts && thrusts < 200, cuts + " " + thrusts);
    }

    @Test
    void itNeverWearsOut() {
        for (Armor a : Armor.values()) {
            Item worn = new Item(a.kind);
            for (Cut.Way way : Cut.Way.values()) {
                Armor.Met first = meets(worn, Part.BODY, way, true);
                Item now = worn;
                for (int i = 0; i < 50; i++) {
                    Armor.Met met = meets(now, Part.BODY, way, true);
                    assertTrue(met.felt() == first.felt() && met.bounces() == first.bounces(), a + " " + way);
                    now = met.after();
                }
                assertTrue(now.marked(0) > 0.5f == (first.trace() != Hide.Trace.NONE) && now.marked(1) == 0, a + " " + way + ": and it shows where it was hit");
            }
        }
    }

    /** What they wear stays dented when they themselves are well again, however often they are hit after that. */
    @Test
    void othersKeepTheMarksOnTheirsToo() {
        Flesh f = new Flesh();
        for (int i = 0; i < 40; i++) {
            for (Hide h : new Hide[]{Hide.PLATE, Hide.FLESH}) {
                float[] on = {1, 0, 0};
                Cut c = new Cut(Kind.HAMMER, true, false, 1, new float[]{0, 0, 1}, on, 0, 1, 0, new Touch.Spot(h == Hide.PLATE ? 1 : 2, 1, 0, 30, 5), null);
                c.meets(h);
                f.mark(c, new com.example.abyss.life.Affine(), 1, 0x808080, null);
            }
        }
        assertTrue(f.shows(Hide.Trace.DENT, 1) && f.shows(Hide.Trace.BRUISE, 2));
        assertTrue(f.mends());
        assertTrue(f.shows(Hide.Trace.DENT, 1) && !f.shows(Hide.Trace.BRUISE));
        assertFalse(new Flesh().mends());
    }

    @Test
    void itsMarksAreKeptForGood() throws IOException {
        Item worn = IRON.marked(0, 0.3f).marked(3, 1).of("the town");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        worn.write(new DataOutputStream(out));
        new Item(Kind.KNIFE).write(new DataOutputStream(out));
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(out.toByteArray()));
        assertEquals(worn, Item.read(in));
        assertEquals(new Item(Kind.KNIFE), Item.read(in));
    }
}
