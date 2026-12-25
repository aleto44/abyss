package com.example.abyss.mob;

import com.example.abyss.life.Cut;
import com.example.abyss.life.Touch;
import com.example.abyss.life.Hide;
import com.example.abyss.item.Creature;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.life.Figure;
import com.example.abyss.sound.Sound;
import java.util.List;

/**
 * The moss ox: a small herd goes to and fro between where it grazes and where it drinks, morning and evening. It minds nobody who keeps out of its way. Whoever
 * stands in it, or near a calf, sees it stop, snort and paw; then it comes, straight and hard to stop, and cannot turn. A blast sends all of them off.
 */
final class Ox extends Beast {

    private static final Figure FIGURE = Bodies.ox();
    private final Rig rig = new Rig(FIGURE, Bodies.ON_FOUR);
    private static final float[][] SOLES = {{14.6f, 0, 20}, {-14.6f, 0, 20}, {14.6f, 0, -24}, {-14.6f, 0, -24}};
    private static final int[][] COATS = {FIGURE.colours(), FIGURE.dyed(Bodies.FUR_A, 0x5a4a3c, Bodies.FUR_B, 0x41362c), FIGURE.dyed(Bodies.FUR_A, 0x7d5f43, Bodies.FUR_B, 0x634a34)};

    private enum Does {GRAZE, WALK, REST, WARN, CHARGE, DAZED, STAMPEDE}

    private Does does = Does.GRAZE;
    private float left;
    private double toX;
    private double toZ;
    private float asks;
    private float cools;
    private Quarry at;
    private double way;
    private boolean met;
    /** Whose point it ran onto. */
    private Quarry fears;
    private final boolean calf;
    private final int[] coat;
    /** The other end of their way: where they drink, or rest. */
    private final double farX;
    private final double farZ;

    Ox(Pit pit, Home home, int slot) {
        super(pit, home, slot, Bodies.UNIT * (slot == 2 ? 0.48f : slot == 0 ? 1.12f : 1), 14.6f, 20, 0, -14.6f, 20, 2, 14.6f, -24, 3, -14.6f, -24, 1);
        calf = slot == 2;
        coat = COATS[(int) (home.dice(20 + slot) * COATS.length)];
        double a = home.along() + (home.dice(3) < 0.5 ? 0 : Math.PI);
        double d = 20 + home.dice(4) * 14;
        farX = home.x() + Math.cos(a) * d;
        farZ = home.z() + Math.sin(a) * d;
        left = random.nextFloat() * 8;
    }

    @Override
    Creature creature() {
        return Creature.MOSS_OX;
    }

    @Override
    float tough() {
        return calf ? 70 : 260;
    }

    @Override
    float weight() {
        return calf ? 1.6f : 6;
    }

    @Override
    float wide() {
        return calf ? 0.4f : 0.72f;
    }

    @Override
    double apart() {
        return calf ? 1 : 2.1;
    }

    @Override
    float tall() {
        return calf ? 1.1f : 2.3f;
    }

    @Override
    float reach() {
        return 3;
    }

    @Override
    float stride(double speed) {
        return (speed > 3.5 ? 3.2f : 1.8f) * (calf ? 0.55f : 1);
    }

    @Override
    float lift() {
        return 0.2f;
    }

    @Override
    float kneeFront() {
        return 1;
    }

    @Override
    float[][] soles() {
        return SOLES;
    }

    @Override
    double turns() {
        return does == Does.CHARGE ? 0.5 : 2.2;
    }

    /** Whether they are at the far end of their way at this time of the day. */
    private boolean out() {
        return pit.hour > 8 && pit.hour < 18;
    }

    @Override
    void lives(float dt) {
        left -= dt;
        cools -= dt;
        asks -= dt;
        double hx = out() ? farX : home.x();
        double hz = out() ? farZ : home.z();
        switch (does) {
            case GRAZE, REST -> {
                stand();
                wantsDown = does == Does.GRAZE ? 1 : 0.3f;
                wantsLies = does == Does.REST ? 1 : 0;
                if (left <= 0 || does == Does.REST && !pit.night) {
                    double r = random.nextDouble();
                    if (away(hx, hz) > 11 || r < 0.4) {
                        does = Does.WALK;
                        double a = random.nextDouble() * 6.28;
                        toX = hx + Math.cos(a) * random.nextDouble() * 7;
                        toZ = hz + Math.sin(a) * random.nextDouble() * 7;
                        left = 30;
                        stuckFor = 0;
                    } else {
                        does = pit.night && r < 0.85 ? Does.REST : Does.GRAZE;
                        left = 7 + random.nextFloat() * 9;
                    }
                }
            }
            case WALK -> {
                wantsLies = 0;
                wantsDown = 0.18f;
                go(toX, toZ, calf ? 1.7f : 1.35f);
                if (away(toX, toZ) < 1.5 || stuckFor > 1 || left <= 0) {
                    does = Does.GRAZE;
                    left = 6 + random.nextFloat() * 9;
                }
            }
            case WARN -> {
                stand();
                wantsLies = 0;
                wantsDown = 0.62f;
                if (at == null || !at.there()) {
                    does = Does.GRAZE;
                    break;
                }
                face(at.x(), at.z(), dt, 2.4);
                double d = away(at);
                if (d > 11) {
                    does = Does.GRAZE; // that was all it wanted
                    left = 2;
                    cools = 3;
                } else if (left <= 0) {
                    does = Does.CHARGE;
                    left = 2.1f;
                    met = false;
                    way = yaw;
                    pit.sound(Sound.OX_LOW, this, 1, 1.25f);
                    shows(Creature.MOSS_OX);
                }
            }
            case CHARGE -> {
                wantsDown = 0.66f;
                go(x + Math.cos(way) * 6, z + Math.sin(way) * 6, 9);
                if (at != null && at.there() && !met && away(at) < 5 && ahead(at) && gets(at, CHARGE, 0.9 + wide())) {
                    met = true;
                    pit.hit(this, at, CHARGE);
                }
                rams();
                // Something solid ends it, and it needs a moment.
                boolean wall = pit.blocked(x + Math.cos(way) * 2, y + 1.2, z + Math.sin(way) * 2);
                if (wall && Math.hypot(vx, vz) > 3) {
                    does = Does.DAZED;
                    left = 2.8f;
                    vx = vz = 0;
                    pit.sound(Sound.THUD, this, 1, 0.8f);
                    pit.bits.burst(x + Math.cos(way) * 1.9, y + 1.2, z + Math.sin(way) * 1.9, Bits.DUST, 20, 3, random);
                } else if (left <= 0 || !free(way, 1.6) && Math.hypot(vx, vz) < 1.5) {
                    does = Does.GRAZE;
                    left = 3;
                    cools = 4;
                    stand();
                }
            }
            case DAZED -> {
                stand();
                wantsDown = 0.4f + 0.12f * (float) Math.sin(t * 3);
                wantsLooks = 0.4f * (float) Math.sin(t * 2.3);
                if (left <= 0) {
                    does = Does.GRAZE;
                    regardsNothing();
                    cools = 5;
                    if (fears != null) {
                        flees(fears);
                        cools = 20;
                        fears = null;
                    }
                }
            }
            case STAMPEDE -> {
                wantsLies = 0;
                wantsDown = 0.3f;
                go(toX, toZ, 7.2f);
                for (Quarry q : pit.quarries) {
                    if (q.there() && !met && away(q) < 1.7 + wide() && ahead(q) && (gets(q, CHARGE, 0.9 + wide()) || gets(q, TRAMPLE, 0))) {
                        met = true;
                        pit.hit(this, q, TRAMPLE);
                    }
                }
                if (left <= 0 || stuckFor > 0 || away(toX, toZ) < 2) {
                    does = Does.WALK;
                    left = 20;
                }
            }
        }
        if (asks <= 0) {
            asks = 0.25f;
            minds();
        }
    }

    private boolean ahead(Quarry q) {
        return Math.cos(Math.atan2(q.z() - z, q.x() - x) - yaw) > 0.55;
    }

    /** Whatever else stands before it goes over. */
    private void rams() {
        for (Mob m : pit.near(this, 2.2)) {
            if (!(m instanceof Ox) && !m.dead && Math.cos(Math.atan2(m.z - z, m.x - x) - yaw) > 0.4 && m.flinch <= 0) {
                m.hurt(45, Math.cos(yaw), Math.sin(yaw), null);
            }
        }
    }

    private void minds() {
        if (does == Does.CHARGE || does == Does.WARN || does == Does.DAZED) {
            return;
        }
        Pit.Heard h = pit.heard(this, 1, 45);
        if (h != null) {
            stampede(h.x(), h.z());
            return;
        }
        if (calf || cools > 0 || does == Does.STAMPEDE) {
            return;
        }
        Quarry q = nearest(20);
        regardsNothing();
        if (q == null || !sees(q, 20, 0.35f)) {
            return;
        }
        double d = away(q);
        boolean before = does == Does.WALK && d < 8 && Math.cos(Math.atan2(q.z() - z, q.x() - x) - yaw) > 0.75;
        boolean calves = false;
        for (Mob m : pit.of(home)) {
            calves |= m instanceof Ox o && o.calf && !o.dead && o.away(q) < 5.5;
        }
        if (d < 4.2 || before || calves && d < 14) {
            warn(q);
        } else {
            regards(q);
        }
    }

    private void warn(Quarry q) {
        at = q;
        does = Does.WARN;
        left = 1.9f;
        pit.sound(Sound.OX_SNORT, this, 1, 0.95f);
        q.meets(Creature.MOSS_OX, false);
    }

    /** Straight away from a spear, where there is ground for it, and never over whoever holds it. */
    private void flees(Quarry q) {
        stampede(q.x(), q.z());
        double a = Math.atan2(z - q.z(), x - q.x());
        if (free(a, 5)) {
            toX = x + Math.cos(a) * 24;
            toZ = z + Math.sin(a) * 24;
        }
        met = true;
        cools = 20;
    }

    private void stampede(double fx, double fz) {
        does = Does.STAMPEDE;
        met = false;
        left = 7;
        stuckFor = 0;
        double a = home.along();
        double s = Math.cos(Math.atan2(z - fz, x - fx) - a) > 0 ? 1 : -1;
        toX = x + Math.cos(a) * s * 32;
        toZ = z + Math.sin(a) * s * 32;
        if (!calf) {
            pit.sound(Sound.OX_LOW, this, 1, 1.35f);
        }
    }

    @Override
    boolean covets() {
        return true;
    }

    @Override
    boolean shaken() {
        does = Does.GRAZE;
        left = 2;
        return true;
    }

    @Override
    void struck(Quarry by, float harm) {
        if (hurt > tough() * 0.7f || calf) {
            stampede(by == null ? x : by.x(), by == null ? z : by.z());
        } else if (by != null && does != Does.CHARGE && does != Does.DAZED) {
            warn(by);
            left = 1.1f;
        }
        for (Mob m : pit.of(home)) {
            if (m instanceof Ox o && o != this && by != null && !o.dead && !o.calf && o.does != Does.CHARGE && o.away(by) < 16) {
                o.warn(by);
                o.left += 0.5f + o.slot * 0.7f;
            }
        }
    }

    @Override
    void steps(int feet, double speed) {
        Quarry q = nearest(32);
        if (q != null && !calf) {
            pit.sound(Sound.OX_STEP, this, speed > 3 ? 1 : 0.45f, 0.9f + random.nextFloat() * 0.15f);
            if (speed > 3) {
                pit.bits.burst(x, y + 0.1, z, Bits.DUST, 3, 1.6f, random);
            }
        }
    }

    @Override
    Sound voice() {
        return Sound.OX_LOW;
    }

    @Override
    int[] crumbs() {
        return Bits.LEAF;
    }

    @Override
    List<Item> leaves() {
        return calf ? List.of(one(Kind.HIDE)) : List.of(one(Kind.HIDE), one(Kind.HIDE), one(Kind.MEAT));
    }

    @Override
    String taking() {
        return "take hide and meat";
    }

    @Override
    String doing() {
        return does.name();
    }

    @Override
    Figure figure() {
        return FIGURE;
    }

    @Override
    int[] coat() {
        return coat;
    }

    @Override
    Rig pose(double cx, double cy, double cz, float alpha) {
        body(rig, cx, cy, cz, alpha);
        float paw = does == Does.WARN ? 0.06f * (float) Math.sin(t * 11) : 0;
        float chew = does == Does.GRAZE && down > 0.8f ? 0.05f * (float) Math.sin(t * 3.1) : 0;
        rig.joint(Bodies.NECK).turn(looks * 0.5f).pitch(down * 0.62f - 0.12f + paw);
        rig.joint(Bodies.HEAD).turn(looks * 0.4f).pitch(does == Does.CHARGE || does == Does.WARN ? 0.45f : chew + 0.05f);
        rig.joint(Bodies.TAIL).roll(t % 9 < 1.6f ? 0.5f * (float) Math.sin(t * 6) : 0.05f * (float) Math.sin(t)).pitch(does == Does.CHARGE ? -0.8f : 0);
        return rig;
    }

    @Override
    float[] eyes(Rig r) {
        float[] a = r.where(Bodies.HEAD, 10.4f, 35.4f, 56);
        float[] b = r.where(Bodies.HEAD, -10.4f, 35.4f, 56);
        return new float[]{a[0], a[1], a[2], b[0], b[1], b[2]};
    }

    // ------------------------------------------------------------------ being fought: see Hurtable

    private static final Attack CHARGE = new Attack("charge", Cut.Way.WEIGHT, false, Bodies.HEAD, 1.15f, true, 10, Attack.Stopped.SLOWED, true, "A moss ox ran you down.");
    private static final Attack TRAMPLE = new Attack("trample", Cut.Way.WEIGHT, false, Bodies.BODY, 0.8f, true, 7, Attack.Stopped.SLOWED, true, "You were trampled.");

    @Override
    public Hide hide(Touch.Spot s) {
        return looks(s, Bodies.HORN) ? Hide.HORN : part(s.joint()) == TRUNK ? Hide.THICK : Hide.FUR;
    }

    @Override
    public void maimed(Quarry by) {
        // It doesn't charge on three legs: it goes, and the others with it.
        stampede(by == null ? x : by.x(), by == null ? z : by.z());
    }

    @Override
    public void dies(Quarry by) {
    }

    @Override
    public boolean knows(Quarry q) {
        return at == q || does == Does.WARN || does == Does.CHARGE || does == Does.STAMPEDE || does == Does.DAZED;
    }

    @Override
    public List<Attack> attacks() {
        return List.of(CHARGE, TRAMPLE);
    }

    /** It ran onto a point it couldn't run through: for a moment it stands there, and then it wants no more of that, and neither do the others. */
    @Override
    void halted(Quarry by) {
        does = Does.DAZED;
        left = 1.1f;
        vx = vz = 0;
        fears = by;
        for (Mob m : pit.of(home)) {
            if (m instanceof Ox o && o != this && !o.dead && o.does != Does.DAZED) {
                o.flees(by);
            }
        }
    }
}
