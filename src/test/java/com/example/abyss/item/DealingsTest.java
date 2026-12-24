package com.example.abyss.item;

import com.example.abyss.item.Dealings.Trust;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What the hall and the smuggler pay, and how the smuggler comes round. */
class DealingsTest {

    private final Dealings all = new Dealings();
    private final Item relic = new Item(Kind.BREATH_ANCHOR);

    @Test
    void aKindFetchesTheSameHoweverManyThereWere() {
        int first = all.hall(relic, true);
        assertEquals(first - Numbers.leaderPays(relic, true), all.isNew(relic));
        assertTrue(all.isNew(relic) > 0, "he likes what he hasn't tasted");
        for (int i = 0; i < 30; i++) {
            all.toHall(relic, "Ada");
            assertEquals(Numbers.leaderPays(relic, true), all.hall(relic, true));
        }
        assertTrue(all.isNew(new Item(Kind.DEPTH_METER)) > 0, "another kind is still new to him");
        assertEquals(0, all.isNew(new Item(Kind.FIND)), "that is no artifact");
    }

    @Test
    void whoSellsFirstMakesNoDifferenceToAnybody() {
        String[] names = {"Ada", "Bo", "Cy"};
        Item[] haul = {relic, new Item(Kind.JOINT_PICK), relic, new Item(Kind.SWARM), relic};
        // Everybody has some of it, and they sell in one order or in the other.
        int[][] got = new int[2][3];
        for (int way = 0; way < 2; way++) {
            Dealings d = new Dealings();
            for (String who : names) {
                d.joins(who);
            }
            for (int i = 0; i < haul.length; i++) {
                int nr = way == 0 ? i : haul.length - 1 - i;
                got[way][nr % 3] += d.hall(haul[nr], false);
                d.toHall(haul[nr], names[nr % 3]);
            }
            for (int k = 0; k < 3; k++) {
                got[way][k] += d.collects(names[k]);
                assertEquals(0, d.collects(names[k]), "only once");
            }
        }
        assertArrayEquals(got[0], got[1]);
    }

    @Test
    void whoIsAwayGetsTheirPartAndWhoComesLaterNothingOfWhatWas() throws IOException {
        all.joins("Bo");
        int more = all.isNew(relic);
        all.toHall(relic, "Ada");
        all.joins("Cy");
        all.joins("Bo");
        Dealings again = kept();
        assertEquals(more, again.collects("Bo"));
        assertEquals(0, again.collects("Cy"));
        assertEquals(0, again.collects("Ada"), "she was paid when she sold it");
    }

    @Test
    void whatWasSavedBeforeThereWerePartiesIsRead() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        DataOutputStream to = new DataOutputStream(out);
        to.writeByte(1);
        to.writeInt(1);
        to.writeUTF("BREATH_ANCHOR");
        to.writeInt(5);
        to.writeLong(900);
        to.writeBoolean(false);
        to.writeInt(70);
        all.read(new DataInputStream(new ByteArrayInputStream(out.toByteArray())));
        assertEquals(5, all.eaten(Kind.BREATH_ANCHOR));
        assertEquals(0, all.isNew(relic));
        assertEquals(70, all.kept());
        assertEquals(0, all.collects("Ada"));
    }

    private Dealings kept() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        all.write(new DataOutputStream(out));
        Dealings again = new Dealings();
        again.read(new DataInputStream(new ByteArrayInputStream(out.toByteArray())));
        return again;
    }

    @Test
    void theOthersAlwaysPayMoreThanTheHall() {
        for (int n = 0; n < 2; n++) {
            for (Kind k : Kind.values()) {
                if (k.artifact()) {
                    Item i = new Item(k);
                    int hall = all.hall(i, false);
                    assertTrue(all.unseen(i, false, Numbers.CONTACT) > hall, k + " after " + n);
                    assertTrue(all.unseen(i, false, Numbers.SMUGGLER) > all.unseen(i, false, Numbers.CONTACT));
                    all.toHall(i, "Ada");
                }
            }
        }
        Item stolen = new Item(Kind.BREATH_ANCHOR, 1, "the town");
        assertTrue(all.unseen(stolen, false, Numbers.SMUGGLER) < Numbers.leaderPays(stolen, false), "it doesn't pay to steal from the hall and sell it at the port");
    }

    @Test
    void trustGrowsByWhatWasSoldAndTheContactIsOnlyEverToldOf() {
        assertEquals(Trust.STRANGER, all.trust());
        all.unseen((int) Numbers.TRUST[0]);
        assertEquals(Trust.CURIOUS, all.trust());
        all.unseen((int) (Numbers.TRUST[1] - Numbers.TRUST[0]));
        assertEquals(Trust.NAMED, all.trust());
        assertFalse(all.ready());
        all.unseen(99999);
        assertTrue(all.ready());
        assertEquals(Trust.NAMED, all.trust(), "nobody has said it yet");
        all.told();
        assertEquals(Trust.TOLD, all.trust());
        assertFalse(all.ready());
    }

    @Test
    void itIsKept() throws IOException {
        all.toHall(relic, "Ada");
        all.unseen(900);
        all.keep(70);
        Dealings again = kept();
        assertEquals(1, again.eaten(Kind.BREATH_ANCHOR));
        assertEquals(Trust.CURIOUS, again.trust());
        assertEquals(70, again.kept());
    }
}
