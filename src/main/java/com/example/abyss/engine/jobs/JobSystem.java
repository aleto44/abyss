package com.example.abyss.engine.jobs;

import java.util.concurrent.PriorityBlockingQueue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * One pool of background workers pulling from a single priority queue. Lower priority
 * values run first. Cancelled jobs are skipped when dequeued. Callers keep the queue short
 * (they submit only a few jobs ahead), so priorities stay meaningful as the player moves.
 */
public final class JobSystem {

    /** A unit of background work. Subclasses do their work in {@link #execute()}. */
    public abstract static class Job implements Comparable<Job> {
        private static final AtomicLong SEQUENCE = new AtomicLong();

        private final long priority;
        private final long sequence = SEQUENCE.getAndIncrement();
        private volatile boolean cancelled;
        private volatile boolean started;

        protected Job(long priority) {
            this.priority = priority;
        }

        protected abstract void execute();

        public void cancel() {
            cancelled = true;
        }

        public boolean isCancelled() {
            return cancelled;
        }

        /** Whether a worker has taken it up. One that hasn't can be cancelled without wasting work. */
        public boolean isStarted() {
            return started;
        }

        @Override
        public int compareTo(Job other) {
            int byPriority = Long.compare(priority, other.priority);
            if (byPriority != 0) {
                return byPriority;
            }
            return Long.compare(sequence, other.sequence);
        }
    }

    private final PriorityBlockingQueue<Job> queue = new PriorityBlockingQueue<>();
    private final Thread[] workers;
    private final AtomicInteger busy = new AtomicInteger();
    private volatile boolean running = true;

    public JobSystem(int threadCount) {
        workers = new Thread[threadCount];
        for (int i = 0; i < threadCount; i++) {
            Thread worker = new Thread(this::workLoop, "abyss-worker-" + i);
            worker.setDaemon(true);
            worker.setPriority(Thread.NORM_PRIORITY - 2);
            workers[i] = worker;
            worker.start();
        }
    }

    public void submit(Job job) {
        queue.add(job);
    }

    public int queuedCount() {
        return queue.size();
    }

    public int busyCount() {
        return busy.get();
    }

    public int threadCount() {
        return workers.length;
    }

    public void shutdown() {
        running = false;
        for (Thread worker : workers) {
            worker.interrupt();
        }
    }

    private void workLoop() {
        while (running) {
            Job job;
            try {
                job = queue.take();
            } catch (InterruptedException e) {
                return;
            }
            if (job.isCancelled()) {
                continue;
            }
            job.started = true;
            busy.incrementAndGet();
            try {
                job.execute();
            } catch (Throwable t) {
                System.err.println("[jobs] " + job.getClass().getSimpleName() + " failed: " + t);
                t.printStackTrace();
            } finally {
                busy.decrementAndGet();
            }
        }
    }
}
