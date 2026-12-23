package com.example.abyss.item;

import org.junit.jupiter.api.Test;

import com.example.abyss.world.gen.Layer;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What fits in a bag and where, and that a save finds it there again. */
class BagTest {

    private static Bag bag() {
        return new Bag(Numbers.BAG_WIDE, Numbers.BAG_HIGH, true);
    }

    private static void nothingOverlaps(Bag b) {
        for (int y = 0; y < b.rows(); y++) {
            for (int x = 0; x < b.wide; x++) {
                Bag.Place at = b.at(x, y);
                for (Bag.Place p : b.places()) {
                    if (p.covers(x, y)) {
                        assertTrue(p.x() == at.x() && p.y() == at.y() && p.item().kind() == at.item().kind(), p + " and " + at);
                    }
                }
            }
        }
    }

    @Test
    void whateverHasRoomGoesInHoweverMuchThatIs() {
        Bag b = bag();
        int crates = 0;
        while (b.add(new Item(Kind.CRATE))) {
            crates++;
        }
        assertEquals(2, crates, "five by five each, in eight by ten");
        int nails = 0;
        while (b.add(new Item(Kind.NAIL))) {
            nails++;
        }
        assertEquals(80 - 50, nails, "every slot that is left");
        assertEquals(1, b.full(), 1e-6);
        assertFalse(b.fits(new Item(Kind.DEPTH_METER)));
        nothingOverlaps(b);
    }

    @Test
    void aLongThingIsTurnedWhereItOnlyFitsSo() {
        Bag b = new Bag(8, 3, false);
        assertTrue(b.add(new Item(Kind.JOINT_PICK)));
        Bag.Place p = b.places().getFirst();
        assertTrue(p.turned() && p.wide() == 4 && p.high() == 1);
        assertFalse(b.free(new Item(Kind.JOINT_PICK), 0, 0, false));
        assertFalse(b.free(new Item(Kind.JOINT_PICK), 5, 1, true), "it would stick out");
        assertTrue(b.add(new Item(Kind.JOINT_PICK), 4, 2, true));
        assertFalse(b.fits(new Item(Kind.SPEAR)));
    }

    @Test
    void smallThingsOfOneKindLieInAStack() {
        Bag b = bag();
        for (int i = 0; i < 7; i++) {
            assertTrue(b.add(new Item(Kind.DRESSING)));
        }
        assertEquals(List.of(5, 2), b.places().stream().map(p -> p.item().count()).toList());
        assertEquals(2 / 80f, b.full(), 1e-6);
        assertFalse(b.free(new Item(Kind.LETTER), 0, 0, false), "not with another kind");
        assertTrue(b.add(new Item(Kind.DRESSING, 1, "the inn")));
        assertEquals(3, b.places().size(), "what is stolen doesn't lie with what isn't");
        // Taken apart, the rest stays where it is.
        Item five = b.places().getFirst().item();
        assertEquals(new Item(Kind.DRESSING, 3, Item.NOBODY), b.split(five, 3));
        assertEquals(2, b.at(0, 0).item().count());
        assertEquals(5, b.count(Kind.DRESSING));
    }

    @Test
    void asMuchGoesInAsThereIsRoomFor() {
        Bag b = new Bag(1, 1, false);
        b.add(new Item(Kind.APPLE, 7, Item.NOBODY));
        Item more = new Item(Kind.APPLE, 5, Item.NOBODY);
        assertEquals(3, b.space(more));
        assertFalse(b.add(more), "all of it or nothing");
        assertEquals(2, b.fill(more).count());
        assertEquals(10, b.count(Kind.APPLE));
        assertEquals(more, b.fill(more));
    }

    @Test
    void coinsTakeNoSlotsInAPurseAndOneInAChest() {
        Bag b = bag();
        b.put(Item.coins(30));
        b.put(Item.coins(12));
        assertEquals(42, b.coins());
        assertTrue(b.places().isEmpty() && b.pay(40) && b.coins() == 2 && !b.pay(3));
        Bag chest = new Bag(10, 6, false);
        chest.put(Item.coins(5));
        chest.put(Item.coins(6));
        assertEquals(1, chest.places().size());
        assertEquals(11, chest.coins());
    }

    @Test
    void whatThereIsNoRoomForCanOnlyComeOut() {
        Bag b = new Bag(4, 4, false);
        b.put(new Item(Kind.COIL));
        b.put(new Item(Kind.COIL));
        assertEquals(2, b.items().size());
        assertEquals(7, b.rows());
        Item under = b.at(0, 4).item();
        assertFalse(b.free(new Item(Kind.NAIL), 3, 4, false));
        assertTrue(b.remove(under));
        assertEquals(4, b.rows());
    }

    @Test
    void whatIsHeldGoesBackToWhereItWas() {
        Belongings own = new Belongings();
        Item rope = new Item(Kind.ENDLESS_ROPE);
        Item pick = new Item(Kind.JOINT_PICK);
        own.bag.add(rope, 5, 7, false);
        own.bag.add(pick, 2, 9, true);
        assertTrue(own.hold(rope) && own.hold(pick) && own.hold(null));
        assertEquals(new Bag.Place(rope, 5, 7, false), own.bag.where(rope));
        assertEquals(new Bag.Place(pick, 2, 9, true), own.bag.where(pick));
    }

    @Test
    void somethingIsPutAwayWhereverThereIsRoom() {
        Belongings own = new Belongings();
        while (own.bag.add(new Item(Kind.NAIL))) {
            assertNull(own.hand);
        }
        assertNull(own.pocket(new Item(Kind.KNIFE)));
        assertNull(own.pocket(new Item(Kind.LAMP)));
        assertEquals(2, own.hooks.size());
        assertNull(own.pocket(new Item(Kind.CRATE)));
        assertEquals(Kind.CRATE, own.hand.kind());
        assertEquals(Kind.LAMP, own.pocket(new Item(Kind.LAMP)).kind(), "nowhere left");
        // And one of a stack in the hands is used up.
        own.hand = new Item(Kind.DRESSING, 2, Item.NOBODY);
        own.use();
        assertEquals(1, own.hand.count());
        own.use();
        assertNull(own.hand);
    }

    @Test
    void clothesAreWornAndComeOffAgain() {
        Belongings own = new Belongings();
        Item coat = new Item(Kind.GREATCOAT);
        Item cape = new Item(Kind.CAPE);
        own.bag.put(coat);
        own.hand = cape;
        assertTrue(own.dress(coat));
        assertTrue(own.dress(cape));
        assertSame(cape, own.clothed(Kind.Part.BODY));
        assertSame(coat, own.hand, "what they had on is in their hands");
        assertFalse(own.all().contains(cape));
        assertTrue(own.everything().contains(cape));
        assertFalse(own.dress(new Item(Kind.HOOD)), "not one they haven't got");
        assertTrue(own.undress(Kind.Part.BODY));
        assertNull(own.clothed(Kind.Part.BODY));
        assertTrue(own.bag.has(Kind.CAPE));
    }

    @Test
    void aToolIsNoArtifact() {
        Belongings nobody = new Belongings();
        for (Kind k : Kind.values()) {
            assertEquals(k.sort == Kind.Sort.UTILITY || k.sort == Kind.Sort.AUGMENT, k.artifact(), k.label);
            if (k.sort == Kind.Sort.TOOL) {
                assertTrue(k.rarity == null && !k.blue && nobody.knows(k), k.label + ": no rarity, no glow and no question mark");
            } else if (k.artifact()) {
                assertTrue(k.rarity != null && !nobody.knows(k), k.label);
            }
        }
    }

    @Test
    void aHoleThroughTheChestMakesTheBagLonger() {
        Belongings own = new Belongings();
        own.putOn(Kind.HOLLOW_CHEST, 0);
        assertTrue(own.bag.add(new Item(Kind.CRATE), 0, 9, false));
        assertEquals(new Bag.Place(new Item(Kind.CRATE), 0, 9, false), kept(own).bag.places().getFirst());
    }

    private static Belongings kept(Belongings own) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            own.write(new DataOutputStream(out));
            Belongings again = new Belongings();
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(out.toByteArray()));
            again.read(in);
            assertEquals(0, in.available());
            return again;
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    @Test
    void aSaveKeepsEverythingWhereItIs() {
        Belongings own = new Belongings();
        own.bag.put(Item.coins(17));
        own.bag.add(new Item(Kind.JOINT_PICK), 3, 6, true);
        own.bag.add(new Item(Kind.LETTER, 1, "the inn"), 7, 9, false);
        own.hooks.add(new Item(Kind.LAMP));
        own.hand = new Item(Kind.HALF_DOOR);
        own.lifted = new Item(Kind.APPLE, 3, Item.NOBODY);
        Item hood = new Item(Kind.HOOD);
        own.bag.put(hood);
        own.dress(hood);
        own.learn(Kind.NAIL);
        own.injuries.harm(Injuries.Part.LEFT_ARM, 2);
        own.been(-1700);
        own.been(-20);
        Belongings again = kept(own);
        // What was on the pointer is in the bag.
        assertEquals(3, again.bag.count(Kind.APPLE));
        own.bag.put(own.lifted);
        own.lifted = null;
        assertEquals(own.bag.places(), again.bag.places());
        assertEquals(own.everything(), again.everything());
        assertEquals(Kind.HOOD, again.clothed(Kind.Part.HEAD).kind());
        assertTrue(again.knows(Kind.NAIL) && again.injuries.of(Injuries.Part.LEFT_ARM) == Injuries.State.BROKEN && again.bag.coins() == 17);
        assertTrue(again.deepest() == -1700 && again.been(Layer.HANGING_GARDENS) && again.been(Layer.THE_EDGE) && !again.been(Layer.FOREST_DEPTHS));
    }

    /** As it was written while a bag was a list, and what is in it had a volume and a weight. */
    @Test
    void aSaveFromBeforeThereWereSlotsIsPackedAnew() throws IOException {
        List<Item> had = new ArrayList<>(List.of(Item.coins(30), new Item(Kind.LAMP), new Item(Kind.BREAD), new Item(Kind.KNIFE), new Item(Kind.CRATE), new Item(Kind.SPEAR)));
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bytes);
        out.writeInt(had.size());
        for (Item i : had) {
            i.write(out);
        }
        out.writeInt(1);
        new Item(Kind.ENDLESS_ROPE).write(out);
        out.writeBoolean(true);
        new Item(Kind.JOINT_PICK).write(out);
        out.writeInt(1);
        out.writeUTF("HEARTWOOD");
        out.writeDouble(12);
        out.writeInt(1);
        out.writeUTF("NAIL");
        out.writeFloat(80);
        Belongings own = new Belongings();
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes.toByteArray()));
        own.read(in);
        assertEquals(0, in.available());
        assertEquals(30, own.bag.coins());
        assertEquals(had.size() + 2, own.all().size());
        assertEquals(Numbers.BAG_HIGH, own.bag.rows(), "all of it has room");
        nothingOverlaps(own.bag);
        assertTrue(own.hand.kind() == Kind.JOINT_PICK && own.wears(Kind.HEARTWOOD) && own.knows(Kind.NAIL) && !own.injuries.any());
        // And a chest of then.
        Bag chest = new Bag(10, 8, false);
        ByteArrayOutputStream old = new ByteArrayOutputStream();
        DataOutputStream o = new DataOutputStream(old);
        o.writeInt(1);
        new Item(Kind.BOTTLE, 1, "the inn").write(o);
        chest.read(new DataInputStream(new ByteArrayInputStream(old.toByteArray())));
        assertEquals("the inn", chest.places().getFirst().item().owner());
        assertNotSame(null, chest.at(0, 1));
    }
}
