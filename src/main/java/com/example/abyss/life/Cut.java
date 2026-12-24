package com.example.abyss.life;

import com.example.abyss.item.Kind;

/**
 * One blow with a blade as it lands on somebody: what it was, which way it went, and which piece of them it met where. Whoever is hit makes of it what it does to
 * them, and says so: how hard they were to go through, and whether it did.
 */
public final class Cut {

    /** What a weapon does by the way it is made. */
    public enum Way {
        /** It cuts. */ EDGE,
        /** It cuts, with weight behind it. */ AXE,
        /** It goes in. */ POINT,
        /** It goes in, with weight behind it. */ PICK,
        /** It breaks. */ WEIGHT,
        /** It hurts, and that is all. */ BLUNT;

        public static Way of(Kind k) {
            return k == null ? BLUNT : switch (k) {
                case SWORD, KNIFE, SICKLE, CLEAVER, SAW -> EDGE;
                case AXE -> AXE;
                case SPEAR, ARROW -> POINT;
                case PICK, JOINT_PICK, NAIL -> PICK;
                case HAMMER, FLAIL -> WEIGHT;
                default -> BLUNT;
            };
        }

        /** Whether whoever it hits bleeds. */
        public boolean opens() {
            return this != WEIGHT && this != BLUNT;
        }

        /** Whether plates and shells throw it back. */
        public boolean bounces() {
            return this != WEIGHT && this != PICK;
        }

        /** How much of it is felt through plates or a shell. */
        public float through() {
            return switch (this) {
                case EDGE -> 0.12f;
                case AXE -> 0.5f;
                case POINT, BLUNT -> 0.2f;
                case PICK, WEIGHT -> 1;
            };
        }
    }

    public final Kind with;
    public final Way way;
    public final boolean heavy;
    public final boolean stab;
    /** How much is left of it, after what it went through before: 1 for all. */
    public final float force;
    /** The way the blade goes, and the way whoever swings it looks; of length one. */
    public final float mx;
    public final float my;
    public final float mz;
    public final float lx;
    public final float ly;
    public final float lz;
    /** Where it meets them: in the world, and on which piece of the figure as it was made. */
    public final double x;
    public final double y;
    public final double z;
    public final Touch.Spot spot;
    /** What came off and drips. */
    public final Strewn strewn;

    /** Whether plates or a shell threw it back, ringing; whether it was just stopped; whether something came off; and whether it killed. */
    public boolean glanced;
    public boolean stopped;
    public boolean severed;
    public boolean killed;

    public Cut(Kind with, boolean heavy, boolean stab, float force, float[] moves, float[] looks, double x, double y, double z, Touch.Spot spot, Strewn strewn) {
        this.with = with;
        way = Way.of(with);
        this.heavy = heavy;
        this.stab = stab;
        this.force = force;
        mx = moves[0];
        my = moves[1];
        mz = moves[2];
        lx = looks[0];
        ly = looks[1];
        lz = looks[2];
        this.x = x;
        this.y = y;
        this.z = z;
        this.spot = spot;
        this.strewn = strewn;
    }

    /** The way it pushes them: on ahead for a stab, and mostly along with the blade for a cut. Level. */
    public float[] push() {
        float side = stab ? 0 : 0.85f;
        float px = lx * 0.7f + mx * side;
        float pz = lz * 0.7f + mz * side;
        float n = Math.max(1e-3f, (float) Math.hypot(px, pz));
        return new float[]{px / n, pz / n};
    }

    /** Whether it can take something off at all. */
    private boolean hews() {
        return !stab && force > 0.7f && (way == Way.AXE || with == Kind.SWORD || with == Kind.CLEAVER);
    }

    /**
     * Whether it goes right through a limb.
     *
     * @param had  how bad that already was: 0 for fine
     * @param thin whether it is thin there: the lower end of an arm or a leg
     * @param dead whether nobody pulls it away any more: hacked at long enough everything comes off
     */
    public boolean severs(int had, boolean thin, boolean dead) {
        return hews() && (heavy || way == Way.AXE ? had > 0 || thin || dead : dead && had > 0);
    }

    /** How hard it is, against a quick one. */
    public float harder() {
        return (heavy ? 1.9f : 1) * force;
    }
}
