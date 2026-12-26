package com.example.abyss.life;

/**
 * How a body holds itself off the ground: jumping and falling, flying, gliding, swimming, on a rope, on a wall and under a branch. Each is a function of
 * how it moves, with nothing remembered; {@link Motion} knows that and goes from one to another.
 */
final class Moves {

    private Moves() {
    }

    /**
     * Up from the ground and down again.
     *
     * @param up    blocks a second upwards
     * @param ahead the same, the way they face
     * @param lead  1 if they jumped off their right foot, so that the left knee goes ahead; else -1
     */
    static void air(Pose p, float up, float ahead, int lead, float t) {
        float stride = Pose.ramp(Math.abs(ahead), 1, 6);
        float off = Pose.ramp(up, 4.5f, 9);
        // Nobody jumps that fast: a wind carries them, and it comes at them from below as it does in a fall.
        float blown = Pose.ramp(up, 13, 24);
        off *= 1 - blown;
        float rises = Pose.ramp(up, 0, 5) * (1 - blown);
        float falls = Math.max(Pose.ramp(-up, 1, 9), blown);
        float far = Math.max(Pose.ramp(-up, 14, 26), blown);
        float[] before = lead > 0 ? p.footL : p.footR;
        float[] behind = lead > 0 ? p.footR : p.footL;
        // The one knee goes up ahead and the leg that pushed off trails; at the top both are drawn in; then they reach for the ground.
        float by = Pose.mix(Pose.mix(9, 13, stride), Pose.mix(7, 13, stride), rises);
        float bz = Pose.mix(Pose.mix(5, 9, stride), Pose.mix(4, 9, stride), rises);
        float hy = Pose.mix(Pose.mix(8, 11, stride), Pose.mix(3.5f, 6, stride), rises);
        float hz = Pose.mix(Pose.mix(-4, -10, stride), Pose.mix(-3, -11, stride), rises);
        by = Pose.mix(by, 4, off * (1 - stride));
        hy = Pose.mix(hy, 0.5f, off);
        hz = Pose.mix(hz, Pose.mix(-2, -10, stride), off);
        by = Pose.mix(by, 3.4f, falls);
        bz = Pose.mix(bz, Pose.mix(3, 7, stride), falls);
        hy = Pose.mix(hy, 5, falls);
        hz = Pose.mix(hz, Pose.mix(-2, -5, stride), falls);
        // On a long way down they feel for something with their feet.
        float kick = far * Pose.sin(t * 3.1);
        Pose.set(before, lead * 3.6f, by + 1.5f * far + 2 * kick, bz - 5 * kick);
        Pose.set(behind, lead * -3.6f, hy + 1.5f * far - 2 * kick, hz + 5 * kick);
        float hang = 1 - 0.55f * falls;
        p.freeL = p.freeR = hang;
        p.toeL = p.toeR = 0.35f * hang - 0.05f;
        p.kneeL = p.kneeR = 0.15f + 0.2f * falls;

        // The arms are thrown up, float, and come out to the sides to steady them.
        float wave = 0.6f * Pose.sin(t * 5) + far * 4 * Pose.sin(t * 4.3);
        for (int k = 1; k >= -1; k -= 2) {
            boolean same = k == lead;
            float hx = Pose.mix(same ? 10.5f : 9.5f, 14.5f, 1 - rises);
            float y = Pose.mix(same ? 31 : 41, 36, 1 - rises);
            float z = Pose.mix(same ? -4 : 9, 3, 1 - rises);
            hx = Pose.mix(hx, 17.5f - 0.5f * far, falls);
            y = Pose.mix(y, 43 + 4 * far, falls) + k * wave * falls;
            z = Pose.mix(z, 1.5f, falls);
            Pose.set(k > 0 ? p.left : p.right, k * hx, y, z);
        }
        p.elbowL = p.elbowR = 0.25f + 0.55f * falls;
        p.twist = 0.12f * lead * rises * (0.4f + 0.6f * stride);
        p.look = -p.twist;
        p.bend = 0.03f + 0.09f * stride - 0.07f * off + 0.14f * falls + 0.12f * far;
        p.hipPitch = 0.05f * (1 - rises) + 0.1f * falls;
        p.nod = -0.12f * rises + 0.16f * falls;
        p.hem = -0.12f * falls - 0.1f * far + 0.06f * rises;
        p.pack = 0.8f * falls + 0.8f * far - 0.5f * off;
    }

    /**
     * Falling free, on their belly on the air, as whoever jumps out of an aeroplane does: it comes at them from below and bends all of them back that is loose. Their arms are
     * out to the sides, blown up behind them, their back is hollow, their knees are bent and their shins stand in it. It never lets go of them: they shiver in it all over.
     * They get into it from the top down: the arms go out and catch the air, that tips them over, and the legs come up last. Out of it the same way back.
     *
     * @param in     how far they are in it, 0 to 1
     * @param steers how far they lean to their left, -1 to 1, to stay where they are
     * @param fast   how hard the air comes, 0 to 1
     */
    static void free(Pose p, float in, float steers, float fast, float t) {
        float arms = Pose.ease(Pose.ramp(in, 0, 0.55f));
        float legs = Pose.ease(Pose.ramp(in, 0.3f, 1));
        for (int k = 1; k >= -1; k -= 2) {
            float[] hand = k > 0 ? p.left : p.right;
            float[] foot = k > 0 ? p.footL : p.footR;
            float buffets = (0.25f + 0.45f * fast) * (0.6f * Pose.sin(t * 21 + k) + 0.4f * Pose.sin(t * 33.7 + 2 * k));
            // The arm on the side they lean to gives, the other one is pressed down.
            float gives = k * steers;
            hand[0] = Pose.mix(hand[0], k * (20.6f - 0.8f * fast), arms);
            hand[1] = Pose.mix(hand[1], 47.5f + 1.5f * gives + 0.4f * buffets, arms);
            hand[2] = Pose.mix(hand[2], -3.2f - 3 * fast - 2.4f * gives + buffets, arms);
            foot[0] = Pose.mix(foot[0], k * 7.2f, legs);
            foot[1] = Pose.mix(foot[1], 10 + 2 * fast + 1.4f * gives + 0.5f * buffets, legs);
            foot[2] = Pose.mix(foot[2], -12.5f - 2.5f * fast - 1.2f * gives + 0.8f * buffets, legs);
        }
        p.elbowL = Pose.mix(p.elbowL, 0.75f, arms);
        p.elbowR = Pose.mix(p.elbowR, 0.75f, arms);
        p.freeL = p.freeR = Pose.mix(p.freeL, 1, legs);
        p.toeL = p.toeR = Pose.mix(p.toeL, 0.75f, legs);
        p.kneeL = p.kneeR = Pose.mix(p.kneeL, 0.25f, legs);
        p.bend = Pose.mix(p.bend, -0.24f - 0.08f * fast, arms);
        p.hipPitch = Pose.mix(p.hipPitch, 0, legs);
        p.twist = Pose.mix(p.twist, 0.06f * steers, arms);
        p.lean = Pose.mix(p.lean, 0, arms);
        // They look where they are going, and a little ahead.
        p.nod = Pose.mix(p.nod, -0.62f, arms);
        p.hem = Pose.mix(p.hem, -0.2f - 0.12f * fast + 0.05f * Pose.sin(t * 19), arms);
        p.hemSide = Pose.mix(p.hemSide, 0.04f * Pose.sin(t * 14.3), arms);
        p.pack = Pose.mix(p.pack, 0.5f + 0.25f * Pose.sin(t * 17), arms);
    }

    /**
     * Hurled up by something that has them by the body: folded over, back first, with their arms, legs, head and coat streaming down after them and whipping about. The
     * other way round from {@link #free}, for the air comes from the other side.
     *
     * @param in   how far they are in it, 0 to 1
     * @param fast how hard the air comes, 0 to 1
     */
    static void hurled(Pose p, float in, float fast, float t) {
        for (int k = 1; k >= -1; k -= 2) {
            float[] hand = k > 0 ? p.left : p.right;
            float[] foot = k > 0 ? p.footL : p.footR;
            // Slack limbs whip in the stream, the harder it is the smaller and quicker; no two of them together.
            float whips = Pose.mix(3.4f, 1.5f, fast);
            double w = t * Pose.mix(7, 12, fast);
            hand[0] = Pose.mix(hand[0], k * (9.5f - 2.5f * fast) + whips * Pose.sin(w + 1.9 * k), in);
            hand[1] = Pose.mix(hand[1], 43 + 1.3f * whips * Pose.sin(w * 0.83 + 2.4 * k), in);
            hand[2] = Pose.mix(hand[2], 18.5f + 1.5f * fast, in);
            foot[0] = Pose.mix(foot[0], k * (4.6f - fast) + 0.8f * whips * Pose.sin(w * 0.71 + 1.3 * k), in);
            foot[1] = Pose.mix(foot[1], 9 + 2 * k + 1.7f * whips * Pose.sin(w * 0.6 + 2.8 * k), in);
            foot[2] = Pose.mix(foot[2], 14.5f + 3.5f * fast - 1.5f * k, in);
        }
        p.elbowL = Pose.mix(p.elbowL, 0.3f, in);
        p.elbowR = Pose.mix(p.elbowR, 0.3f, in);
        p.freeL = p.freeR = Pose.mix(p.freeL, 1, in);
        p.toeL = p.toeR = Pose.mix(p.toeL, 0.8f, in);
        p.kneeL = p.kneeR = Pose.mix(p.kneeL, 0.2f, in);
        p.bend = Pose.mix(p.bend, 0.5f + 0.16f * fast + 0.05f * Pose.sin(t * 5), in);
        p.hipPitch = Pose.mix(p.hipPitch, 0, in);
        p.twist = Pose.mix(p.twist, 0.12f * Pose.sin(t * 2.6), in);
        p.lean = Pose.mix(p.lean, 0, in);
        p.nod = Pose.mix(p.nod, 0.5f + 0.08f * Pose.sin(t * 6.1), in);
        p.hem = Pose.mix(p.hem, 0.3f + 0.12f * fast + 0.06f * Pose.sin(t * 16), in);
        p.hemSide = Pose.mix(p.hemSide, 0.05f * Pose.sin(t * 13.1), in);
        p.pack = Pose.mix(p.pack, -0.2f + 0.15f * Pose.sin(t * 15), in);
    }

    /**
     * What it takes somebody to stay upright in the air for long, on top of {@link #air}: never quite straight, and always at it. Their arms are out to the sides and firm,
     * and whichever way they go over, that side's goes down and the other one up; their legs tread a little; and their head stays where it was.
     *
     * @param much  how far they are at it, 0 to 1
     * @param w     how far they have come with it, in radians
     * @param ahead how far they are over forwards just now, and {@code right} to their right, about -1 to 1
     */
    static void balance(Pose p, float much, float w, float ahead, float right) {
        for (int k = 1; k >= -1; k -= 2) {
            float[] hand = k > 0 ? p.left : p.right;
            hand[0] = Pose.mix(hand[0], k * 19.5f, much);
            hand[1] = Pose.mix(hand[1], 43 + k * 5.5f * right, much);
            hand[2] = Pose.mix(hand[2], -0.5f - 4 * ahead + 0.8f * Pose.sin(w * 0.8 + k), much);
            float[] foot = k > 0 ? p.footL : p.footR;
            double b = w * 0.5 + (k > 0 ? 0 : Math.PI);
            foot[0] = Pose.mix(foot[0], k * 5 - 2 * right, much);
            foot[1] = Pose.mix(foot[1], 5 + 1.4f * Pose.sin(b), much);
            foot[2] = Pose.mix(foot[2], 2.6f * Pose.cos(b) - 2 * ahead, much);
        }
        p.bend -= much * 0.12f * ahead;
        p.lean += much * 0.14f * right;
        p.hipRoll -= much * 0.07f * right;
        p.nod -= much * 0.09f * ahead;
        p.elbowL = Pose.mix(p.elbowL, 0.75f, much);
        p.elbowR = Pose.mix(p.elbowR, 0.75f, much);
    }

    /**
     * Flying: upright and at ease while they hang there, and the faster the more stretched out along the way they go.
     *
     * @param stretched 0 for hanging there, 1 for as fast as they can
     * @param tip       how far over they are, for the head and arms: 0 upright, a quarter turn level
     * @param both      how far the second arm is ahead too
     * @param brakes    how hard they stop, 0 to 1
     * @param sinks     how far they go down feet first, 0 to 1; and {@code backs}: how far backwards
     * @param arm       which arm goes ahead: 1 for the left one, -1 for the right
     */
    static void fly(Pose p, float stretched, float tip, float both, float brakes, float sinks, float backs, int arm, float t) {
        float still = 1 - stretched;
        float a = Pose.sin(t * 0.9);
        float b = Pose.sin(t * 1.37 + 1);
        // One knee a little drawn up while they hang; then both legs out behind, one lower than the other, moving a little in the wind.
        float flutter = stretched * Pose.sin(t * 7.3) * 0.35f;
        float[] low = arm > 0 ? p.footL : p.footR;
        float[] bent = arm > 0 ? p.footR : p.footL;
        Pose.set(low, arm * Pose.mix(2.9f, 2.2f, stretched), Pose.mix(1.6f + 0.5f * a, 1.6f + flutter, stretched), Pose.mix(0.4f + 0.7f * b, -1.6f - flutter, stretched));
        Pose.set(bent, arm * -Pose.mix(3.4f, 2.4f, stretched), Pose.mix(5.6f + 0.6f * b, 4 - flutter, stretched), Pose.mix(-3.2f + 0.7f * a, -5 + flutter, stretched));
        p.freeL = p.freeR = 1;
        p.toeL = p.toeR = Pose.mix(0.5f, 0.85f, stretched);
        p.kneeL = p.kneeR = 0.2f * still;
        // The arms hang a little out and drift; then the one goes ahead with its fist, the other lies back along the hip.
        for (int k = 1; k >= -1; k -= 2) {
            float[] h = k > 0 ? p.left : p.right;
            Pose.set(h, k * (12.6f + 0.7f * (k > 0 ? a : b)), 29.5f + 0.8f * b * k, 2.6f + 0.9f * a * k);
            float ahead = k == arm ? 1 : both;
            float hx = Pose.mix(9.8f, 5.6f, ahead);
            // On its way up it swings out round the shoulder.
            float round = 4 * (ahead * (1 - ahead) * stretched + ahead * ahead * stretched * (1 - stretched));
            Pose.toward(h, k * hx, Pose.mix(26.6f, 59.2f, ahead), Pose.mix(-2.4f, 2.4f, ahead) + 0.3f * flutter, stretched);
            h[0] += k * 6 * round;
            h[2] += 9 * round;
        }
        p.elbowL = p.elbowR = 0.35f + 0.25f * stretched;
        p.twist = -arm * 0.2f * stretched * (1 - both);
        p.hipTurn = arm * 0.05f * stretched * (1 - both);
        p.bend = Pose.mix(0.04f + 0.02f * a, -0.16f, stretched);
        p.lean = 0.03f * b * still - arm * 0.05f * stretched * (1 - both);
        p.hipRoll = -0.02f * a * still;
        p.rise = still * 1.4f * Pose.sin(t * 1.15);
        // They look ahead of them, not at the ground they lie over.
        p.nod = -Math.min(1.15f, tip * 0.8f);
        p.look = -p.twist * 0.8f;
        p.hem = 0.06f * still * a + stretched * (0.05f + 0.045f * Pose.sin(t * 11) + 0.03f * Pose.sin(t * 17.3));
        p.hemSide = stretched * 0.03f * Pose.sin(t * 8.1);

        if (brakes > 0) {
            // Chest up, legs swung ahead under them, arms out against the air.
            Pose.toward(p.footL, 4, 4, 8.5f, brakes);
            Pose.toward(p.footR, -4, 7, 4.5f, brakes);
            Pose.toward(p.left, 17, 40, 5.5f, brakes);
            Pose.toward(p.right, -17, 40, 5.5f, brakes);
            p.elbowL += (0.8f - p.elbowL) * brakes;
            p.elbowR += (0.8f - p.elbowR) * brakes;
            p.bend += 0.22f * brakes;
            p.nod += 0.1f * brakes;
            p.hem -= 0.3f * brakes;
        }
        if (sinks > 0) {
            // Down feet first: knees soft, arms up and out.
            Pose.toward(p.footL, 3.6f, 4.2f, 2.6f, sinks);
            Pose.toward(p.footR, -3.6f, 7, -1.5f, sinks);
            Pose.toward(p.left, 15.5f, 39 + a, 2, sinks);
            Pose.toward(p.right, -15.5f, 39 - a, 2, sinks);
            p.elbowL += (0.7f - p.elbowL) * sinks;
            p.elbowR += (0.7f - p.elbowR) * sinks;
            p.nod += 0.22f * sinks;
            p.hem -= 0.1f * sinks;
        }
        if (backs > 0) {
            // Backwards: leaning back into it, legs hanging ahead, the hands before them.
            Pose.toward(p.footL, 3, 3.4f, 8, backs);
            Pose.toward(p.footR, -3.3f, 5.5f, 5, backs);
            Pose.toward(p.left, 11.5f, 33, 8.5f, backs);
            Pose.toward(p.right, -11.5f, 33, 8.5f, backs);
            p.bend += 0.16f * backs;
            p.nod += 0.15f * backs;
        }
    }

    /** Gliding on outspread arms, lying on the air. {@code fast} is how steeply they go down, 0 to 1. */
    static void glide(Pose p, float tip, float fast, float t) {
        float flap = 0.5f * Pose.sin(t * 5) + 0.3f * Pose.sin(t * 8.7 + 1);
        float back = 7 * fast;
        Pose.set(p.left, 23.5f - 2.5f * fast, 44.5f + flap - back * 0.8f, 0.6f - 0.4f * back);
        Pose.set(p.right, -23.5f + 2.5f * fast, 44.5f - flap * 0.7f - back * 0.8f, 0.6f - 0.4f * back);
        p.elbowL = p.elbowR = 0.7f;
        Pose.set(p.footL, 6.2f - 2 * fast, 3 + 0.4f * flap, -3 - 0.5f * flap);
        Pose.set(p.footR, -6.2f + 2 * fast, 3.6f - 0.4f * flap, -4 + 0.5f * flap);
        p.freeL = p.freeR = 1;
        p.toeL = p.toeR = 0.8f;
        p.bend = -0.1f + 0.01f * flap;
        p.nod = -Math.min(1.1f, tip * 0.78f);
        p.hem = 0.05f + 0.035f * Pose.sin(t * 9);
        p.hemSide = 0.03f * Pose.sin(t * 6.3);
    }

    /**
     * In the water. Hanging there they tread it; on their way they lie in it and swim with long strokes, and fast they crawl.
     *
     * @param goes  0 for staying where they are, 1 for on their way
     * @param crawl how far they crawl, 0 to 1
     * @param phase where in the stroke they are, in radians
     */
    static void swim(Pose p, float goes, float crawl, float tip, float phase, float t) {
        // Treading: the hands go to and fro before the chest, the legs round, one after the other.
        double a = t * 2.3;
        for (int k = 1; k >= -1; k -= 2) {
            Pose.set(k > 0 ? p.left : p.right, k * (12 + 4 * Pose.sin(a)), 37 + 1.6f * Pose.sin(2 * a + k), 9.5f - 2 * Pose.sin(a));
            double b = a * 1.25 + (k > 0 ? 0 : Math.PI);
            Pose.set(k > 0 ? p.footL : p.footR, k * (4.6f + 1.4f * Pose.sin(b)), 5.5f + 2.6f * Pose.cos(b), 2 + 3.4f * Pose.sin(b));
        }
        float bend = 0.1f;
        float twist = 0;
        float roll = 0;
        if (goes > 0) {
            // A stroke: the arms part and draw back, the knees are drawn up; then both shoot out and they glide on it.
            float u = phase / (2 * (float) Math.PI);
            u -= (float) Math.floor(u);
            float pull = u < 0.38f ? Pose.ease(u / 0.38f) : 1 - Pose.ease((u - 0.38f) / 0.24f);
            float wide = u < 0.38f ? Pose.sin(Math.PI * u / 0.38) : 0;
            float draw = u < 0.22f ? 0 : u < 0.5f ? Pose.ease((u - 0.22f) / 0.28f) : 1 - Pose.ease((u - 0.5f) / 0.18f);
            float kick = u > 0.5f && u < 0.78f ? Pose.sin(Math.PI * (u - 0.5) / 0.28) : 0;
            for (int k = 1; k >= -1; k -= 2) {
                // And the crawl: one arm over and into the water ahead, then down and back under them, while the other comes over.
                double c = phase + (k > 0 ? 0 : Math.PI);
                float over = Pose.sin(c);
                float to = Pose.cos(c);
                float cx = 8.2f + 9 * Math.max(0, -over);
                float cy = 44 + 15 * to;
                float cz = 3 + (over > 0 ? 12.5f * over : 8 * over);
                float hx = Pose.mix(3 + 12 * wide + 3.5f * pull, cx, crawl);
                float hy = Pose.mix(59 - 20 * pull, cy, crawl);
                float hz = Pose.mix(4 + 6 * pull, cz, crawl);
                Pose.toward(k > 0 ? p.left : p.right, k * hx, hy, hz, goes);
                float beat = Pose.sin(phase * 3 + (k > 0 ? 0 : Math.PI));
                float fx = Pose.mix(2.6f + 4 * draw + 7 * kick, 2.6f, crawl);
                float fy = Pose.mix(2.6f + 10.5f * draw, 3.2f, crawl);
                float fz = Pose.mix(-2 - 3 * draw, -2 + 3.4f * beat, crawl);
                Pose.toward(k > 0 ? p.footL : p.footR, k * fx, fy, fz, goes);
            }
            p.kneeL = p.kneeR = 0.75f * draw * goes * (1 - crawl);
            twist = -0.32f * Pose.sin(phase) * crawl;
            roll = 0.3f * Pose.cos(phase) * crawl;
            bend = Pose.mix(bend, Pose.mix(-0.12f - 0.12f * pull, -0.04f, crawl), goes);
        }
        p.elbowL = p.elbowR = 0.55f;
        p.freeL = p.freeR = 1;
        p.toeL = p.toeR = Pose.mix(0.25f, 0.75f, goes);
        p.bend = bend;
        p.twist = twist * goes;
        p.bank += roll * goes;
        p.look = -twist * 0.8f * goes;
        p.nod = -Math.min(1.1f, tip * 0.75f);
        p.rise = 0.7f * Pose.sin(t * 1.5) * (1 - goes);
        p.hem = 0.08f * Pose.sin(t * 2.1) + 0.05f * goes;
        p.pack = 0.5f;
    }

    /**
     * Over the shoulder and up again, tucked in. Only how they hold themselves: {@link Actor} turns them over.
     *
     * @param through  0 to 1
     * @param stumbles down onto their hands instead, and up from there
     */
    static void roll(Pose p, float through, boolean stumbles) {
        float down = Pose.ramp(through, 0, 0.16f) * (1 - Pose.ramp(through, 0.72f, 1));
        if (stumbles) {
            float reel = Pose.sin(through * 9) * down;
            p.drop = 15 * down;
            p.bend = 0.95f * down;
            p.nod = -0.35f * down;
            p.lean = 0.16f * reel;
            p.swayZ = 3 * down;
            Pose.set(p.left, 8, 38 - 5 * down, 4 + 15 * down);
            Pose.set(p.right, -8, 38 - 7 * down, 4 + 13 * down);
            Pose.set(p.footL, 3.6f, 3, 2 + 5 * reel);
            Pose.set(p.footR, -3.6f, 3, -5 * down - 5 * reel);
            return;
        }
        p.drop = 14 * down;
        p.bend = 1.35f * down;
        p.nod = 0.75f * down;
        p.lean = 0.12f * down;
        // The hands go to the ground before them, then round their shins.
        Pose.set(p.left, 6 + 2 * down, 32, 6 + 9 * down);
        Pose.set(p.right, -6 - 2 * down, 32, 6 + 9 * down);
        Pose.set(p.footL, 3, 3 + 4 * down, 5 * down);
        Pose.set(p.footR, -3, 3 + 4 * down, 3 * down);
        p.freeL = p.freeR = down;
        p.toeL = p.toeR = 0.4f * down;
        p.kneeL = p.kneeR = 0.25f * down;
        p.hem = 0.3f * down;
        p.pack = -0.5f * down;
    }

    /** How far apart the holds are that a hand takes on a rope, and on a wall, in blocks; and how much of the time it has hold of one. */
    static final float ROPE = 1.65f;
    static final float WALL = 1f;
    private static final float HOLDS = 0.6f;

    /**
     * Hand over hand on a rope or a ladder before them.
     *
     * @param phase where in it they are, in radians: a whole turn for each {@link #ROPE}
     * @param goes  0 for hanging there, 1 for on their way up or down
     * @param slides how far they let it run through their hands, 0 to 1
     */
    static void rope(Pose p, float phase, float goes, float slides, float cycle, float t) {
        float c = phase / (2 * (float) Math.PI);
        float sag = 0.35f * Pose.sin(t * 1.3);
        float go = goes * (1 - slides);
        p.grip = 1;
        for (int k = 1; k >= -1; k -= 2) {
            float at = hold(c + (k > 0 ? 0 : 0.5f));
            float off = open(c + (k > 0 ? 0 : 0.5f));
            float travel = Math.min(29, HOLDS * cycle);
            float[] h = k > 0 ? p.left : p.right;
            // Hanging, the one hand is over the other.
            Pose.set(h, k * 0.9f, (k > 0 ? 53.5f : 48.5f) + sag, 8);
            Pose.toward(h, k * (0.9f + 1.8f * off), 45 + travel * at, 8 + 1.5f * off, go);
            Pose.toward(h, k * 0.9f, (k > 0 ? 54 : 47) + 0.4f * Pose.sin(t * 23 + k), 8, slides);
            // The feet have it between them; the knees go up with the hand on the other side.
            float up = hold(c + (k > 0 ? 0.5f : 0));
            float[] f = k > 0 ? p.footL : p.footR;
            Pose.set(f, k * 1.5f, (k > 0 ? 5.4f : 7.6f) + sag, k > 0 ? 6 : 4.4f);
            Pose.toward(f, k * 2.1f, 9 + 13 * up, 6 + 1.2f * open(c + (k > 0 ? 0.5f : 0)), go);
        }
        float pull = Pose.sin(phase) * go;
        p.kneeL = p.kneeR = 0.5f - 0.1f * go;
        p.elbowL = p.elbowR = 0.6f;
        p.toeL = p.toeR = 0.35f;
        p.freeL = p.freeR = 0.35f;
        p.hipRoll = 0.08f * pull;
        p.hipTurn = 0.1f * pull;
        p.lean = -0.13f * pull;
        p.twist = -0.22f * pull;
        p.swayX = 0.6f * pull + 0.5f * Pose.sin(t * 0.9) * (1 - go);
        p.drop = 0.8f + 0.9f * Pose.cos(2 * phase) * go + 0.8f * (1 - go);
        p.bend = 0.1f + 0.05f * go;
        p.nod = -0.24f * goes - 0.05f + 0.5f * slides;
        p.look = 0.15f * pull;
        p.hem = -0.05f;
        p.ahead = -6.5f;
    }

    /**
     * Up over an edge from what they climbed: one hand after the other onto it, up until they can press down on it, a foot onto it, and to their feet.
     *
     * @param u     how far through it they are, 0 to 1
     * @param up    how high the edge is over their feet, and how far {@code ahead} of their middle
     * @param holds how far before their middle what they climbed is
     */
    static void over(Pose p, float u, float up, float ahead, float holds) {
        float pull = Pose.ramp(u, 0.12f, 0.44f);
        float press = Pose.ramp(u, 0.4f, 0.62f);
        float stands = Pose.ramp(u, 0.72f, 1);
        float bent = press * (1 - stands);
        p.grip = 1 - Pose.ramp(u, 0.72f, 0.8f);
        for (int k = 1; k >= -1; k -= 2) {
            float[] h = k > 0 ? p.left : p.right;
            // From the rope to the edge, in an arc; then they stay where they are while the rest goes up past them.
            float to = Pose.ramp(u, k > 0 ? 0 : 0.09f, k > 0 ? 0.1f : 0.19f);
            float arc = Pose.sin(to * Math.PI);
            Pose.set(h, k * 0.9f, k > 0 ? 53 : 49, holds);
            Pose.toward(h, k * 7.5f, up + 1.2f, ahead + 2.6f, to);
            h[1] += 3 * arc;
            h[2] -= 1.5f * arc;
            Pose.toward(h, k * 8.4f, 28.5f, 2.5f, stands);
        }
        // Their feet walk up the wall below them; then the left one comes over the edge, and the other after it.
        float walks = Pose.sin(pull * 2 * Math.PI);
        float wall = ahead - 4.2f;
        float knee = Pose.ramp(u, 0.5f, 0.66f);
        float after = Pose.ramp(u, 0.7f, 0.9f);
        Pose.set(p.footL, 3.4f, 8 + 5 * walks, wall);
        Pose.set(p.footR, -3.4f, 8 - 5 * walks + 3 * press, wall);
        Pose.toward(p.footL, 4.4f, up + 3, ahead + 9.5f, knee);
        p.footL[1] += 5 * Pose.sin(knee * Math.PI);
        p.footL[2] -= 3 * Pose.sin(knee * Math.PI);
        Pose.toward(p.footR, -4.2f, up + 3, ahead + 12, after);
        p.footR[1] += 6 * Pose.sin(after * Math.PI);
        p.toeL = 0.1f - 0.5f * (1 - knee) * (1 - press);
        p.toeR = (-0.4f + 1.2f * press) * (1 - after);
        p.kneeL = 0.35f * (1 - stands);
        p.kneeR = 0.45f * (1 - stands);
        p.elbowL = p.elbowR = 0.5f + 0.4f * bent;
        p.bend = 0.08f + 0.2f * pull * (1 - stands) + 0.72f * bent;
        p.hipPitch = 0.3f * bent;
        p.nod = -0.35f * (1 - press) * (1 - 0.5f * pull) - 0.35f * bent;
        p.lean = 0.1f * Pose.sin(knee * Math.PI);
        p.twist = -0.12f * Pose.sin(pull * Math.PI);
        p.drop = 1 + 2.5f * bent;
        p.ahead = (holds - 8) * (1 - pull) + 5 * bent;
        // The ground has their feet and hands, not they: whatever they lean in goes off that.
        for (float[] f : new float[][]{p.footL, p.footR}) {
            f[2] -= p.ahead;
        }
        float held = 1 - stands;
        p.left[2] -= p.ahead * held;
        p.right[2] -= p.ahead * held;
        p.hem = 0.05f - 0.12f * bent;
    }

    /** On a wall: a hand and the foot on the other side at a time, the way they go; {@code dx} to their left and {@code dy} up, together of length 1. */
    static void wall(Pose p, float phase, float goes, float dx, float dy, float cycle, float t) {
        float c = phase / (2 * (float) Math.PI);
        float breath = 0.3f * Pose.sin(t * 1.7);
        p.grip = 1;
        float travel = HOLDS * cycle * goes;
        for (int k = 1; k >= -1; k -= 2) {
            float hand = hold(c + (k > 0 ? 0 : 0.5f)) * travel;
            float foot = hold(c + (k > 0 ? 0.5f : 0)) * travel;
            float off = open(c + (k > 0 ? 0 : 0.5f)) * goes;
            float lifts = open(c + (k > 0 ? 0.5f : 0)) * goes;
            // At rest one hand is higher than the other, and one knee.
            Pose.set(k > 0 ? p.left : p.right, k * 9.4f + dx * hand, 47.5f + k * 2.2f * (1 - goes) + dy * hand, 8.4f - 3 * off);
            Pose.set(k > 0 ? p.footL : p.footR, k * 5.6f + dx * foot * 0.8f, 9 - k * 2.6f * (1 - goes) + dy * foot * 0.8f, 4.6f - 2.6f * lifts);
        }
        float pull = Pose.sin(phase) * goes;
        p.kneeL = p.kneeR = 0.85f;
        p.elbowL = p.elbowR = 0.75f;
        p.toeL = p.toeR = -0.15f;
        p.hipRoll = 0.09f * pull;
        p.hipTurn = -0.05f * pull;
        p.lean = -0.16f * pull;
        p.twist = -0.1f * pull;
        p.swayX = 1.4f * pull + 1.2f * dx * goes;
        p.swayZ = -0.6f + 0.4f * breath;
        p.drop = 2.6f + 0.6f * Pose.cos(2 * phase) * goes + breath;
        p.bend = 0.04f;
        p.nod = -0.12f - 0.25f * Math.max(0, dy) * goes + 0.3f * Math.max(0, -dy) * goes;
        p.look = 0.5f * dx * goes + 0.12f * pull;
    }

    /** Hanging by the hands from something overhead. */
    static void hang(Pose p, float phase, float goes, float cycle, float t) {
        float c = phase / (2 * (float) Math.PI);
        float swing = Pose.sin(goes > 0 ? phase * goes + t * 1.6 * (1 - goes) : t * 1.6);
        p.grip = 1;
        for (int k = 1; k >= -1; k -= 2) {
            float at = hold(c + (k > 0 ? 0 : 0.5f)) * Math.min(20, HOLDS * cycle) * goes;
            float off = open(c + (k > 0 ? 0 : 0.5f)) * goes;
            Pose.set(k > 0 ? p.left : p.right, k * 7.5f, 59.6f - 2.5f * off, 1 + at);
            Pose.set(k > 0 ? p.footL : p.footR, k * 3.1f, 1.6f + (k > 0 ? 1.6f : 0), -1 - 2.2f * swing + (k > 0 ? -2 : 0));
        }
        p.freeL = p.freeR = 1;
        p.toeL = p.toeR = 0.5f;
        p.elbowL = p.elbowR = 0.6f;
        p.hipPitch = 0.06f * swing;
        p.hipRoll = 0.05f * swing * goes;
        p.twist = -0.2f * Pose.sin(phase) * goes;
        p.nod = -0.3f;
        p.hem = -0.05f * swing;
    }

    /** Where a hand or foot is that has hold for a while and then goes on to the next: from half a reach ahead to half one behind, and back. */
    private static float hold(float c) {
        c -= (float) Math.floor(c);
        if (c < HOLDS) {
            return 0.5f - c / HOLDS;
        }
        float w = (c - HOLDS) / (1 - HOLDS);
        // On at the speed it was left at, so that nothing jerks.
        float r = -(1 - HOLDS) / HOLDS;
        float w2 = w * w;
        float w3 = w2 * w;
        return -0.5f * (2 * w3 - 3 * w2 + 1) + r * (2 * w3 - 3 * w2 + w) + 0.5f * (3 * w2 - 2 * w3);
    }

    /** How far off its hold it is meanwhile. */
    private static float open(float c) {
        c -= (float) Math.floor(c);
        return c < HOLDS ? 0 : Pose.sin(Math.PI * (c - HOLDS) / (1 - HOLDS));
    }
}
