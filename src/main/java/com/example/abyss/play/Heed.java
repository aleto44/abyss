package com.example.abyss.play;

import com.example.abyss.delve.Who;
import com.example.abyss.life.Person;
import com.example.abyss.life.Senses;
import com.example.abyss.life.Stranger;
import com.example.abyss.life.Stranger.Pose;
import com.example.abyss.mob.Keeper;
import com.example.abyss.mob.Wild;
import com.example.abyss.sound.Noises;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.air.Day;

import java.util.EnumSet;
import java.util.Set;

/**
 * What one of the other delvers makes of light and sound: they hear what any creature hears ({@link Noises}), and see a light that was set down as a moth does. They go by where it
 * was and not by who made it, so that a stone thrown away from somebody is somebody over there. And they know that all of it holds for themselves: when to cover their
 * lamp, when to go softly, and when not to shout.
 */
final class Heed {

    /** What always goes on there, and is no news to anybody. */
    private static final Set<Sound> USUAL = EnumSet.of(Sound.TOWN_BELL, Sound.ERUPTION_BURST, Sound.PATTER, Sound.ROCK_CRUMBLES);
    private static final Set<Sound> WILD = EnumSet.range(Sound.GOAT_BLEAT, Sound.THUD);
    /** What comes for a light, what comes for a noise, and what a light keeps where it is. */
    private static final Set<String> SEES_LIGHT = Set.of("SNUFFER", "MOTHS", "CAT", "HEELERS", "UNDERSWINGERS");
    private static final Set<String> HEARS = Set.of("LISTENER", "KNOCKER", "GLIDERS", "STUMP");
    private static final Set<String> HELD_BY_LIGHT = Set.of("STUMP", "KNOCKER");
    /** From this far on a noise means that nobody should be near it. */
    private static final float HUGE = 130;
    private static final double AWARE = 26;

    private final Play play;
    private final Other other;
    private final Stranger self;
    /** Where the last thing was that they noticed, for how long yet they mind it, and for how long they have. */
    private double[] at;
    private float left;
    private float minds;
    private boolean huge;
    /** How often it was the same place: after a while nobody looks up any more. */
    private int again;
    private double heard;
    private double[] light;
    private double shushed = -99;
    private float asks;
    private boolean lightly;
    private boolean quietly;
    private boolean lit;

    Heed(Play play, Other other, Stranger self) {
        this.play = play;
        this.other = other;
        this.self = self;
        heard = play.air.age();
    }

    /** Whether something has their attention. */
    boolean on() {
        return left > 0;
    }

    /** Where that is, or null. */
    double[] at() {
        return on() ? at : null;
    }

    /** Whether something is about that comes for whoever makes a noise. */
    boolean hushed() {
        return quietly;
    }

    /** Whether they had better not show a light. What stands still in one is another matter. */
    boolean covers() {
        return !lit && (on() || lightly);
    }

    void tick(float dt) {
        left -= dt;
        asks -= dt;
        if (asks > 0 || play.prey == null) {
            return;
        }
        asks = 0.3f;
        dangers();
        listens();
        if (left <= 0) {
            looks();
        }
    }

    // ------------------------------------------------------------------ what lives there

    /** Whoever has been down there for a while knows what comes for what. */
    private void dangers() {
        lightly = quietly = lit = false;
        int rank = other.who.rank();
        Person p = self.person();
        for (Wild m : play.prey.pit.around(p.x(), p.y() + 1, p.z(), AWARE)) {
            String k = m.kind();
            boolean light = SEES_LIGHT.contains(k);
            boolean noise = HEARS.contains(k);
            if (m.dead() || !light && !noise || k.equals("STUMP") && rank < 2) { // a trunk among others, to whoever hasn't met one
                continue;
            }
            double d = Math.hypot(m.x() - p.x(), m.z() - p.z());
            if (d < 6 + 3 * rank || play.town.folk.sees(p.x(), p.y() + 1.6, p.z(), m.x(), m.y() + m.tall() * 0.6, m.z())) {
                lightly |= light;
                quietly |= noise;
                lit |= HELD_BY_LIGHT.contains(k) && d < 14;
            }
        }
    }

    // ------------------------------------------------------------------ what is heard and seen

    private void listens() {
        Person p = self.person();
        double now = play.air.age();
        Noises.Noise best = null;
        double loudest = 0;
        for (Noises.Noise n : play.prey.pit.noises().reaching(p.x(), p.y() + 1.5, p.z(), now)) {
            if (n.at() <= heard || USUAL.contains(n.sound()) || WILD.contains(n.sound()) || known(n)) {
                continue;
            }
            double d = far(p, n.x(), n.y(), n.z());
            double most = n.carries() > 500 ? 160 : Math.min(90, n.carries());
            if (d < most && 1 - d / most > loudest) {
                loudest = 1 - d / most;
                best = n;
            }
        }
        heard = now;
        if (best != null) {
            minds(new double[]{best.x(), best.y(), best.z()}, best.carries() > HUGE);
        }
    }

    /** Whether they know who that was: they themselves, or somebody they see or are with. */
    private boolean known(Noises.Noise n) {
        Person p = self.person();
        if (far(p, n.x(), n.y(), n.z()) < 2.5) {
            return true;
        }
        double toPlayer = Math.abs(n.x() - play.player.x) + Math.abs(n.y() - play.player.y) + Math.abs(n.z() - play.player.z);
        if (toPlayer < 9 && play.town.quiet() || toPlayer < 6 && other.along()) {
            return true;
        }
        for (Other o : play.others.near) {
            Person q = o.self.person();
            if (o != other && far(q, n.x(), n.y(), n.z()) < 3 && !o.self.fights() && play.town.folk.sees(p.x(), p.y() + 1.6, p.z(), q.x(), q.y() + 1.4, q.z())) {
                return true;
            }
        }
        return false;
    }

    /** A light that lies about in the dark was put there by somebody. */
    private void looks() {
        float day = Day.light(play.air.now());
        if (day > 0.5f) {
            return;
        }
        Person p = self.person();
        for (Keeper.Bait b : play.prey.burning(p.x(), p.y(), p.z(), 45)) {
            if (light != null && Math.abs(b.x() - light[0]) + Math.abs(b.y() - light[1]) + Math.abs(b.z() - light[2]) < 3) {
                continue;
            }
            double d = far(p, b.x(), b.y(), b.z());
            // Near enough the trees round it shine, whatever is between.
            if (d < Senses.shows(b.far(), day) && !other.along() && (d < b.far() * 1.2 || play.town.folk.sees(p.x(), p.y() + 1.6, p.z(), b.x(), b.y() + 0.4, b.z()))) {
                light = new double[]{b.x(), b.y(), b.z()};
                again = 0;
                minds(light, false);
                return;
            }
        }
    }

    private void minds(double[] where, boolean huge) {
        boolean same = at != null && Math.hypot(where[0] - at[0], where[2] - at[2]) < 5;
        if (left <= 0) {
            again = same ? again + 1 : 0;
            minds = 0;
        }
        if (again > 2 && !huge || minds > 40) {
            return;
        }
        if (other.along() && !huge) {
            if (play.air.age() < shushed + 30) {
                return;
            }
            shushed = play.air.age();
            self.says(other.says("Shh. Did you hear that?", "Listen. Over there.", "Hold on. That wasn't us."));
        }
        at = where;
        this.huge = huge;
        left = other.along() ? 2.6f : huge ? 9 : goes() ? 24 : 7;
    }

    /** Whether they go and see what it was. Whoever is after something does, and whoever is glad of company; the wary would rather not know. */
    private boolean goes() {
        return !other.along() && (other.bad() || (other.who.temper() == Who.Temper.FRIEND || other.who.temper() == Who.Temper.FALSE) && other.who.rank() > 0);
    }

    // ------------------------------------------------------------------ what they do about it

    /** They stop, get low and listen; and then go and look, quietly, or go the other way. */
    void attends(float dt) {
        minds += dt;
        Person p = self.person();
        double d = Math.hypot(at[0] - p.x(), at[2] - p.z());
        if (minds > 2.5f && !huge && goes() && d > 9) {
            other.walk(at[0], at[1], at[2], 8, false, dt);
            return;
        }
        if (minds > 2.5f && (huge || other.who.temper() == Who.Temper.WARY) && d < 24 && other.who.temper() != Who.Temper.NEEDY) {
            other.walk(p.x() + (p.x() - at[0]) / Math.max(1, d) * 10, p.y(), p.z() + (p.z() - at[2]) / Math.max(1, d) * 10, 3, false, dt);
            return;
        }
        if (goes() && d <= 9) {
            left = Math.min(left, 6); // there is nobody, or they would have seen them
        }
        other.stands(dt);
        self.stands(d <= 9 && minds > 2.5f ? Pose.LOOKS_OUT : Pose.CROUCHES);
        self.faces(at[0], at[2], dt);
    }

    private static double far(Person p, double x, double y, double z) {
        double dx = p.x() - x;
        double dy = p.y() + 1.5 - y;
        double dz = p.z() - z;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
