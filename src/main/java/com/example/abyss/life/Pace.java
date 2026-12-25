package com.example.abyss.life;

/** How fast time goes for something somewhere: some artifacts slow what is near them ({@code art/}). */
public interface Pace {

    Pace EVEN = (who, x, y, z, fast) -> 1;

    /**
     * @param who  who or what it is
     * @param fast how fast that goes, in blocks a second
     * @return 1 for as ever, less for slower
     */
    float at(Object who, double x, double y, double z, double fast);
}
