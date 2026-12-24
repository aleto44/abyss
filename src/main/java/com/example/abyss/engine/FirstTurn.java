package com.example.abyss.engine;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;

/**
 * Puts the thread that draws first in line when every processor is busy. It sleeps until the screen has shown a picture, and on a full computer
 * it otherwise waits up to 30 ms after that for a turn; with a processor to spare this changes nothing.
 * <p>
 * It is set with Windows and not with {@link Thread#setPriority}, because threads start with the priority of the one that starts them, and none of
 * those that this one starts should go first as well. Elsewhere nothing is done: Linux doesn't heed the priorities of a program's threads.
 */
public final class FirstTurn {

    /** Two steps over normal, Windows's highest for a program that isn't special. The threads of Java's compiler run at it too. */
    private static final int HIGHEST = 2;
    /** The calling thread, whichever it is. */
    private static final MemorySegment THIS = MemorySegment.ofAddress(-2);

    private FirstTurn() {
    }

    public static void forThisThread() {
        if (!System.getProperty("os.name").startsWith("Windows")) {
            return;
        }
        try {
            int done = (int) Linker.nativeLinker().downcallHandle(
                    SymbolLookup.libraryLookup("kernel32", Arena.global()).findOrThrow("SetThreadPriority"),
                    FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT)).invokeExact(THIS, HIGHEST);
            if (done == 0) {
                System.err.println("[Abyss] The drawing thread stays at normal priority");
            }
        } catch (Throwable e) {
            throw new IllegalStateException(e);
        }
    }
}
