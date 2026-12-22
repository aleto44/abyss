package com.example.abyss.life;

import com.example.abyss.life.Actor.Doing;

/** Someone of the island: how they look, and what they do when. */
final class Person {

    /** Says where someone is, for those who don't follow a {@link Timeline} but a machine. */
    interface Doings {
        void at(double seconds, Timeline.Moment out);
    }

    /** What they are, for whoever asks: "smith". */
    final String role;
    final Look look;
    final Figure figure;
    final int[] colours;
    final Doings doings;
    /** Whether they wait for someone who stands in their way; those who keep time with a machine can't. */
    final boolean waits;
    /** Seconds they have been held up so far. */
    double late;
    /** Seconds they have waited where they are now, and how much of standing they are in. */
    float held;
    float head;
    float open = 1;
    int seen;

    Person(String role, Look look, Figure figure, int[] colours, Doings doings, boolean waits) {
        this.role = role;
        this.look = look;
        this.figure = figure;
        this.colours = colours;
        this.doings = doings;
        this.waits = waits;
    }

    /** One of those who walk round a post pushing its bars: along with it while it turns, at rest while it stands. */
    static Doings pushing(double x, double y, double z, double radius, int bar, Machines.Turning turning) {
        return (t, out) -> {
            double a = turning.at(t) + bar * Math.PI / 2;
            double speed = (turning.at(t + 0.1) - turning.at(t - 0.1)) / 0.2;
            double before = (turning.at(t - 0.5) - turning.at(t - 0.7)) / 0.2;
            double way = Math.abs(speed) > 0.01 ? Math.signum(speed) : Math.abs(before) > 0.01 ? Math.signum(before) : 1;
            // Behind the bar, whichever way it goes.
            double b = a - way * 0.42 / radius;
            out.x = x + Math.cos(b) * radius;
            out.y = y;
            out.z = z + Math.sin(b) * radius;
            out.yaw = b + way * Math.PI / 2;
            boolean moving = Math.abs(speed) > 0.01;
            out.doing = moving ? Doing.PUSH : Doing.STAND;
            out.held = null;
            out.since = (float) (t % 600 + bar * 3.7);
            out.step = (float) (Math.abs(turning.at(t)) * radius / 1.1 * 2 * Math.PI % (2 * Math.PI) + bar);
            out.pace = (float) Math.clamp(Math.abs(speed) * radius, 0, 0.8);
            out.into = 1;
        };
    }
}
