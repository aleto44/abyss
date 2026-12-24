package com.example.abyss.engine.profile;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.lang.management.ManagementFactory;

/**
 * The time a thread has really run, which a busy computer doesn't stretch by making it wait its turn. (It still runs slower beside others:
 * two threads share a core.) Java's own clock for it moves in steps of 16 ms on Windows, too coarse for a frame, so there it is counted in
 * the processor's cycles.
 */
public final class ThreadClock {

    private static final com.sun.management.ThreadMXBean THREADS = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();

    /** Windows's count of the cycles a thread has run; null elsewhere. */
    private static final MethodHandle CYCLES = cycles();
    /** The calling thread, whichever it is. */
    private static final MemorySegment THIS = MemorySegment.ofAddress(-2);
    private final MemorySegment out = Arena.global().allocate(ValueLayout.JAVA_LONG);
    private final double millisPerCycle;

    /** For the thread that makes it. */
    public ThreadClock() {
        millisPerCycle = CYCLES == null ? 0 : calibrate();
    }

    private static MethodHandle cycles() {
        if (!System.getProperty("os.name").startsWith("Windows")) {
            return null;
        }
        return Linker.nativeLinker().downcallHandle(
                SymbolLookup.libraryLookup("kernel32", Arena.global()).findOrThrow("QueryThreadCycleTime"),
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }

    /**
     * How long a cycle is, by what is counted in a millisecond of doing nothing else. Of several tries it takes one from the upper middle: a try that
     * is interrupted counts too few, and the first ones too many, for what it takes to make the call at all.
     */
    private double calibrate() {
        double[] tries = new double[32];
        for (int i = 0; i < tries.length; i++) {
            long c = count();
            long start = System.nanoTime();
            long now = start;
            while (now - start < 1_000_000) {
                now = System.nanoTime();
            }
            tries[i] = (count() - c) / ((now - start) / 1e6);
        }
        java.util.Arrays.sort(tries);
        return 1 / tries[tries.length * 2 / 3];
    }

    private long count() {
        try {
            int ok = (int) CYCLES.invokeExact(THIS, out);
            return ok == 0 ? 0 : out.get(ValueLayout.JAVA_LONG, 0);
        } catch (Throwable e) {
            throw new IllegalStateException(e);
        }
    }

    /** Milliseconds the thread that made this has run, from some moment on. */
    public double millis() {
        return CYCLES != null ? count() * millisPerCycle : THREADS.getCurrentThreadCpuTime() / 1e6;
    }

    /** Bytes the calling thread has allocated. */
    public long allocated() {
        return THREADS.getCurrentThreadAllocatedBytes();
    }
}
