package com.example.abyss.play;

import com.example.abyss.delve.Who;
import com.example.abyss.life.Footing;
import com.example.abyss.life.Person;
import com.example.abyss.life.Stranger;
import com.example.abyss.life.Stranger.Pose;
import com.example.abyss.sound.Sound;

import java.util.Random;

/**
 * Somebody who means no good has seen the player first. They get behind something, look out from there now and then, and make up their mind: whoever looks too strong for
 * them is left alone, and the others are asked for their bag or gone for without a word. How bold somebody is, and whether they talk first, is theirs for life.
 */
final class Scout {

    /** What they make of somebody. */
    enum Mind {UNDECIDED, GOES, ASKS, STRIKES}

    /** From how near on there is no hiding any more, and how far off they like to be while they look. */
    static final double NEAR = 8;
    private static final double LIKES = 15;
    /** Seconds they look at somebody until they know enough, and seconds they wait for that at most. */
    private static final double KNOWS = 3.5;
    private static final double WAITS = 40;

    private final Play play;
    private final Other other;
    private final Stranger self;
    private final Who who;
    /** How much more they dare than others who have come as far, and how lightly they strike without a word: 0 to 1. */
    final double nerve;
    private final double quiet;
    /** Asked for by checks and clips; null for as they are. */
    Mind will;

    /** Where they hide and where they look out from there, or null while they have found nothing. */
    private double[] spot;
    private double[] peek;
    private boolean there;
    private int sought;
    private double looks;
    /** For how long they haven't had somebody before them, where there is nothing to hide behind. */
    private double blind;
    /** Seconds until they look out, or duck again; whether they are out; and for how long they have had somebody before them. */
    private double turn;
    private boolean out;
    private double seen;
    private double had;
    private int fruitless;
    private double all;

    Scout(Play play, Other other, Stranger self, Who who) {
        this.play = play;
        this.other = other;
        this.self = self;
        this.who = who;
        Random r = new Random(who.dice() * 7919L + 13);
        nerve = r.nextDouble() * 28 - 14;
        quiet = r.nextDouble();
    }

    void begins() {
        spot = peek = null;
        there = out = false;
        sought = fruitless = 0;
        had = 0;
        looks = seen = all = blind = 0;
    }

    /** Whether they are behind something just now. */
    boolean behind() {
        return there && !out;
    }

    @Override
    public String toString() {
        return (spot == null ? "nowhere to hide" : there ? out ? "looks out" : "behind something" : "on the way there") + ", has seen " + Math.round(seen * 10) / 10.0 + " s"
                + (spot == null ? "" : ", spot " + java.util.Arrays.toString(spot) + ", from " + java.util.Arrays.toString(peek));
    }

    /** Whether they look out from there just now. */
    boolean out() {
        return there && out;
    }

    // ------------------------------------------------------------------ what they make of somebody

    /** What there is to be afraid of. */
    float theirs() {
        float m = play.town.might() + (play.others.liked() < -5 ? 14 : 0) - (play.town.armed() ? 0 : 8) - (play.own.injuries.any() ? 12 : 0);
        for (Other o : play.others.near) {
            if (o != other && o.along() && !o.self.person().dead()) {
                m += 14 + 8 * o.who.rank();
            }
        }
        return Math.max(1, m);
    }

    /** What they make of somebody now that they have seen them. */
    Mind judges() {
        if (will != null) {
            return will;
        }
        double theirs = theirs();
        // A full bag is worth more of a risk.
        double mine = (24 + 14 * who.rank()) * Math.min(1, self.person().health()) + nerve + Math.min(12, play.own.bag.items().size() * 1.2);
        if (theirs > mine) {
            return Mind.GOES;
        }
        // Whoever isn't so sure of it doesn't give them the time to draw.
        return silent(theirs > mine * 0.55) ? Mind.STRIKES : Mind.ASKS;
    }

    /** Whether they strike without a word. */
    boolean silent(boolean unsure) {
        return will == null ? quiet < (unsure ? 0.75 : 0.4) : will == Mind.STRIKES;
    }

    // ------------------------------------------------------------------ out of sight

    /** They hide and look, a tick of it. What they have made up their mind to, or that they haven't yet. */
    Mind tick(double d, float watched, float dt) {
        all += dt;
        if (d < NEAR || seen > KNOWS || all > WAITS) {
            return judges(); // they know enough, or are as good as found
        }
        Person p = self.person();
        looks -= dt;
        if (looks <= 0) {
            looks = 1;
            if (spot == null || !out && !behind(spot[0], spot[1], spot[2]) || d > 32) {
                finds(d);
            }
        }
        if (spot == null) {
            // Nothing to get behind: low, and still.
            blind = sees(p.x(), p.y() + 1.2, p.z()) ? 0 : blind + dt;
            if (d > 30 || blind > 1.5) {
                other.walk(play.player.x, play.player.y, play.player.z, 12, false, dt); // nearer, until there is something to see or to get behind
                return Mind.UNDECIDED;
            }
            other.stands(dt);
            self.stands(Pose.CROUCHES);
            self.faces(play.player.x, play.player.z, dt);
            seen += sought > 1 && sees(p.x(), p.y() + 1.2, p.z()) ? dt : 0;
            return Mind.UNDECIDED;
        }
        if (!there) {
            if (Math.hypot(p.x() - spot[0], p.z() - spot[2]) > 0.7 || Math.abs(p.y() - spot[1]) > 1) {
                other.walk(spot[0], spot[1], spot[2], 0.4, d < 24, dt);
                return Mind.UNDECIDED;
            }
            there = true;
            out = false;
            turn = 1 + Math.random() * 1.5;
            play.heard(Sound.DIG_LEAVES, p.x(), p.y() + 0.5, p.z(), 0.3f, 1.2f); // whoever listens knows that something is there
        }
        other.stands(dt);
        self.faces(play.player.x, play.player.z, dt);
        turn -= dt;
        double[] to = out ? peek : spot;
        double off = Math.hypot(to[0] - p.x(), to[2] - p.z());
        boolean moves = off > 0.12 && self.steps((to[0] - p.x()) / off, (to[2] - p.z()) / off, Math.min(out ? 1.3 : 2.4, off / dt), dt);
        self.stands(!out ? Pose.CROUCHES : moves ? Pose.STANDS : Pose.LOOKS_OUT);
        if (out) {
            boolean clear = sees(p.x(), p.y() + 1.5, p.z());
            seen += clear ? dt : 0;
            if (turn < 0 || clear && watched > 0.3f) {
                out = false;
                fruitless = seen > had ? 0 : fruitless + 1;
                had = seen;
                if (fruitless >= 2) {
                    // It is a good place to hide, and no use for anything else.
                    spot = peek = null;
                    fruitless = 0;
                    blind = 9;
                    looks = 3;
                }
                turn = (watched > 0.3f ? 3 : 1.4) + Math.random() * 2;
            }
        } else if (turn < 0) {
            out = true;
            turn = 1.8 + Math.random();
        }
        return Mind.UNDECIDED;
    }

    private boolean sees(double x, double y, double z) {
        return play.town.folk.sees(x, y, z, play.player.x, play.player.y + 1.5, play.player.z);
    }

    /** Whether somebody who crouches there can't be seen from where the player stands. */
    private boolean hides(double x, double y, double z) {
        double dx = play.player.x - x;
        double dz = play.player.z - z;
        double n = Math.max(0.1, Math.hypot(dx, dz)) / 0.3; // as wide as they are
        return behind(x, y, z) && behind(x - dz / n, y, z + dx / n) && behind(x + dz / n, y, z - dx / n);
    }

    private boolean behind(double x, double y, double z) {
        return !sees(x, y + 1.05, z) && !sees(x, y + 0.4, z);
    }

    /** Something to get behind, near enough, with a place beside it to look out from. */
    private void finds(double d) {
        Person p = self.person();
        there = false;
        spot = peek = null;
        sought++;
        double best = 1e9;
        for (int k = 0; k < 26; k++) {
            double a = Math.random() * 2 * Math.PI;
            double r = 1 + Math.random() * (d > 32 ? 22 : 13);
            double x = Math.floor(p.x() + Math.cos(a) * r) + 0.5; // their feet stop in the middle of a block
            double z = Math.floor(p.z() + Math.sin(a) * r) + 0.5;
            double far = Math.hypot(x - play.player.x, z - play.player.z);
            double cost = r + Math.abs(far - LIKES) * 1.2;
            if (cost >= best || far < NEAR + 1.5 || far > 30) {
                continue;
            }
            double y = Footing.ground(play.world, x, p.y(), z, 3, 4);
            if (Double.isNaN(y) || !hides(x, y, z)) {
                continue;
            }
            double[] from = out(x, y, z, far);
            if (from != null) {
                best = cost;
                spot = new double[]{x, y, z};
                peek = from;
            }
        }
    }

    /** From where beside a hiding place somebody can be seen: over the top of it, or a step or two to one side. */
    private double[] out(double x, double y, double z, double far) {
        if (sees(x, y + 1.5, z)) {
            return new double[]{x, y, z};
        }
        double ux = -(play.player.z - z) / far;
        double uz = (play.player.x - x) / far;
        for (double s : new double[]{0.8, -0.8, 1.5, -1.5}) {
            double g = Footing.ground(play.world, x + ux * s, y, z + uz * s, 1, 1);
            if (!Double.isNaN(g) && sees(x + ux * s, g + 1.5, z + uz * s)) {
                double on = s + Math.signum(s) * 0.25; // a little further, so that it isn't only a corner they see
                double h = Footing.ground(play.world, x + ux * on, y, z + uz * on, 1, 1);
                return Double.isNaN(h) || !sees(x + ux * on, h + 1.5, z + uz * on) ? new double[]{x + ux * s, g, z + uz * s} : new double[]{x + ux * on, h, z + uz * on};
            }
        }
        return null;
    }
}
