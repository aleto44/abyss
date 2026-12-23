package com.example.abyss.life;

/**
 * How a figure holds itself, before its joints are worked out ({@link Actor}): where its hands and feet are, and how its trunk is turned.
 * All of it is numbers that can be mixed, so that one way of moving can go over into another. Lengths are in units, angles in radians;
 * x is to their left, y up from the ground, z ahead.
 */
class Pose {

    /** How many numbers there are. */
    static final int SIZE = 41;
    /** Where the feet's begin, and those of the hands. */
    static final int FEET = 6;

    /** Where the hands are, for an upright chest: they go with it when it bends. Unless they {@link #grip} something that doesn't. */
    final float[] left = new float[3];
    final float[] right = new float[3];
    /** Where the ankles are, over the ground: they stay there whatever the hips do. */
    final float[] footL = new float[3];
    final float[] footR = new float[3];
    /** The chest against the hips: forward, to the left, and with its left side up. */
    float bend;
    float twist;
    float lean;
    /** How far down the hips are. */
    float drop;
    /** The head: down, and to the left. */
    float nod;
    float look;
    /** The whole body about its middle: forward, and over to its right. */
    float tip;
    float bank;
    /** The whole body, feet and all: up, and ahead. */
    float rise;
    float ahead;
    /** The hips over the feet: to the left, and ahead. */
    float swayX;
    float swayZ;
    /** The hips themselves: to the left, with the left side up, and forward. */
    float hipTurn;
    float hipRoll;
    float hipPitch;
    /** How far each foot's toes point down, and turn to the left; and how far it hangs from its shin instead of lying on the ground. */
    float toeL;
    float toeR;
    float turnL;
    float turnR;
    float freeL;
    float freeR;
    /** How far out to the side each elbow points instead of back, and each knee instead of ahead. */
    float elbowL;
    float elbowR;
    float kneeL;
    float kneeR;
    /** How far the skirt of a coat swings back, and to the right; and how far the pack rides up. */
    float hem;
    float hemSide;
    float pack;
    /** How far the hands are where the ground has them, and not the chest: 1 for on a rope. */
    float grip;

    /** Everything at nothing but the hands and feet. */
    final void straight() {
        bend = twist = lean = drop = nod = look = 0;
        tip = bank = rise = ahead = swayX = swayZ = hipTurn = hipRoll = hipPitch = 0;
        toeL = toeR = turnL = turnR = freeL = freeR = elbowL = elbowR = kneeL = kneeR = 0;
        hem = hemSide = pack = grip = 0;
    }

    final void read(float[] to) {
        for (int k = 0; k < 3; k++) {
            to[k] = left[k];
            to[3 + k] = right[k];
            to[FEET + k] = footL[k];
            to[FEET + 3 + k] = footR[k];
        }
        to[12] = toeL;
        to[13] = toeR;
        to[14] = turnL;
        to[15] = turnR;
        to[16] = freeL;
        to[17] = freeR;
        to[18] = bend;
        to[19] = twist;
        to[20] = lean;
        to[21] = drop;
        to[22] = nod;
        to[23] = look;
        to[24] = tip;
        to[25] = bank;
        to[26] = rise;
        to[27] = ahead;
        to[28] = swayX;
        to[29] = swayZ;
        to[30] = hipTurn;
        to[31] = hipRoll;
        to[32] = hipPitch;
        to[33] = elbowL;
        to[34] = elbowR;
        to[35] = kneeL;
        to[36] = kneeR;
        to[37] = hem;
        to[38] = hemSide;
        to[39] = pack;
        to[40] = grip;
    }

    final void write(float[] from) {
        for (int k = 0; k < 3; k++) {
            left[k] = from[k];
            right[k] = from[3 + k];
            footL[k] = from[FEET + k];
            footR[k] = from[FEET + 3 + k];
        }
        toeL = from[12];
        toeR = from[13];
        turnL = from[14];
        turnR = from[15];
        freeL = from[16];
        freeR = from[17];
        bend = from[18];
        twist = from[19];
        lean = from[20];
        drop = from[21];
        nod = from[22];
        look = from[23];
        tip = from[24];
        bank = from[25];
        rise = from[26];
        ahead = from[27];
        swayX = from[28];
        swayZ = from[29];
        hipTurn = from[30];
        hipRoll = from[31];
        hipPitch = from[32];
        elbowL = from[33];
        elbowR = from[34];
        kneeL = from[35];
        kneeR = from[36];
        hem = from[37];
        hemSide = from[38];
        pack = from[39];
        grip = from[40];
    }

    /**
     * Turns where the hands are, in what {@link #read} gives, into how the arms are held: how far out to the side, how far forward and up, and how long.
     * Mixed like that a hand goes round the shoulder on its way from one place to another, as an arm does, and not through it.
     */
    static void arms(float[] p) {
        for (int i = 0; i < 6; i += 3) {
            float side = i == 0 ? 1 : -1;
            float x = side * p[i] - 6.8f;
            float y = p[i + 1] - 43;
            float z = p[i + 2];
            float up = (float) Math.sqrt(y * y + z * z);
            float swung = (float) Math.atan2(z, -y);
            p[i] = (float) Math.atan2(x, up);
            // From behind them round under the shoulder and up: the seam is where no hand comes, behind their head.
            p[i + 1] = swung < -2.2f ? swung + 2 * (float) Math.PI : swung;
            p[i + 2] = (float) Math.sqrt(x * x + up * up);
        }
    }

    /** Turns them back into places. */
    static void hands(float[] p) {
        for (int i = 0; i < 6; i += 3) {
            float side = i == 0 ? 1 : -1;
            float up = p[i + 2] * cos(p[i]);
            float x = p[i + 2] * sin(p[i]);
            float swung = p[i + 1];
            p[i] = side * (x + 6.8f);
            p[i + 1] = 43 - up * cos(swung);
            p[i + 2] = up * sin(swung);
        }
    }

    /** Whether one of the numbers is a foot's: 0 for the left one's, 1 for the right one's, -1 for none. */
    static int foot(int i) {
        return i < FEET || i > 17 ? -1 : i < 12 ? (i - FEET) / 3 : i & 1;
    }

    static void set(float[] p, float x, float y, float z) {
        p[0] = x;
        p[1] = y;
        p[2] = z;
    }

    /** Goes over towards somewhere, {@code k} of the way. */
    static void toward(float[] p, float x, float y, float z, float k) {
        p[0] += (x - p[0]) * k;
        p[1] += (y - p[1]) * k;
        p[2] += (z - p[2]) * k;
    }

    static float mix(float a, float b, float k) {
        return a + (b - a) * k;
    }

    static float ease(float t) {
        t = Math.clamp(t, 0f, 1f);
        return t * t * (3 - 2 * t);
    }

    /** How far {@code v} is on the way from one to the other, gently at both ends. */
    static float ramp(float v, float from, float to) {
        return ease((v - from) / (to - from));
    }

    /** A sine to within a millionth or so, several times as fast as {@link Math#sin}: somebody takes some eighty of them, and there are hundreds of them. */
    static float sin(double a) {
        double half = Math.rint(a * (1 / Math.PI));
        float x = (float) (a - half * Math.PI);
        float q = x * x;
        float s = x * (1 + q * (-1 / 6f + q * (1 / 120f + q * (-1 / 5040f + q * 2.694e-6f))));
        return ((long) half & 1) == 0 ? s : -s;
    }

    static float cos(double a) {
        return sin(a + Math.PI / 2);
    }

    /** The larger of two, without a corner where one takes over from the other. */
    static float larger(float a, float b) {
        return 0.5f * (a + b + (float) Math.sqrt((a - b) * (a - b) + 0.5f));
    }

    /**
     * Puts a hand where its arm has it.
     *
     * @param s       1 for the left one, -1 for the right
     * @param forward how far the upper arm is lifted ahead, and {@code bent} how far the elbow bends on from there
     * @param out     how far out to the side the hand is, in units
     */
    final void arm(int s, float forward, float bent, float out) {
        set(s > 0 ? left : right, s * out, 43 - 9.2f * cos(forward) - 8.4f * cos(forward + bent), 0.4f + 9.2f * sin(forward) + 8.4f * sin(forward + bent));
    }

    /** Lets the hips down as far as it takes for both feet to be where they are. {@code l} and {@code r}: how much each counts. */
    final void reach(float l, float r) {
        float need = -4;
        for (int s = 1; s >= -1; s -= 2) {
            float[] f = s > 0 ? footL : footR;
            float dz = f[2] - swayZ + s * 3.1f * sin(hipTurn);
            float dx = f[0] - swayX - s * 3.1f;
            float d2 = Math.min(LEG * LEG - 60, dx * dx + dz * dz);
            float to = 27 - f[1] - (float) Math.sqrt(LEG * LEG - d2);
            need = larger(need, mix(-5, to, s > 0 ? l : r));
        }
        // They would rather come off the ground than sit down on it.
        drop = larger(drop, Math.min(need, 7.5f));
    }

    /** How long a leg is, all but straight: one that is quite straight snaps. */
    static final float LEG = 23.75f;
}
