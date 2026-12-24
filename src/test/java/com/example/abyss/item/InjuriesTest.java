package com.example.abyss.item;

import com.example.abyss.item.Injuries.Part;
import com.example.abyss.item.Injuries.State;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InjuriesTest {

    private final Injuries i = new Injuries();

    private static float speed(double blocks) {
        return (float) Math.sqrt(2 * com.example.abyss.entity.Body.GRAVITY * blocks);
    }

    @Test
    void theFurtherTheFallTheWorse() {
        assertFalse(i.fall(speed(4), true));
        assertFalse(i.any(), "a jump off a roof is nothing");
        assertFalse(i.fall(speed(7), true));
        assertTrue(i.of(Part.LEFT_LEG) == State.HURT && i.of(Part.RIGHT_LEG) == State.FINE);
        i.clear();
        i.fall(speed(12), false);
        assertTrue(i.of(Part.RIGHT_LEG) == State.BROKEN && i.of(Part.LEFT_LEG) == State.HURT && i.of(Part.BODY) == State.FINE);
        i.clear();
        i.fall(speed(20), true);
        assertEquals(2, i.legs(State.BROKEN));
        assertEquals(State.HURT, i.of(Part.BODY));
        i.clear();
        assertFalse(i.fall(speed(30), true), "it is still not the end");
        assertEquals(State.BROKEN, i.of(Part.BODY));
        i.clear();
        assertTrue(i.fall(speed(40), true));
    }

    @Test
    void threadSewsAPartTogetherAndIsKept() throws IOException {
        assertFalse(i.wind(Part.HEAD), "nothing is wrong with it");
        i.harm(Part.HEAD, 2);
        i.harm(Part.BODY, 1);
        assertTrue(i.wind(Part.HEAD));
        assertFalse(i.wind(Part.HEAD), "there is some in it");
        assertEquals(Part.BODY, i.needs(true), "that one is seen to");
        assertTrue(i.dulls() > 0);
        i.sews(Numbers.THREAD_SEWS / 2);
        assertEquals(0.5f, i.thread(Part.HEAD), 0.01);
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        ByteArrayOutputStream thread = new ByteArrayOutputStream();
        i.write(new DataOutputStream(body));
        i.writeThread(new DataOutputStream(thread));
        Injuries j = new Injuries();
        j.read(new DataInputStream(new ByteArrayInputStream(body.toByteArray())));
        j.readThread(new DataInputStream(new ByteArrayInputStream(thread.toByteArray())));
        assertEquals(0.5f, j.thread(Part.HEAD), 0.01);
        assertEquals(Part.HEAD, j.sews(Numbers.THREAD_SEWS / 2 + 0.1f));
        assertEquals(State.FINE, j.of(Part.HEAD));
        assertEquals(State.HURT, j.of(Part.BODY));
        assertEquals(0, j.dulls());
    }

    @Test
    void whoFallsOnBrokenLegsHurtsTheirBodyAndInTheEndDies() {
        i.fall(speed(20), true);
        int falls = 0;
        while (!i.fall(speed(12), true)) {
            assertTrue(++falls < 6);
        }
        assertTrue(falls >= 1, "not of the first");
    }

    @Test
    void limbsNeverKillAndHeadAndBodyDo() {
        for (Part p : Part.values()) {
            i.clear();
            assertFalse(i.harm(p, 2));
            assertEquals(p.vital(), i.harm(p, 1), p.label);
        }
    }

    @Test
    void knocksAddUpUnlessTheyAreForgotten() {
        i.harm(Part.HEAD, 0.6f);
        i.forget(0.5f);
        i.harm(Part.HEAD, 0.6f);
        assertFalse(i.any());
        i.harm(Part.HEAD, 0.6f);
        assertEquals(State.HURT, i.of(Part.HEAD));
    }

    @Test
    void aSplintMakesABrokenLegAHurtOneAndRestDoesTheRest() {
        i.harm(Part.LEFT_LEG, 2);
        assertTrue(i.leap() == 0 && i.pace() < 0.7f);
        assertEquals(Part.LEFT_LEG, i.worst());
        assertTrue(i.bind(Part.LEFT_LEG));
        assertTrue(i.of(Part.LEFT_LEG) == State.HURT && i.bound(Part.LEFT_LEG) && i.leap() > 0.5f);
        assertFalse(i.bind(Part.LEFT_LEG), "nothing is broken any more");
        i.heal(0.6f);
        i.heal(0.6f);
        assertFalse(i.any() || i.bound(Part.LEFT_LEG));
        assertEquals(1, i.pace());
    }

    @Test
    void whatEachPartIsFor() {
        assertTrue(Float.isInfinite(i.breath()) && i.climb() == 1 && i.work() == 1);
        i.harm(Part.BODY, 1);
        float hurt = i.breath();
        i.harm(Part.BODY, 1);
        assertTrue(i.breath() < hurt);
        i.harm(Part.RIGHT_ARM, 2);
        assertTrue(i.climb() == 0 && i.work() < 1);
        for (Part p : Part.values()) {
            assertEquals(i.of(p) == State.FINE, i.says(p).isEmpty());
        }
    }

    @Test
    void itIsKept() throws IOException {
        i.harm(Part.HEAD, 1.4f);
        i.harm(Part.LEFT_LEG, 2);
        i.bind(Part.LEFT_LEG);
        i.heal(0.3f);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        i.write(new DataOutputStream(bytes));
        Injuries again = new Injuries();
        again.read(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray())));
        for (Part p : Part.values()) {
            assertTrue(again.of(p) == i.of(p) && again.bound(p) == i.bound(p) && again.mended(p) == i.mended(p));
        }
    }
}
