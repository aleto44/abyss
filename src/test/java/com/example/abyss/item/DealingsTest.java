package com.example.abyss.item;

import com.example.abyss.item.Dealings.Trust;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What the hall and the smuggler pay, and how the smuggler comes round. */
class DealingsTest {

    private final Dealings all = new Dealings();
    private final Item relic = new Item(Kind.BREATH_ANCHOR);

    @Test
    void theFirstOfItsKindPaysBestAndTheTenthMuchLess() {
        int first = all.hall(relic, true);
        int last = first;
        for (int i = 0; i < 9; i++) {
            all.toHall(relic);
            int now = all.hall(relic, true);
            assertTrue(now < last, "each less than the one before");
            last = now;
        }
        assertTrue(last < first * 0.4);
        assertTrue(all.hall(new Item(Kind.DEPTH_METER), true) > last, "another kind is still new to him");
    }

    @Test
    void theOthersAlwaysPayMoreThanTheHall() {
        for (int n = 0; n < 14; n++) {
            for (Kind k : Kind.values()) {
                if (k.artifact()) {
                    Item i = new Item(k);
                    int hall = all.hall(i, false);
                    assertTrue(all.unseen(i, false, Numbers.CONTACT) > hall, k + " after " + n);
                    assertTrue(all.unseen(i, false, Numbers.SMUGGLER) > all.unseen(i, false, Numbers.CONTACT));
                    all.toHall(i);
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
        all.toHall(relic);
        all.unseen(900);
        all.keep(70);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        all.write(new DataOutputStream(out));
        Dealings again = new Dealings();
        again.read(new DataInputStream(new ByteArrayInputStream(out.toByteArray())));
        assertEquals(1, again.eaten(Kind.BREATH_ANCHOR));
        assertEquals(Trust.CURIOUS, again.trust());
        assertEquals(70, again.kept());
    }
}
