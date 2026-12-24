package com.example.abyss.life;

import com.example.abyss.life.Actor.Doing;

/**
 * Somebody's whole day: their work from one hour on for so long, and then what is theirs until it begins again: the way home, the evening, their
 * bed, and the way back. Work goes by the town's time as a machine does, so where they are in it is the same every day when they lay it down; what
 * is theirs goes by the hour. Whoever is on the road for longer than a day has a day of two or three. {@link Nights} finds the part after work.
 */
final class Workday implements Person.Doings {

    /** Seconds to get from the end of one thing into the next, where both are in the same place. */
    private static final double SLIDES = 0.9;

    private final Clock clock;
    final Person.Doings work;
    /** When work begins, in seconds after midnight; how long it is, and after how long it begins again. */
    final double from;
    final double secs;
    final double every;
    /** What they do after work, and until when, in seconds after it. Empty until it is found, and for whoever has no bed: they go on. */
    private Person.Doings[] own = {};
    private double[] until = {};
    private final Timeline.Moment last = new Timeline.Moment();

    Workday(Clock clock, Person.Doings work, double from, double secs, double every) {
        this.clock = clock;
        this.work = work;
        this.from = from;
        this.secs = secs;
        this.every = every;
    }

    /** Seconds since they last began. */
    double since(double t) {
        double u = clock.held() && every <= Clock.DAY ? clock.hour(t) * Clock.HOUR + Math.floorMod((long) t, 40L) + t % 1 - from : t - from;
        u %= every;
        return u < 0 ? u + every : u;
    }

    /** Gives them the rest of their day: one thing after another, each by the seconds since it began, and how long each is. */
    void rest(Person.Doings[] own, double[] secs) {
        until = new double[secs.length];
        double t = 0;
        for (int i = 0; i < secs.length; i++) {
            until[i] = t += secs[i];
        }
        this.own = own;
    }

    boolean rests() {
        return own.length > 0;
    }

    /** Length of what is theirs. */
    double free() {
        return every - secs;
    }

    @Override
    public void at(double t, Timeline.Moment out) {
        double u = since(t);
        if (own.length == 0) {
            work.at(t, out);
            return;
        }
        if (u < secs) {
            work.at(t, out);
            if (u < SLIDES) {
                end(own.length - 1, out);
                slide(u, out);
            }
            return;
        }
        u -= secs;
        int i = 0;
        while (i < own.length - 1 && u >= until[i]) {
            i++;
        }
        double v = u - (i == 0 ? 0 : until[i - 1]);
        own[i].at(v, out);
        if (v < SLIDES) {
            if (i == 0) {
                last.tall = out.tall;
                last.style = out.style;
                work.at(t - v - 0.01, last);
            } else {
                end(i - 1, out);
            }
            slide(v, out);
        }
    }

    private void end(int i, Timeline.Moment out) {
        last.tall = out.tall;
        last.style = out.style;
        own[i].at(until[i] - (i == 0 ? 0 : until[i - 1]) - 0.01, last);
    }

    /** Out of {@link #last} into what they do now. */
    private void slide(double u, Timeline.Moment out) {
        if (out.into < 1 || Math.hypot(out.x - last.x, out.z - last.z) > 3 || Math.abs(out.y - last.y) > 2) {
            return;
        }
        double k = u / SLIDES;
        k = k * k * (3 - 2 * k);
        out.x = last.x + (out.x - last.x) * k;
        out.y = last.y + (out.y - last.y) * k;
        out.z = last.z + (out.z - last.z) * k;
        out.yaw = last.yaw + Math.IEEEremainder(out.yaw - last.yaw, 2 * Math.PI) * k;
        if (last.doing != Doing.SLEEP && out.doing != Doing.SLEEP) {
            out.before = last.doing;
            out.beforeSince = last.since;
            out.beforeStep = last.step;
            out.beforePace = last.pace;
            out.into = (float) k;
        }
    }
}
