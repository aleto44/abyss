package com.example.abyss.delve;

import java.util.List;

/**
 * A way from somewhere to somewhere, step by step, each with how it is done.
 *
 * @param whole whether it gets there: else it ends as near as they can come
 */
record Route(List<Step> steps, boolean whole, double seconds) {

    /** How somebody gets from one step to the next. */
    enum Way {
        /** On their feet, up a step or down one. */
        WALK,
        /** Over a gap, at a run. */
        LEAP,
        /** Off an edge, as far down as does them no harm. */
        DROP,
        /** Off an edge however high it is, held up by sacs. */
        FLOAT,
        /** On a membrane, from up here to down there. */
        GLIDE,
        /** On a wall, with nothing but their hands. */
        CLING,
        /** Up onto what they have climbed, or off the wall to the ground. */
        MOUNT, LET_GO,
        /** In water. */
        SWIM,
        /** Along a rope or a ladder that is there: up, or down. */
        ROPE,
        /** Down their own rope, which they hang there, and take along. */
        OWN_ROPE,
        /** Down a coil that they tie there, and leave. */
        TIE,
        /** Up in water that falls up. */
        COLUMN,
        /** Through a wall, as a swarm. */
        SWARM
    }

    /** Where their feet are then, in blocks. {@code wx}, {@code wz}: to the wall they hold on to there, or 0. */
    record Step(Way way, double x, double y, double z, int wx, int wz) {
    }

    Step last() {
        return steps.getLast();
    }

    /** How often a way is taken on it. */
    long times(Way w) {
        return steps.stream().filter(s -> s.way == w).count();
    }
}
