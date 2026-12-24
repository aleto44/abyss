package com.example.abyss.life;

import java.util.Map;
import java.util.Random;

/**
 * When an animal of the island's top calls: now and then for no reason, each in its own time; when it is frightened; and a dog at whoever comes near.
 * Asleep none does.
 */
final class Calls {

    /**
     * How a kind is with its voice.
     *
     * @param from   seconds between two of its calls, at the least and at the most
     * @param scared what it does when something frightens it, or null for nothing
     * @param barks  whether it calls at whoever comes near, a few times over, and not without a reason
     */
    private record Habit(Din.Call call, double from, double to, Din.Call scared, boolean barks) {
    }

    private static final Map<String, Habit> HABITS = Map.of(
            "goat", new Habit(Din.Call.GOAT, 35, 130, Din.Call.GOAT, false),
            "sheep", new Habit(Din.Call.SHEEP, 30, 120, Din.Call.SHEEP, false),
            "hen", new Habit(Din.Call.HEN, 8, 40, Din.Call.HEN_SCARED, false),
            "dog", new Habit(Din.Call.DOG, 120, 420, Din.Call.DOG, true),
            "cat", new Habit(Din.Call.CAT, 90, 300, Din.Call.CAT_SCARED, false),
            "gull", new Habit(Din.Call.GULL, 40, 160, Din.Call.WINGS, false),
            "swallow", new Habit(Din.Call.SWALLOW, 10, 45, null, false),
            "bonedropper", new Habit(Din.Call.BONEDROPPER, 90, 280, null, false));

    /** Whom a dog has barked at it knows until they have been gone so long, in seconds. */
    private static final double KNOWS = 45;
    /** Of those that are frightened together not all cry out, and not all at once. */
    private static final double CRIES = 0.6;

    private final Habit habit;
    private final Random random;
    /** Seconds until it calls next, and how often after that without a rest. */
    private double left;
    private int more;
    private double knows;
    private boolean was;
    /** Until it cries out for fright; less than 0 for not at all. */
    private double cries = -1;

    /** @param dice its own, so that no two call together */
    Calls(String kind, long dice) {
        habit = HABITS.get(kind);
        random = new Random(dice * 0x9E3779B97F4A7C15L);
        left = habit == null ? 0 : random.nextDouble() * habit.to;
    }

    /**
     * Lets time pass.
     *
     * @param scared whether something frightens it right now
     * @param near   whether somebody it doesn't live with is near
     * @return what it calls now, or null
     */
    Din.Call tick(float dt, boolean awake, boolean scared, boolean near) {
        if (habit == null || dt <= 0) {
            return null;
        }
        boolean frightened = scared && !was;
        was = scared;
        knows = Math.max(0, knows - dt);
        if (!awake) {
            cries = -1;
            more = 0;
            return null;
        }
        if (frightened && habit.scared != null && random.nextDouble() < CRIES) {
            cries = random.nextDouble() * 0.6;
        }
        if (cries >= 0) {
            cries -= dt;
            if (cries < 0) {
                cries = -1;
                left = Math.max(left, habit.from * 0.5);
                return habit.scared;
            }
            return null;
        }
        if (habit.barks && near) {
            if (knows <= 0) {
                left = 0.2 + random.nextDouble() * 0.5;
                more = 1 + random.nextInt(4);
            }
            knows = KNOWS;
        }
        left -= dt;
        if (left > 0) {
            return null;
        }
        if (more > 0) {
            more--;
            left = 0.32 + random.nextDouble() * 0.45;
        } else {
            left = habit.from + random.nextDouble() * (habit.to - habit.from);
        }
        return habit.call;
    }
}
