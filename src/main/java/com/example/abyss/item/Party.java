package com.example.abyss.item;

import java.nio.charset.StandardCharsets;

/**
 * How many people a world is made for ({@code docs/game/artifacts.md}), which says how much there is to find in it. It is chosen when the world is made and
 * never changes: who joins later, and who stops playing, makes no difference to what lies anywhere. For {@link #ALONE} all is as it was before there was a
 * choice, and a world that doesn't say is one of those.
 * <p>
 * Whoever makes a world hands it to {@code AbyssGame.expects}; from then on it is in the save.
 */
public enum Party {
    ALONE("Just me", "one", 1, 1, 2),
    FEW("A few", "two to four", 4, 2, 4),
    MANY("A bunch", "five to eight", 8, 3.5, 8);

    /** To choose it by. */
    public final String label;
    /** How many that is, in words. */
    public final String people;
    /** The most people it is meant for. */
    public final int most;
    /** How many times as many artifacts and small finds there are as for one: fewer than there are people, since they also see more of the abyss. */
    public final double more;
    /** In how many places of the world each legendary artifact lies: one for each of them. */
    public final int gold;

    Party(String label, String people, int most, double more, int gold) {
        this.label = label;
        this.people = people;
        this.most = most;
        this.more = more;
        this.gold = gold;
    }

    /** How many times something is thrown for that is thrown for once when alone. The first throw is always the same one. */
    int throwsFor() {
        return (int) Math.ceil(more);
    }

    /** How much of its chance one of those throws has, from 0 to 1. */
    double share(int nr) {
        return Math.clamp(more - nr, 0, 1);
    }

    /** As it is kept in a save. */
    public byte[] kept() {
        return name().getBytes(StandardCharsets.UTF_8);
    }

    /** What a save says; {@link #ALONE} if it says nothing, or nothing known. */
    public static Party of(byte[] kept) {
        return kept == null ? ALONE : named(new String(kept, StandardCharsets.UTF_8));
    }

    /** The one of a name, in any case; {@link #ALONE} for any other. */
    public static Party named(String name) {
        for (Party p : values()) {
            if (p.name().equalsIgnoreCase(name)) {
                return p;
            }
        }
        return ALONE;
    }
}
