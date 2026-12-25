package com.example.abyss.life;

import com.example.abyss.item.Kind;

/**
 * One blow as it lands on somebody: what it was, which way it went, and which piece of them it met where. It is the same for a sword, a fist, a thrown stone and an arrow. Whoever is hit makes of it what it does to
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

        /** Whether whoever it hits bleeds. */
        public boolean opens() {
            return this != WEIGHT && this != BLUNT;
        }

        /** Whether it breaks what is under it, and leaves the skin whole. */
        public boolean breaks() {
            return !opens();
        }
    }

    public final Kind with;
    public final Weapon weapon;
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
    /** What it met there, and what that made of it; null before. */
    public Hide met;
    public Hide.Answer answer;
    /** Whether bones broke, somebody was thrown off their feet, and the weapon is stuck in them. */
    public boolean broke;
    public boolean felled;
    public boolean stuck;
    /** Whether they hadn't noticed whoever did it: it goes far deeper. */
    public boolean unseen;
    /** Whether it flew there, and wasn't in anybody's hand any more. */
    public boolean flew;
    /** The thing itself, if it flew there. */
    public com.example.abyss.item.Item thrown;

    public Cut(Kind with, boolean heavy, boolean stab, float force, float[] moves, float[] looks, double x, double y, double z, Touch.Spot spot, Strewn strewn) {
        this.with = with;
        weapon = Weapon.of(with);
        way = weapon.way(stab);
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

    /** It meets something made of that. */
    public Hide.Answer meets(Hide what) {
        met = what;
        answer = what.answer(way, heavy, weapon.heft);
        glanced = answer.bounces();
        return answer;
    }

    /** Whether what flew there stays in it. */
    public boolean stays(Hide in) {
        return thrown != null && in.holds() && way.opens() && !glanced && !severed;
    }

    /** Whether it goes under the skin there. */
    public boolean opens() {
        return way.opens() && !glanced && (met == null || met.opened(answer.trace()));
    }

    /** How bad a limb is after it that was so bad before: 1 for hurt, 2 for no use any more. */
    public int worsens(int had) {
        if (answer.felt() < 0.35f) {
            return had;
        }
        int more = way == Way.BLUNT ? heavy ? 1 : had == 0 && force > 0.5f ? 1 : 0 : (heavy || unseen) && answer.felt() > 0.5f ? 2 : 1;
        int to = Math.min(2, had + more);
        broke = to == 2 && had < 2 && way.breaks();
        return to;
    }

    /** Whether it takes somebody of a weight (1 for a person) off their feet, hit in the legs or anywhere else. */
    public boolean fells(boolean legs, float weight) {
        if (!heavy || flew || answer.felt() < 0.1f && !way.breaks()) {
            return false;
        }
        // A staff or a haft swept under them, a sickle that pulls, or so much weight that nobody stands it.
        float much = weapon == Weapon.SICKLE ? legs ? 1.4f : 0
                : way == Way.BLUNT ? legs ? weapon.grip.both() ? 1.7f : 0.8f : weapon.grip.both() && !stab ? 1.2f : 0.7f
                : way == Way.WEIGHT ? legs ? 1.6f : 1.15f : 0;
        return much * force > weight;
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
        return !stab && force > 0.7f && (way == Way.AXE || weapon == Weapon.SWORD || weapon == Weapon.CLEAVER);
    }

    /**
     * Whether it goes right through a limb.
     *
     * @param had  how bad that already was: 0 for fine
     * @param thin whether it is thin there: the lower end of an arm or a leg
     * @param dead whether nobody pulls it away any more: hacked at long enough everything comes off
     */
    public boolean severs(int had, boolean thin, boolean dead) {
        return hews() && !flew && (heavy || way == Way.AXE ? had > 0 || thin || dead : dead && had > 0);
    }

    /** How hard it is, against a quick one. */
    public float harder() {
        // What is heavy does more from above, where it falls by itself.
        float falls = weapon.lug > 0.3f && !stab && !flew ? 1 - 0.15f * my : 1;
        return (heavy ? 1.9f : 1) * force * falls * (unseen ? weapon.kind == Kind.KNIFE || stab ? 3.2f : 2.4f : 1);
    }
}
