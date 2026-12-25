package com.example.abyss.play;

import com.example.abyss.entity.Player;
import com.example.abyss.item.Injuries;
import com.example.abyss.item.Injuries.Part;
import com.example.abyss.item.Injuries.State;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Numbers;

/**
 * Mending Hands at work: while they hold the key and stay still, a hand of theirs lies on a part that is hurt, and threads grow across it
 * ({@code docs/game/injuries.md}). Nothing keeps them there: whoever walks on has only stopped, and what was mended stays so.
 */
final class Mender {

    /** How fast they may go and still be still, in blocks a second. */
    private static final double STILL = 0.35;

    private final Play play;
    private double clock;
    private double until;
    private boolean held;
    /** The part a hand lies on, or did last; and how far it does, 0 to 1. */
    Part part;
    float lies;
    /** The part thread is being wound round, for as long as it takes, and since when; and how far their hands are at that. */
    private Part round;
    private double since;
    private float winds;

    /** How long they take to wind it, in seconds. */
    private static final double WINDS = 3.2;

    /** Mending Thread goes round a part. */
    void winds(Part p) {
        round = p;
        since = clock;
    }

    /** The part their hands are at, or null; how far they are there, 0 to 1; and how much of the thread is round it by now. */
    Part at() {
        return lies > 0 ? part : winds > 0 ? round : null;
    }

    float there() {
        return lies > 0 ? lies : winds;
    }

    float wound() {
        return lies > 0 ? 1 : (float) Math.clamp((clock - since) / (WINDS - 0.8), 0, 1);
    }

    /** What they are at, in words, or "". */
    String says() {
        return lies > 0.5f ? "Mending your " + part.label.toLowerCase() + "." : "";
    }

    /** As if they had been at it for a while: for pictures. */
    void midway(Part p) {
        round = p;
        since = clock - 1.5;
        winds = 1;
    }

    Mender(Play play) {
        this.play = play;
    }

    /** They hold the key; call it for as long as they do. */
    void hold() {
        until = clock + 0.25;
    }

    void tick(float dt) {
        clock += dt;
        float grown = play.own.growth(Kind.MENDING_HANDS, play.air.age());
        boolean holds = clock < until && grown > 0 && !play.down();
        boolean just = holds && !held;
        held = holds;
        Player p = play.player;
        boolean still = Math.hypot(p.wentX, p.wentZ) < STILL && Math.abs(p.vy) < 0.6;
        // On one's own body so far. A friend's is the same with their injuries, and in half the time.
        boolean mends = holds && still && on(play.own.injuries, grown, just, dt / Numbers.HANDS_HEAL / Numbers.HANDS_OWN);
        lies = Math.clamp(lies + (mends ? 3 : -4) * dt, 0, 1);
        boolean at = round != null && clock - since < WINDS && still && !play.down() && play.own.injuries.arms(State.BROKEN) < 2;
        winds = Math.clamp(winds + (at ? 4 : -4) * dt, 0, 1);
    }

    /** Lays a hand on somebody's worst part and mends it by so many steps. False if there is nothing it can do. */
    private boolean on(Injuries whose, float grown, boolean just, float steps) {
        if (whose.arms(State.BROKEN) == 2 && whose == play.own.injuries) {
            if (just) {
                play.say("You can't lift a hand to it.");
            }
            return false;
        }
        Part worst = whose.needs(grown >= 1);
        if (worst == null) {
            if (just) {
                play.say(whose.any() ? whose.worst() == null ? "Thread is at it already." : "It is broken. Your hands can't do that yet: they have to grow in." : "Nothing is hurt.");
            }
            return false;
        }
        if (part != worst && lies > 0) {
            return false; // the hand goes there first
        }
        part = worst;
        State was = whose.of(part);
        whose.heal(part, steps);
        if (whose.of(part) != was) {
            play.say(part.label + (whose.of(part) == State.FINE ? ": whole again." : was == State.GONE ? ": it has grown back, and is as good as broken." : ": not broken any more. It still hurts."));
        }
        return true;
    }
}
