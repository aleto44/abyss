package com.example.abyss.life;

import java.util.Map;

/**
 * What a kind of creature makes of night and of light: when it is up, whether a light draws it, drives it off or only makes it look, and whether its eyes
 * shine back. The one table to add a creature to; what it does about it is in {@link Wild} and {@link Senses}, and the reasons in {@code docs/game/ecology.md}.
 *
 * @param up      when it is about; else it sleeps where it is, or is off to its roost
 * @param light   what a light that shows from where it is does to it
 * @param eyes    what colour its eyes shine back at the edge of a light, or 0 for none
 * @param sees    how much of what it sees by day it still sees in the dark, 0 to 1
 */
record Nature(Up up, Toward light, int eyes, float sees) {

    enum Up {
        DAY, NIGHT, ALWAYS;

        /** Whether it is about at an hour; {@code own} 0 to 1 is how early or late this one is. */
        boolean at(double hour, double own) {
            double wakes = 4.6 + own * 1.1;
            double sleeps = 20.4 + own * 1.2;
            boolean day = hour > wakes && hour < sleeps;
            return this == ALWAYS || day == (this == DAY);
        }
    }

    enum Toward {
        /** It pays no heed to it. */
        NOT,
        /** It stops whatever it does and looks. */
        LOOKS,
        /** It comes to one that lies or hangs there, and stays round it; one that somebody carries it keeps away from as from them. */
        COMES,
        /** It gets out of it. */
        HIDES,
        /** Caught in it, it can't move until somebody is right before it. */
        FREEZES
    }

    private static final Nature PLAIN = new Nature(Up.DAY, Toward.NOT, 0, 0.3f);

    private static final Map<String, Nature> ALL = Map.of(
            "goat", new Nature(Up.DAY, Toward.LOOKS, 0xffe08a, 0.5f),
            "sheep", new Nature(Up.DAY, Toward.LOOKS, 0xbfe8d0, 0.4f),
            "hare", new Nature(Up.NIGHT, Toward.FREEZES, 0xff8f6a, 0.8f),
            "hen", new Nature(Up.DAY, Toward.NOT, 0, 0.05f),
            "dog", new Nature(Up.ALWAYS, Toward.LOOKS, 0xffc266, 0.7f),
            "cat", new Nature(Up.NIGHT, Toward.COMES, 0xa8ff9a, 1),
            "crab", new Nature(Up.NIGHT, Toward.COMES, 0, 0.4f),
            "gull", new Nature(Up.DAY, Toward.NOT, 0, 0.3f),
            "swallow", new Nature(Up.DAY, Toward.NOT, 0, 0.1f),
            "bonedropper", new Nature(Up.DAY, Toward.NOT, 0, 0.3f));

    static Nature of(String name) {
        return ALL.getOrDefault(name, PLAIN);
    }
}
