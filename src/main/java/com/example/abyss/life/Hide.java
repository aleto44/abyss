package com.example.abyss.life;

import com.example.abyss.life.Cut.Way;

/**
 * What somebody or something is made of where a blow meets it. Everything alive says that of every piece of it ({@code mob/Hurtable}, {@link Folk}), and here is the one
 * table that says what each way of hitting does to each of them. Two things are kept apart: whether the weapon is thrown back, and how much of the blow is felt.
 * A hammer bangs off a plate and still hurts whoever wears it.
 */
public enum Hide {

    /** Skin, with or without cloth over it. */
    FLESH,
    /** A coat of hair or wool. */
    FUR,
    FEATHERS,
    /** A big soft body under a thick skin: weight sinks into it. */
    THICK,
    /** Hard and grown, but alive: horn, a brow, bark. */
    HORN,
    /** What a crab has. It can be cracked open. */
    SHELL,
    /** Iron that is worn. It dents, and never opens. */
    PLATE,
    /** Many layers of cloth, sewn together: soft, and far more of it than one would think. */
    QUILT,
    /** Leather that was boiled and waxed until it is hard as wood. */
    BOILED,
    /** A pack, a bundle, a coat's tail: there is nothing in it to hurt. */
    CLOTH;

    /** Whether what goes through it draws blood: a scratch on hard leather doesn't. */
    boolean opened(Trace t) {
        return this != CLOTH && !(this == BOILED && t == Trace.SCRATCH);
    }

    /** What is to be seen afterwards where the blow went. */
    public enum Trace {NONE, GASH, HOLE, BRUISE, SCRATCH, DENT, SPLIT, PUNCHED, CRACK, OPEN, TEAR}

    /**
     * What becomes of a blow.
     *
     * @param bounces whether the weapon is thrown back
     * @param felt    how much of it is felt under there, 1 for all
     * @param trace   what it leaves
     */
    public record Answer(boolean bounces, float felt, Trace trace) {
    }

    /** Whether it rings, or knocks, when it is hit. */
    public boolean hard() {
        return this == SHELL || this == PLATE || this == BOILED;
    }

    /** Whether there is anything in it that bleeds. */
    public boolean alive() {
        return this != CLOTH && this != PLATE && this != QUILT && this != BOILED;
    }

    /** Whether what flies stays in it. */
    public boolean holds() {
        return !hard();
    }

    /**
     * @param heft how much weight an edge has behind it, 0 to 1
     */
    public Answer answer(Way way, boolean heavy, float heft) {
        if (way.through()) {
            return new Answer(false, 1, switch (this) {
                case PLATE, BOILED -> Trace.SPLIT;
                case SHELL -> Trace.CRACK;
                case QUILT, CLOTH -> Trace.TEAR;
                default -> way == Way.KEEN ? Trace.GASH : Trace.SCRATCH;
            });
        }
        if (way == Way.JOINT) {
            // Where two plates meet there is always a way in, and it opens them there.
            return this == SHELL ? new Answer(false, 1, Trace.OPEN) : this == PLATE || this == BOILED ? new Answer(false, 1, Trace.SPLIT) : answer(Way.PICK, heavy, heft);
        }
        return switch (this) {
            case PLATE -> switch (way) {
                case EDGE -> new Answer(true, 0.12f + 0.38f * heft, Trace.SCRATCH);
                case POINT -> new Answer(true, 0.2f, Trace.SCRATCH);
                case AXE -> heavy ? new Answer(false, 0.55f, Trace.SPLIT) : new Answer(true, 0.4f, Trace.DENT);
                case PICK -> new Answer(false, 1, Trace.PUNCHED);
                case WEIGHT -> new Answer(true, heavy ? 0.92f : 0.75f, Trace.DENT);
                default -> new Answer(true, 0.2f, Trace.NONE);
            };
            case QUILT -> switch (way) {
                case EDGE -> new Answer(false, (heavy ? 0.65f : 0.5f) + 0.15f * heft, Trace.TEAR);
                case AXE -> new Answer(false, heavy ? 0.85f : 0.7f, Trace.TEAR);
                case POINT, PICK -> new Answer(false, 1, Trace.TEAR);
                case WEIGHT -> new Answer(false, heavy ? 0.6f : 0.45f, Trace.NONE);
                default -> new Answer(false, 0.35f, Trace.NONE);
            };
            case BOILED -> switch (way) {
                case EDGE -> new Answer(false, (heavy ? 0.45f : 0.3f) + 0.2f * heft, heavy ? Trace.SPLIT : Trace.SCRATCH);
                case AXE -> new Answer(false, heavy ? 0.75f : 0.55f, Trace.SPLIT);
                case POINT -> heavy ? new Answer(false, 1, Trace.PUNCHED) : new Answer(true, 0.3f, Trace.SCRATCH);
                case PICK -> new Answer(false, 1, Trace.PUNCHED);
                case WEIGHT -> new Answer(false, heavy ? 0.85f : 0.7f, heavy ? Trace.SPLIT : Trace.NONE);
                default -> new Answer(false, 0.45f, Trace.NONE);
            };
            case SHELL -> switch (way) {
                case EDGE -> new Answer(true, 0.06f + 0.32f * heft, Trace.SCRATCH);
                case POINT -> new Answer(true, 0.11f, Trace.SCRATCH);
                case AXE -> heavy ? new Answer(false, 0.6f, Trace.CRACK) : new Answer(true, 0.4f, Trace.SCRATCH);
                case PICK -> new Answer(false, 0.95f, Trace.PUNCHED);
                case WEIGHT -> new Answer(true, heavy ? 1 : 0.8f, Trace.CRACK);
                default -> new Answer(true, 0.06f, Trace.NONE);
            };
            case HORN -> switch (way) {
                case EDGE -> new Answer(false, 0.5f + 0.4f * heft, Trace.SCRATCH);
                case POINT -> new Answer(false, 0.6f, Trace.HOLE);
                case AXE -> new Answer(false, 0.95f, Trace.GASH);
                case PICK -> new Answer(false, 1, Trace.HOLE);
                case WEIGHT -> new Answer(false, 0.9f, Trace.BRUISE);
                default -> new Answer(false, 0.35f, Trace.NONE);
            };
            case THICK -> switch (way) {
                case EDGE -> new Answer(false, 0.85f, Trace.GASH);
                case POINT, PICK -> new Answer(false, 1, Trace.HOLE);
                case AXE -> new Answer(false, 1, Trace.GASH);
                case WEIGHT -> new Answer(false, 0.5f, Trace.BRUISE);
                default -> new Answer(false, 0.2f, Trace.NONE);
            };
            case CLOTH -> new Answer(false, 0.3f, way == Way.EDGE || way == Way.AXE ? Trace.TEAR : way == Way.WEIGHT || way == Way.BLUNT ? Trace.NONE : Trace.TEAR);
            case FLESH, FUR, FEATHERS -> switch (way) {
                case EDGE, AXE -> new Answer(false, 1, Trace.GASH);
                case POINT, PICK -> new Answer(false, 1, Trace.HOLE);
                default -> new Answer(false, 1, this == FLESH ? Trace.BRUISE : Trace.NONE);
            };
        };
    }
}
