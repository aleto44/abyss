package com.example.abyss.engine.jobs;

import org.junit.jupiter.api.parallel.Isolated;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Isolated("goes by real time")
class UrgentJobsTest {

    private static JobSystem.Job job(Runnable work) {
        return new JobSystem.Job(0) {
            @Override
            protected void execute() {
                work.run();
            }
        };
    }

    @Test
    void anUrgentJobDoesNotWaitForBusyWorkers() throws InterruptedException {
        JobSystem jobs = new JobSystem(2);
        CountDownLatch release = new CountDownLatch(1);
        CountDownLatch busy = new CountDownLatch(2);
        for (int i = 0; i < 2; i++) {
            jobs.submit(job(() -> {
                busy.countDown();
                try {
                    release.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }));
        }
        assertTrue(busy.await(10, TimeUnit.SECONDS), "both workers are held up");
        CountDownLatch done = new CountDownLatch(1);
        jobs.submitUrgent(job(done::countDown));
        assertTrue(done.await(10, TimeUnit.SECONDS), "done all the same");
        release.countDown();
        jobs.shutdown();
    }

    @Test
    void aCancelledUrgentJobIsSkipped() throws InterruptedException {
        JobSystem jobs = new JobSystem(1);
        boolean[] ran = new boolean[1];
        JobSystem.Job cancelled = job(() -> ran[0] = true);
        cancelled.cancel();
        jobs.submitUrgent(cancelled);
        CountDownLatch done = new CountDownLatch(1);
        jobs.submitUrgent(job(done::countDown));
        assertTrue(done.await(10, TimeUnit.SECONDS));
        jobs.shutdown();
        assertFalse(ran[0]);
    }
}
