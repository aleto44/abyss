package com.example.abyss.world.water;

/**
 * The water a giant takes along with it as it swims, on top of the sea's own currents ({@link OceaniaSea#current}). Whoever swims is carried by it
 * ({@code entity/Swimming}) and the sea is drawn moving with it ({@code render/OceaniaRenderer}), both from the same numbers.
 */
public interface Wash {

    /** The map of it at the surface: how far it reaches ahead of the giant's middle, behind it and to each side, and how many blocks there are from one point to the next. */
    float AHEAD = 260;
    float BEHIND = 640;
    float ASIDE = 128;
    float STEP = 2;
    int LONG = (int) ((AHEAD + BEHIND) / STEP) + 1;
    int WIDE = (int) (2 * ASIDE / STEP) + 1;
    /** Where its tail ends: from there on the water lies along the way it came. */
    float TAIL = 118;
    /** How far it swims while one eddy leaves it to the left and one to the right. */
    float EDDY = 62;
    /** How fast the eddies turn, for a giant's speed of 1. */
    float TURNS = 0.32f;

    /** What {@link #where} fills: its middle, which way it goes, its speed, how its way bends behind it and how far it has come. */
    int X = 0, Z = 1, COS = 2, SIN = 3, SPEED = 4, BEND = 5, COME = 6, SIZE = 7;

    /** Where the giant is at a time of the sea's clock. False while there is none. */
    boolean where(float seconds, double[] out);

    /**
     * Adds the water's speed at a place, blocks a second, to out (x, y, z), and puts into out[3] how much of the water there is the giant's: 0 to 1. Of the sea's
     * own current only what carries the giant too ({@link OceaniaSea#carries}) is left in that. False where it doesn't reach.
     */
    boolean at(double x, double y, double z, float seconds, float[] out);

    /**
     * The map of the surface, {@link #LONG} by {@link #WIDE} from its far end and its right on: how fast the water goes along with the giant and how fast to its left,
     * for a giant's speed of 1, how much it foams, and how strongly the eddies turn.
     */
    float[] map();

    /** The same for a shader that has the map in {@code u_washMap}: the speed there; the place along its way and to its left, into on; and what the map says, into here. */
    String GLSL = """
            uniform sampler2D u_washMap;
            uniform vec4 u_wash; // its middle, which way it goes
            uniform vec4 u_washGoes; // speed (0: there is none), bend, how far it has come

            vec2 wash(vec2 p, out vec2 on, out vec4 here) {
                here = vec4(0.0);
                on = vec2(0.0);
                if (u_washGoes.x <= 0.0) {
                    return vec2(0.0);
                }
                vec2 d = p - u_wash.xy;
                float ahead = dot(d, u_wash.zw);
                float left = u_wash.w * d.x - u_wash.z * d.y;
                float past = min(ahead + %1$s, 0.0);
                left -= u_washGoes.y * past * past;
                if (ahead > %2$s || ahead < -%3$s || abs(left) > %4$s) {
                    return vec2(0.0);
                }
                on = vec2(ahead + u_washGoes.z, left);
                vec2 size = vec2(%5$s, %6$s);
                here = textureLod(u_washMap, (vec2((ahead + %3$s) / %7$s, (left + %4$s) / %7$s) + 0.5) / size, 0.0);
                float turn = 6.2831853 * on.x / %8$s;
                vec2 go = here.xy + here.w * %9$s * vec2(cos(turn) * left / 20.0, sin(turn));
                go.y += go.x * 2.0 * u_washGoes.y * past;
                go *= u_washGoes.x;
                return go.x * u_wash.zw + go.y * vec2(u_wash.w, -u_wash.z);
            }
            """.formatted(TAIL, AHEAD, BEHIND, ASIDE, (float) LONG, (float) WIDE, STEP, EDDY, TURNS);
}
