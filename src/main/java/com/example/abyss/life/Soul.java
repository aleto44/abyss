package com.example.abyss.life;

import com.example.abyss.item.Kind;
import com.example.abyss.life.Look.Held;
import com.example.abyss.life.Walks.Route;

/** What goes on in somebody who has been taken out of their day: where they are, what they are about and with whom ({@link Folk}). */
final class Soul {

    /** What they are about. */
    enum Mode {
        /** What their day says. */
        PLAN,
        /** They stand and talk. */
        TALK,
        /** On their way back into their day. */
        BACK,
        /** Running from somebody; crouched somewhere till it is over; hands up. */
        FLEE, HIDE, YIELD,
        /** Going at somebody; going to lay a hand on them; looking for them. */
        FIGHT, CATCH, SEARCH,
        /** On an errand somebody gave them. */
        WORK,
        /** Standing up to somebody who asked them to, for practice. */
        SPAR,
        /** Knocked out: they lie there, and get up again. */
        OUT,
        DEAD
    }

    /** Something to do that their day doesn't know of. */
    interface Errand {
        /** Goes on with it. False once there is nothing more to do. */
        boolean go(Person p, Soul s, float dt, double t);
    }

    Mode mode = Mode.PLAN;
    /** When they began with that, and until when they stay at it at most. */
    double since;
    double until;
    double x;
    double y;
    double z;
    double yaw;
    double wasX;
    double wasY;
    double wasZ;
    double wasYaw;
    final Stance stance = new Stance();
    /** Whether they have only just left their day, and are still to be seen as they were in it. */
    boolean fresh;
    /** Whether they lie asleep: for those who have no day to be out of. */
    boolean sleeps;
    /** What they had in their arms when they left their day, or took up since. */
    Held carried;
    /** What they hold to fight with. */
    Kind weapon;
    /** How they get where they are going, how far along it they are, and when it was found. */
    Route way;
    double along;
    double found = -9;
    /** There is no way to where they are going, or it ends before it. */
    boolean nowhere;
    double goalX;
    double goalZ;
    /** Whom it is about, where they last saw them, and when. */
    Visitor at;
    double lastX;
    double lastY;
    double lastZ;
    double seen;
    /** What they went after because of the noise it makes, and found to be only that. */
    Object fooled;
    /** When they set out, if somebody called them from afar. */
    double sets;
    double strikes;
    /** How far off they would rather stay for what they fight with, in blocks; 0 for as near as an arm reaches. */
    double keeps;
    boolean landed = true;
    /** Ticks they stand as they stood when something hit them. */
    int holds;
    /** Seconds they still reel from a blow. */
    float reels;
    double shoots;
    /** Seconds until they are on their feet again who were thrown off them, and which part of whom their blow is meant for. */
    float floored;
    static final float FLOORED = 1.9f;
    com.example.abyss.item.Injuries.Part aims = com.example.abyss.item.Injuries.Part.BODY;
    /** How fast they were pushed and still go, in blocks a second; and how high up they were when they lost the ground. */
    float pushX;
    float pushZ;
    double high = Double.NaN;
    /** Thrown through the air, and how fast they go there. */
    boolean flung;
    /** Whether that was so hard that they went up high, and they aren't down yet. */
    boolean hurled;
    /** When they came down on the ground out of a long fall, dead of it; below 0 for not. */
    double splat = -1;
    float vx;
    float vy;
    float vz;
    /** Where something holds them fast by a foot or a sleeve, and how far they get from there; null for nowhere. */
    double[] nailed;
    /** Until when they see nothing but light. */
    double blind;
    /** Until when they hold up what they have in their hand, and whether they have made up their mind about the blow that is coming. */
    double wards;
    boolean minded;
    Errand errand;
    /** Whether they have given up, and not only do as somebody frightening says. */
    boolean gave;
    /** What they make of where they stand ({@link Wits}): when they last looked, the drop at their own back, and the one by whoever they are at. */
    double looked;
    Wits.Edge brink;
    Wits.Edge ledge;
    /** When they began to go round to it, or round to somebody's back; 0 for not. And from when on they may push again. */
    double rounds;
    double round;
    double shoves;
    /** From when on they mind their own back again, where there was no getting away from it. */
    double hurries;
    /** Since when somebody has stood between them and whoever they are at; 0 for nobody. */
    double blocked;
    /** Which way round they go between two blows, and until when. */
    int side = 1;
    double sways;
    /** Seconds somebody has hidden behind what they hold. */
    double kept;
    /** Whether this blow is meant for the light somebody has. */
    boolean lamp;
    /** When they may cry for help again. */
    double cries;
    /** How far through a roll they are, 0 to 1, or -1; which way it goes; and from when on they can do it again. */
    float roll = -1;
    double rollX;
    double rollZ;
    double rolls;
    double falls;
    /** Whether all of this is only practice: nobody holds it against anybody. */
    boolean practice;
    /** Whether a body of their own takes them along, up walls and over gaps too, and not the ground here. */
    boolean led;
    /** Whether they are in the air with what they bring down on somebody: their body goes by itself then. */
    boolean leaps;

    void keep() {
        wasX = x;
        wasY = y;
        wasZ = z;
        wasYaw = yaw;
    }

    /** Somewhere else at once. */
    void put(double nx, double ny, double nz, double nyaw) {
        x = nx;
        y = ny;
        z = nz;
        yaw = nyaw;
        keep();
    }

    void turn(double to, double most) {
        yaw += Math.clamp(Math.IEEEremainder(to - yaw, 2 * Math.PI), -most, most);
    }

    /** Whether whatever is swung at them misses: they are in the middle of a roll. */
    boolean untouchable() {
        return roll > 0.08f && roll < 0.55f;
    }

    void go(Mode to, double now, double lasts) {
        gave &= to == Mode.YIELD;
        if (to != mode) {
            since = now;
            way = null;
            found = -9;
            along = 0;
        }
        mode = to;
        until = now + lasts;
    }
}
