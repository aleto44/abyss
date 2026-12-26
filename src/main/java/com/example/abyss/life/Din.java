package com.example.abyss.life;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * What the island's people and what they work would sound like: {@link Life} shows it everyone near as it draws them, and it
 * tells an {@link Ear} when a hammer falls, a foot comes down, a car runs. When that is comes out of the same numbers that move
 * their arms ({@link Actor}). It makes no sound itself, and with no ear it does nothing.
 */
public final class Din {

    /** What is heard of a person, each time it happens. */
    public enum Work {STEP, VOICE, HAMMER, SAW, CHOP, SCRAPE, DIG,
        /** A lamp is lit, and somebody asleep breathes. */
        KINDLE, SNORE}

    /** What an animal of the island's top calls ({@link Calls}), and wings that clap as one gets away. */
    public enum Call {GOAT, SHEEP, HEN, HEN_SCARED, DOG, CAT, CAT_SCARED, GULL, SWALLOW, BONEDROPPER, WINGS}

    /** What goes on for as long as it moves. */
    public enum Engine {LIFT, ROPEWAY, CAPSTAN, WINDLASS, SAW_PIT, BELLOWS, CART, SHIP}

    public interface Ear {
        /** Someone has just done something, once. */
        void did(Work work, double x, double y, double z);

        /** The foot of somebody comes down who minds how: {@code loud} is 1 at a run. */
        default void treads(double x, double y, double z, float loud) {
            did(Work.STEP, x, y, z);
        }

        /** Something that moves, every frame it is near: {@code speed} is 0 to 1 of as fast as it goes. */
        void runs(Engine engine, int which, double x, double y, double z, float speed);

        /** A fire that crackles, every frame it is near: {@code big} is 0 to 1. */
        default void burns(int which, double x, double y, double z, float big) {
        }

        /** A bell is rung, for the day's work or for the night's. */
        default void bell(double x, double y, double z) {
        }

        /** An animal calls, once; {@code size} is how big it is, 1 being usual for its kind. */
        default void calls(Call call, double x, double y, double z, float size) {
        }

        /** Someone is there, every frame they are near. */
        void person(double x, double y, double z);
    }

    /** People and machines further away than this are not told of, in blocks. */
    private static final double PEOPLE = 90;
    private static final double MACHINES = 170;

    private Ear ear;

    /** Where a machine was the last time. */
    private static final class Was {
        final int number;
        double x;
        double y;
        double z;
        double yaw;
        double tilt;
        float speed;
        boolean known;

        Was(int number) {
            this.number = number;
        }
    }

    private final Map<Mover, Was> machines = new IdentityHashMap<>();

    /** Who is told from now on; null for nobody. */
    public void setEar(Ear ear) {
        this.ear = ear;
    }

    void person(Person p, Timeline.Moment m, double away2) {
        if (ear == null || away2 > PEOPLE * PEOPLE) {
            return;
        }
        ear.person(m.x, m.y, m.z);
        beat(p, m.doing, m.since, m.step, m.pace, m.x, m.y, m.z);
    }

    /** The same for somebody who is off their day. */
    void person(Person p, Stance s, double x, double y, double z, double away2) {
        if (ear == null || away2 > PEOPLE * PEOPLE) {
            return;
        }
        ear.person(x, y, z);
        beat(p, s.doing == null ? Actor.Doing.WALK : s.doing, s.t, s.step, s.pace, x, y, z);
    }

    /** Somebody asleep: only heard close by. */
    void sleeper(Person p, Timeline.Moment m, double away2) {
        if (ear != null && away2 < 14 * 14) {
            beat(p, Actor.Doing.SLEEP, m.since + (p.id.hashCode() & 63), 0, 0, m.x, m.y, m.z);
        }
    }

    boolean heeds() {
        return ear != null;
    }

    void burns(int which, double x, double y, double z, float big) {
        ear.burns(which, x, y, z, big);
    }

    void bell(double x, double y, double z) {
        ear.bell(x, y, z);
    }

    void calls(Call call, double x, double y, double z, float size) {
        if (call != null && ear != null) {
            ear.calls(call, x, y, z, size);
        }
    }

    private void beat(Person p, Actor.Doing doing, float since, float step, float pace, double x, double y, double z) {
        Work w = work(doing);
        long now = w == null || w == Work.STEP && pace < 0.1f ? 0 : beats(doing, since, step) * 16 + w.ordinal() + 1;
        // One more of the same is one that has just happened; anything else is a new thing begun.
        boolean struck = now != 0 && now > p.beat && Math.floorMod(p.beat, 16) == Math.floorMod(now, 16);
        p.beat = now;
        if (struck && w == Work.STEP && p.mind != null) {
            Stance s = p.soul.stance;
            ear.treads(x, y, z, Senses.steps(Math.hypot(s.vx, s.vz), s.low > 0.5f) / Senses.steps(9));
        } else if (struck) {
            ear.did(w, x, y + (w == Work.STEP ? 0 : 1.2), z);
        }
    }

    static Work work(Actor.Doing doing) {
        return switch (doing) {
            case WALK, PUSH, HAUL -> Work.STEP;
            case TALK, PRAY, WAVE -> Work.VOICE;
            case HAMMER, NAIL -> Work.HAMMER;
            case SAW -> Work.SAW;
            case CHOP, CLEAVE, THRESH -> Work.CHOP;
            case PLANE, SCRAPE, SCRUB, SWEEP -> Work.SCRAPE;
            case HOE, PICK -> Work.DIG;
            case LIGHT -> Work.KINDLE;
            case SLEEP -> Work.SNORE;
            default -> null;
        };
    }

    /** How many times it has been heard since they began: the rhythm is {@link Actor}'s, and it is heard where the stroke ends. */
    static long beats(Actor.Doing doing, float t, float step) {
        return (long) Math.floor(switch (doing) {
            // Twice in a stride, as each foot is set down in front.
            case WALK, PUSH, HAUL -> step / Math.PI - 0.5;
            case TALK, PRAY, WAVE -> t * 0.41;
            case HAMMER -> t * 0.75 - 0.82;
            case NAIL -> t * 0.9 - 0.77;
            case CHOP -> t * 0.55 - 0.72;
            case CLEAVE -> t * 0.8 - 0.72;
            case THRESH -> t * 0.6 - 0.72;
            // To and fro: once for each way there.
            case SAW, PLANE, SCRUB -> t * 3.4 / (2 * Math.PI) + 0.25;
            case SCRAPE -> t * 2.6 / (2 * Math.PI) + 0.25;
            case SWEEP -> t * 2.8 / (2 * Math.PI) + 0.25;
            // Down again after the top.
            case HOE -> t * 2 / (2 * Math.PI) - 0.5;
            case PICK -> t * 2.4 / (2 * Math.PI) - 0.75;
            // Once, as the flame takes; and with each breath, slow.
            case LIGHT -> t < 0.9f ? 0 : 1;
            case SLEEP -> t * 1.4 / (2 * Math.PI);
            default -> 0;
        });
    }

    void machine(Mover m, Mover.Pose at, double away2, float dt) {
        Engine e = ear == null || away2 > MACHINES * MACHINES ? null : engine(m);
        if (e == null) {
            return;
        }
        Was w = machines.computeIfAbsent(m, k -> new Was(machines.size()));
        if (w.known && dt > 0) {
            double moved = Math.sqrt((at.x - w.x) * (at.x - w.x) + (at.y - w.y) * (at.y - w.y) + (at.z - w.z) * (at.z - w.z));
            double turned = Math.abs(Math.IEEEremainder(at.yaw - w.yaw, 2 * Math.PI)) + Math.abs(Math.IEEEremainder(at.tilt - w.tilt, 2 * Math.PI));
            double fast = switch (e) {
                case LIFT, ROPEWAY, CART -> moved / 1.2;
                case SHIP -> dt;
                case SAW_PIT -> moved * 1.5;
                case CAPSTAN -> turned / 0.4;
                case WINDLASS -> turned / 0.8;
                case BELLOWS -> turned / 0.2;
            } / dt;
            w.speed += (float) ((Math.min(1, fast) - w.speed) * Math.min(1, dt * 6));
        }
        w.known = true;
        w.x = at.x;
        w.y = at.y;
        w.z = at.z;
        w.yaw = at.yaw;
        w.tilt = at.tilt;
        ear.runs(e, w.number, at.x, at.y, at.z, w.speed);
    }

    static Engine engine(Mover m) {
        return switch (m) {
            case Machines.Car c -> Engine.LIFT;
            case Machines.RopeCrate c -> Engine.ROPEWAY;
            case Machines.Bars b -> Engine.CAPSTAN;
            case Machines.Windlass w -> Engine.WINDLASS;
            case Machines.PitSaw s -> Engine.SAW_PIT;
            case Machines.Bellows b -> Engine.BELLOWS;
            case Machines.Cart c -> Engine.CART;
            case Ships.Ship s -> Engine.SHIP;
            default -> null;
        };
    }
}
