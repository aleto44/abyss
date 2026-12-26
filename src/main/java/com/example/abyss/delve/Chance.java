package com.example.abyss.delve;

import java.util.random.RandomGenerator;

/** Chance that can be saved half way: all there is to it is one number. */
final class Chance implements RandomGenerator {

    long state;

    Chance(long state) {
        this.state = state;
    }

    @Override
    public long nextLong() {
        long z = state += 0x9E3779B97F4A7C15L;
        z = (z ^ z >>> 30) * 0xBF58476D1CE4E5B9L;
        z = (z ^ z >>> 27) * 0x94D049BB133111EBL;
        return z ^ z >>> 31;
    }
}
