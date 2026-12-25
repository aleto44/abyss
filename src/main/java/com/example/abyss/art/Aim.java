package com.example.abyss.art;

import java.util.Set;

/**
 * Sending something off so that it gets to what somebody looks at. It leaves from a hand, or from wherever it circled, and falls on its way: whoever throws well allows for
 * both without thinking about it.
 */
final class Aim {

    private Aim() {
    }

    /** How far off that is what they look at, and {@code most} if it is nothing nearer. */
    static double far(Field field, User by, float[] ray, double most) {
        double y = by.y() + by.eyes();
        double far = field.free(by.x(), y, by.z(), ray, most);
        Field.Met on = field.touch(by.x(), y, by.z(), ray, far, Set.of(by.self()));
        return Math.max(1.5, on == null ? far : Math.min(far, on.far()));
    }

    /** How fast it sets off along x, y and z from there. {@code falls} is how fast it gets faster on its way down. */
    static double[] at(Field field, User by, double x, double y, double z, float[] ray, double fast, double falls, double most) {
        double far = far(field, by, ray, most);
        double tx = by.x() + ray[0] * far - x;
        double ty = by.y() + by.eyes() + ray[1] * far - y;
        double tz = by.z() + ray[2] * far - z;
        double when = Math.sqrt(tx * tx + ty * ty + tz * tz) / fast;
        ty += falls / 2 * when * when;
        double n = Math.max(0.1, Math.sqrt(tx * tx + ty * ty + tz * tz));
        return new double[]{tx / n * fast, ty / n * fast, tz / n * fast};
    }
}
