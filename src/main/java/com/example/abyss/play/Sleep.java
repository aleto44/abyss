package com.example.abyss.play;

import com.example.abyss.entity.Player;
import com.example.abyss.item.Numbers;
import com.example.abyss.life.Life;
import com.example.abyss.life.Standing;
import com.example.abyss.world.air.Day;
import com.example.abyss.world.gen.island.TownMap.Building;
import com.example.abyss.world.gen.island.TownPlan;
import com.example.abyss.world.gen.places.Place;

/**
 * How a player passes the night, or the day: they lie down where it is safe, and get up when it is light, or if they lay down by day, when it is dark. Only the
 * time of day goes on, and with it the town; what grows below goes by the world's own age, as ever. Whatever is hurt gets well over it where it would anyway.
 */
final class Sleep {

    /** Until when one sleeps: a little after sunrise, or when the lamps have been lit. */
    private static final double GETS_LIGHT = Day.SUNRISE + 0.6;
    private static final double GETS_DARK = Day.SUNSET - 0.6;
    /** Whoever lies down from here on sleeps until morning. */
    private static final double EVENING = 17;
    /** Seconds it takes to fall asleep, to sleep, and to get up again. */
    private static final double FALLS = 2.4;
    private static final double SLEEPS = 2.6;
    private static final double RISES = 1.8;
    /** What the inn takes for a bed. */
    static final int BED = 3;

    private final Play play;
    private double since = -1;
    private boolean slept;
    /** What there is to say when they wake, if it isn't only that it is light. */
    private String woke;
    private boolean night;
    /** The last night they were told that they could sleep where they are. */
    private long told = -1;
    private int ticks;

    Sleep(Play play) {
        this.play = play;
    }

    boolean on() {
        return since >= 0;
    }

    /** What keeps them from lying down where they are; "" for nothing. Whether they pay for it is seen when they do. */
    private String wrong() {
        Player p = play.player;
        if (p.flying || p.noclip || !p.onGround || p.submerged > 0.1f) {
            return "Not here.";
        }
        if (!play.body.calm()) {
            return "Not now. Your heart is still going.";
        }
        if (play.town != null && play.town.standing().mood().ordinal() > Standing.Mood.OWES.ordinal() && !play.town.free() && inn() != null) {
            return "Not with the guards looking for you.";
        }
        if (play.homes.home() || play.fires.watched()) {
            return "";
        }
        Building b = inn();
        if (b != null) {
            if (Life.open(play.world, p.x, p.y, p.z) > 0.45f) {
                return "Not in the street. The inn has beds, and so has the delvers' house.";
            }
            return b.kind() == TownPlan.Kind.HEADQUARTERS || b.kind() == TownPlan.Kind.INN || play.town.free() ? "" : "This is somebody's. The inn has beds, and so has the delvers' house.";
        }
        Place at = play.ruins == null ? null : play.ruins.refuge(p.x, p.y, p.z);
        if (at != null) {
            if (!play.keepers.stays(at)) {
                return "They don't want you here. You wouldn't close an eye.";
            }
            return at.lit.isEmpty() || !play.keepers.burns(at) ? "Nobody has kept a lamp here for a long time. You wouldn't sleep." : "";
        }
        return "Not out here. You need walls all round you, or a place where somebody keeps a lamp.";
    }

    /** The house they are in, or null. */
    private Building inn() {
        return play.town == null ? null : play.town.inside();
    }

    /** They lie down, if this is a place for it. */
    void lie() {
        if (on() || play.down()) {
            return;
        }
        String wrong = wrong();
        if (!wrong.isEmpty()) {
            play.say(wrong);
            return;
        }
        Building b = play.homes.home() ? null : inn();
        if (b != null && b.kind() == TownPlan.Kind.INN && !play.town.free()) {
            if (play.own.bag.coins() < BED) {
                play.say("A bed at the inn is " + BED + " coins. The delvers' house takes nothing.");
                return;
            }
            play.own.bag.pay(BED);
        }
        play.leaves();
        double h = play.air.hour();
        night = h >= EVENING || h < GETS_LIGHT;
        since = 0;
        slept = false;
        play.hears.heard(Cue.LIES, play.player.x, play.player.y, play.player.z);
    }

    void tick(float dt) {
        ticks++;
        if (!on()) {
            // Said once a night, to whoever stands somewhere they could.
            if (ticks % 90 == 0 && Day.isNight(play.air.now())) {
                long tonight = Day.dayOf(play.air.now() + 12 * Day.HOUR);
                if (tonight != told && play.note().isEmpty() && wrong().isEmpty()) {
                    told = tonight;
                    play.say("You could sleep here until it gets light. (Z)");
                }
            }
            return;
        }
        since += dt;
        play.player.vx = 0;
        play.player.vz = 0;
        if (!slept && since > FALLS + SLEEPS * 0.5) {
            slept = true;
            double left = Day.until(play.air.now(), night ? GETS_LIGHT : GETS_DARK);
            passes(play.fires.betrayed() ? left * 0.45 : left);
            woke = play.fires.slept();
            play.keepers.slept();
        }
        if (since > FALLS + SLEEPS + RISES) {
            since = -1;
            play.say(woke != null ? woke : night ? "It is getting light." : "The sun is going down.");
        }
    }

    /** So many seconds go by at once. */
    private void passes(double seconds) {
        Day day = play.air.day;
        day.setShift(day.shift() + seconds);
        if (play.restful() && play.own.injuries.any()) {
            play.own.injuries.heal((float) (seconds / Numbers.REST));
        }
    }

    /** How far they have lain down, 0 to 1. */
    float lies() {
        return !on() ? 0 : (float) Math.clamp(Math.min(since / 1.3, (FALLS + SLEEPS + RISES - since) / 1.2), 0, 1);
    }

    /** How dark it is before their eyes. */
    float dark() {
        return !on() ? 0 : (float) Math.clamp(Math.min((since - 0.7) / (FALLS - 0.9), (FALLS + SLEEPS + RISES - since) / RISES), 0, 1);
    }
}
