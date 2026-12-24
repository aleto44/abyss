package com.example.abyss.debug;

import java.io.IOException;

/**
 * Another program that keeps so many of the processor's threads busy, to see how the game holds up on a computer that is used for other things too
 * ({@code --busy}). Half of its threads only reckon, the others also go through 16 MB of memory each, as compilers and emulators do. It runs at
 * normal priority in a process of its own, and ends with the game.
 */
public final class BusyComputer {

    private static volatile boolean over;
    /** What was reckoned goes here, or Java would find that nobody needs it. */
    static volatile long sink;

    private BusyComputer() {
    }

    /** Starts it beside this program. */
    public static void beside(int threads) {
        try {
            new ProcessBuilder(ProcessHandle.current().info().command().orElse("java"), "-Xmx512m", "-cp", System.getProperty("java.class.path"),
                    BusyComputer.class.getName(), String.valueOf(threads)).redirectError(ProcessBuilder.Redirect.INHERIT).start();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    public static void main(String[] args) throws InterruptedException {
        ProcessHandle game = ProcessHandle.current().parent().orElseThrow();
        int threads = Integer.parseInt(args[0]);
        for (int i = 0; i < threads; i++) {
            int n = i;
            new Thread(() -> work(n), "busy-" + n).start();
        }
        while (game.isAlive()) {
            Thread.sleep(200);
        }
        over = true;
    }

    private static void work(int n) {
        long[] data = new long[n % 2 == 0 ? 1 << 10 : 1 << 21];
        long x = 88172645463325252L + n;
        while (!over) {
            for (int i = 0; i < 200_000; i++) {
                x ^= x << 13;
                x ^= x >>> 7;
                x ^= x << 17;
                data[(int) (x & (data.length - 1))] += x;
            }
        }
        sink = data[0];
    }
}
