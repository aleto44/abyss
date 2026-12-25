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
        /** It hurts, and that is all. */ BLUNT,
        /** It has no thickness: it goes through whatever is there as if that were air. */ KEEN,
        /** It is light, and burns: through everything as well, and nothing bleeds after it. */ BURN,
        /** It goes in, and finds the joint in what is hard: that is open then. */ JOINT;

        /** Whether nothing stops it, neither what is worn nor what is held up. */
        public boolean through() {
            return this == KEEN || this == BURN;
        }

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
    /** How many times as hard it is as a blow like that would be: for what gathers its blows, or falls from high up. */
    public float more = 1;
    /** Whether teeth took a piece out of them, or took off and swallowed what they closed on; and how big a piece, in blocks to each side. */
    public boolean bitten;
    public float chunk;
    /** Whether they hadn't noticed whoever did it: it goes far deeper. */
    public boolean unseen;
    /** Whether it flew there, and wasn't in anybody's hand any more. */
    public boolean flew;
    /** The thing itself, if it flew there. */
    public com.example.abyss.item.Item thrown;

    public Cut(Kind with, boolean heavy, boolean stab, float force, float[] moves, float[] looks, double x, double y, double z, Touch.Spot spot, Strewn strewn) {
        this(with, Weapon.of(with), heavy, stab, force, moves, looks, x, y, z, spot, strewn);
    }

    /** With one of the weapons a kind can be: what it eats makes some of them bigger. */
    public Cut(Kind with, Weapon weapon, boolean heavy, boolean stab, float force, float[] moves, float[] looks, double x, double y, double z, Touch.Spot spot,
               Strewn strewn) {
        this.with = with;
        this.weapon = weapon;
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

    /** How big a piece teeth take out of something made of that, in blocks to each side; 0 if they don't: small ones don't get through what is hard, and big ones do. */
    public float chunk(Hide in) {
        float much = weapon.bites();
        if (much == 0 || weapon == Weapon.GLUTTON || stab || flew || glanced) { // before its first meals it only leaves the marks of its teeth
            return 0;
        }
        boolean fat = weapon.swallows();
        boolean huge = weapon == Weapon.GLUTTON_HUGE;
        return much * (heavy ? 1 : 0.72f) * switch (in) {
            case FLESH, FUR, FEATHERS -> 1;
            case THICK -> 0.92f;
            case QUILT -> fat ? 0.85f : 0;
            case BOILED, HORN -> fat ? 0.7f : 0;
            case SHELL -> huge ? 0.8f : 0;
            case PLATE -> huge && heavy ? 0.7f : 0;
            case CLOTH -> 0;
        };
    }

    /** Whether what flew there stays in it. */
    public boolean stays(Hide in) {
        return thrown != null && thrown.kind() != Kind.NAIL && in.holds() && way.opens() && !glanced && !severed;
    }

    /** Whether it goes under the skin there. */
    public boolean opens() {
        return way.opens() && way != Way.BURN && !glanced && (met == null || met.opened(answer.trace()));
    }

    /** How bad a limb is after it that was so bad before: 1 for hurt, 2 for no use any more. */
    public int worsens(int had) {
        if (answer.felt() < 0.35f) {
            return had;
        }
        int more = way == Way.BLUNT ? heavy ? 1 : had == 0 && force > 0.5f ? 1 : 0 : (heavy || unseen) && answer.felt() > 0.5f ? 2 : 1;
        int to = way.through() ? 2 : Math.min(2, had + more);
        broke = to == 2 && had < 2 && way.breaks();
        return to;
    }

    /** Whether it takes somebody of a weight (1 for a person) off their feet, hit in the legs or anywhere else. */
    public boolean fells(boolean legs, float weight) {
        if (way.through() || !heavy && more < 2 || flew && more < 1.5f || answer.felt() < 0.1f && !way.breaks()) {
            return false;
        }
        // A staff or a haft swept under them, a sickle that pulls, or so much weight that nobody stands it.
        float much = weapon == Weapon.SICKLE ? legs ? 1.4f : 0
                : way == Way.BLUNT ? legs ? weapon.grip.both() ? 1.7f : 0.8f : weapon.grip.both() && !stab ? 1.2f : 0.7f
                : way == Way.WEIGHT ? legs ? 1.6f : 1.15f : 0;
        return much * force * more > weight;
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
        return !stab && way.through() || !stab && force > 0.7f && (way == Way.AXE || weapon == Weapon.SWORD || weapon == Weapon.CLEAVER);
    }

    /**
     * Whether it goes right through a limb.
     *
     * @param had  how bad that already was: 0 for fine
     * @param thin whether it is thin there: the lower end of an arm or a leg
     * @param dead whether nobody pulls it away any more: hacked at long enough everything comes off
     */
    public boolean severs(int had, boolean thin, boolean dead) {
        return weapon == Weapon.GLUTTON_HUGE && heavy && !stab && !flew || way.through() && !stab && (way == Way.KEEN || heavy || had > 0 || thin || dead) || hews() && !flew && (heavy || way == Way.AXE ? had > 0 || thin || dead : dead && had > 0);
    }

    /** How hard it is, against a quick one. */
    public float harder() {
        // What is heavy does more from above, where it falls by itself.
        float falls = weapon.lug > 0.3f && !stab && !flew ? 1 - 0.15f * my : 1;
        return more * (heavy ? 1.9f : 1) * force * falls * (unseen ? weapon.kind == Kind.KNIFE || stab ? 3.2f : 2.4f : 1);
    }
}
