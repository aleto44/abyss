package com.example.abyss.mob;

import com.example.abyss.world.gen.drain.DrainGenerator;

/**
 * The way up the Drain, as climbers go it: up what falls from a ledge, over its rim into the stream there, a while of rest, a leap into what falls from the next.
 * Where one is follows from the time alone; so whoever holds on to one gets to the top.
 */
final class Haul {

    /** Seconds from one ledge to the next above it, seventy blocks on: hauling, slipping over the rim, resting; what is left is the leap. */
    static final double TURN = 62;
    static final double CLIMBS = 44;
    static final double RESTS = 58.4;
    /** How far below a ledge what falls from it frays, and how far apart they are. */
    static final double FALLS = 43;
    static final double APART = 70;
    /** Seconds between those that have arrived and the next at the bottom. */
    private static final double AWAY = 45;

    enum Part {CLIMBS, RESTS, LEAPS, GONE}

    private final double angle;
    private final double first;
    private final int ledges;

    Haul(double angle) {
        this.angle = Math.IEEEremainder(angle, 2 * Math.PI);
        double y = DrainGenerator.ledge(0, 0, (float) this.angle);
        while (y + APART < DrainGenerator.TOP - 12) {
            y += APART;
        }
        while (y > DrainGenerator.TOP - 12) {
            y -= APART;
        }
        double top = y;
        while (y - APART - FALLS > DrainGenerator.BOTTOM + 25) {
            y -= APART;
        }
        first = y;
        ledges = (int) Math.round((top - y) / APART) + 1;
    }

    /** The ledge they come over last. */
    double top() {
        return first + (ledges - 1) * APART;
    }

    double lasts() {
        return ledges * TURN + AWAY;
    }

    /**
     * Where one is that began so long ago.
     *
     * @param out how high it is; how far in from the wall's middle line, 11.5 for the outside of what falls; how steeply it goes, 1 for straight up
     */
    Part at(double since, double[] out) {
        double s = since - Math.floor(since / lasts()) * lasts();
        int n = (int) (s / TURN);
        if (n >= ledges) {
            out[0] = first + (ledges - 1) * APART + 1.5;
            out[1] = 8;
            out[2] = 0;
            return Part.GONE;
        }
        double u = s - n * TURN;
        double y = first + n * APART;
        if (u < CLIMBS) {
            // A stroke, and a pause to hold on.
            double k = u / CLIMBS;
            double stroke = 1.9;
            double h = u / stroke;
            double f = h - Math.floor(h);
            double e = f < 0.62 ? f / 0.62 : 1;
            k = (Math.floor(h) + e * e * (3 - 2 * e)) * stroke / CLIMBS;
            out[0] = y - FALLS + Math.min(1, k) * (FALLS + 0.6);
            out[1] = 12.4;
            out[2] = 1;
            return Part.CLIMBS;
        }
        if (u < RESTS || n == ledges - 1) {
            double k = Math.min(1, (u - CLIMBS) / 4);
            k = k * k * (3 - 2 * k);
            out[0] = y + 0.6 + 0.9 * k;
            out[1] = 12.4 - 6 * k;
            out[2] = 1 - k;
            return Part.RESTS;
        }
        double k = (u - RESTS) / (TURN - RESTS);
        double to = y + APART - FALLS;
        out[0] = y + 1.5 + (to - y - 1.5) * k + 9 * k * (1 - k);
        out[1] = 6.4 + 6 * k + 14 * k * (1 - k);
        out[2] = 0.35 + 0.65 * Math.sqrt(k);
        return Part.LEAPS;
    }

    double x(double in) {
        return Math.cos(angle) * (DrainGenerator.RADIUS - in);
    }

    double z(double in) {
        return Math.sin(angle) * (DrainGenerator.RADIUS - in);
    }

    /** Where a school is, one point for every two seconds: for whoever has to know who is near. */
    Roams.Round round(double begins) {
        int n = (int) (lasts() / 2);
        double[] at = new double[n * 3];
        double[] p = new double[3];
        for (int i = 0; i < n; i++) {
            at(i * lasts() / n, p);
            at[i * 3] = x(p[1]);
            at[i * 3 + 1] = p[0];
            at[i * 3 + 2] = z(p[1]);
        }
        return new Roams.Round(at, lasts(), 1, begins);
    }
}
