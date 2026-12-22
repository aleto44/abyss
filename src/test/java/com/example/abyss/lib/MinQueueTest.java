package com.example.abyss.lib;

import org.junit.jupiter.api.Test;

import java.util.PriorityQueue;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MinQueueTest {

    private record Entry(double key, double cost, long item) {
    }

    /** Roads and towns are the same as when they were found with a PriorityQueue only if ties come out in its order. */
    @Test
    void givesTheOrderOfAPriorityQueueTiesToo() {
        Random random = new Random(5);
        PriorityQueue<Entry> expected = new PriorityQueue<>((a, b) -> Double.compare(a.key, b.key));
        MinQueue queue = new MinQueue();
        for (int k = 0; k < 50_000; k++) {
            if (expected.isEmpty() || random.nextInt(5) < 3) {
                Entry e = new Entry(random.nextInt(40), random.nextDouble(), k);
                expected.add(e);
                queue.add(e.key, e.cost, e.item);
            } else {
                Entry e = expected.poll();
                assertEquals(e.item, queue.poll());
                assertEquals(e.cost, queue.cost());
            }
        }
        while (!expected.isEmpty()) {
            assertEquals(expected.poll().item, queue.poll());
        }
        assertTrue(queue.isEmpty());
    }
}
