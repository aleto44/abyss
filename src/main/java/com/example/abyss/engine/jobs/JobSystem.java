package com.example.abyss.engine.jobs;

import java.util.concurrent.PriorityBlockingQueue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * One pool of background workers pulling from a single priority queue. Lower priority
 * values run first. Cancelled jobs are skipped when dequeued. Callers keep the queue short
 * (they submit only a few jobs ahead), so priorities stay meaningful as the player moves.
 * <p>
 * Urgent jobs can't wait for a worker to finish what it is doing: a few helpers do nothing else and sleep the rest of
 * the time, and every worker takes them before anything in the queue.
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
    private final PriorityBlockingQueue<Job> urgent = new PriorityBlockingQueue<>();
    private final Thread[] workers;
    private final Thread[] helpers;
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
        helpers = new Thread[Math.max(1, threadCount / 2)];
        for (int i = 0; i < helpers.length; i++) {
            helpers[i] = new Thread(this::helpLoop, "abyss-helper-" + i);
            helpers[i].setDaemon(true);
            helpers[i].start();
        }
    }

    /** Submits a job that somebody is about to need. */
    public void submitUrgent(Job job) {
        urgent.add(job);
    }

    public void submit(Job job) {
        queue.add(job);
    }

    public int queuedCount() {
        return queue.size() + urgent.size();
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
        for (Thread helper : helpers) {
            helper.interrupt();
        }
    }

    private void workLoop() {
        while (running) {
            Job job;
            try {
                job = urgent.poll();
                if (job == null) {
                    job = queue.take();
                }
            } catch (InterruptedException e) {
                return;
            }
            run(job);
        }
    }

    private void helpLoop() {
        while (running) {
            try {
                run(urgent.take());
            } catch (InterruptedException e) {
                return;
            }
        }
    }

    private void run(Job job) {
        if (job.isCancelled()) {
            return;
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
