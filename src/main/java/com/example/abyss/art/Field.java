package com.example.abyss.art;

import com.example.abyss.item.Item;
import com.example.abyss.life.Cut;
import com.example.abyss.life.Strewn;
import com.example.abyss.life.Touch;
import com.example.abyss.life.Weapon;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.World;
import com.example.abyss.world.power.Powers;

import java.util.Collection;
import java.util.List;

/** The world as an artifact finds it: who is where, what is in the way, and how a blow lands. The one there is: {@code play/Arts}. */
public interface Field {

    World world();

    Powers powers();

    /** The world's age in seconds. */
    double age();

    /** Loose cubes: blood, sparks, embers. */
    Strewn strewn();

    /** Everybody near a place, dead or alive. */
    List<Being> near(double x, double y, double z, double within);

    /** Who is there along a line, how far, and at which of their joints. */
    record Met(Being who, double far, Touch.Spot spot, Object in) {
    }

    /** The first of them along a line of length one but those in {@code not}; or null. */
    Met touch(double x, double y, double z, float[] ray, double far, Collection<Object> not);

    /** How far it is along a line to the first wall, tree or door: {@code far} for none. */
    double free(double x, double y, double z, float[] ray, double far);

    /** Whose raised weapon is in the way along a line, and how far: null for none. */
    Met steel(double x, double y, double z, float[] ray, double far, double wide);

    /**
     * What something hits with.
     *
     * @param more  how many times as hard as such a blow is
     * @param flew  whether it came by itself, and wasn't in anybody's hand
     */
    record Blow(Weapon with, boolean heavy, boolean stab, float force, float more, boolean flew) {

        public static Blow quick(Weapon w) {
            return new Blow(w, false, false, 1, 1, true);
        }

        public static Blow heavy(Weapon w, float more) {
            return new Blow(w, true, false, 1, more, true);
        }
    }

    /**
     * A blow lands on somebody, by the rules of any other: where it met them, against what they wear, seen and heard.
     *
     * @param by    whose doing it is, or null for nobody's
     * @param moves the way it goes there
     * @return what became of it
     */
    Cut lands(User by, Blow b, Met on, double x, double y, double z, float[] ray, float[] moves);

    /** What somebody holds up takes a blow. */
    void parried(User by, Met on, float[] moves, boolean heavy);

    /** What somebody holds up, or fights with, is in two. */
    void parts(User by, Being whose, double x, double y, double z);

    /** Breaks a round piece out of rock, walls or whatever stands there, and lets fall what hung on it. How many quarter cubes went. */
    int breaks(User by, double x, double y, double z, double r, float[] push);

    /** Everything in a round beam so thick is gone, for good: rock and wood, what was built, what lies there, and nothing ever grows over it. */
    void unmakes(double x, double y, double z, float[] ray, double from, double to, double r);

    /** Sets light to what burns there: leaves, dry wood, cloth. Whether anything does. */
    boolean ignites(double x, double y, double z);

    /** What lies loose near a place, or null; and takes it from there. */
    com.example.abyss.item.Loose lying(double x, double y, double z, double within);

    boolean takes(com.example.abyss.item.Loose l);

    /** A thing flew into something, there, the way of (vx, vy, vz): it stays in what is soft enough, and else falls down. */
    void ends(Item i, double x, double y, double z, double vx, double vy, double vz);

    /** A blast by whatever name: hurts who is near, and throws them. */
    void blown(double x, double y, double z, double radius);

    /** A wind that was let out there blows on what lies loose, flies or drifts, as far as it has come by now: {@code full} is how strong it is, 0 to 1. */
    void gusts(double x, double y, double z, float[] ray, double front, double full);

    /** Something falls down there. */
    void drop(Item i, double x, double y, double z, double vx, double vy, double vz);

    void heard(Sound s, double x, double y, double z, float loud, float pitch);

    /** Whatever lives near takes fright. */
    void startles(double x, double y, double z, double within);

    /** People near see something nobody has seen before. */
    void wonders(User by, double x, double y, double z, double within);
}
