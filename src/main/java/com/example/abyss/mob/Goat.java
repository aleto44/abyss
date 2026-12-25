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
 * The stairgoat: grazes the ledges by day and lies on them by night, and is off along the rock as soon as somebody comes running or something is loud. Where
 * it goes, one can go. Only one that is driven into a corner turns, puts its head down where everybody can see it, and butts.
 */
final class Goat extends Beast {

    private static final Figure FIGURE = Bodies.goat();
    private final Rig rig = new Rig(FIGURE, Bodies.ON_FOUR);
    private static final float[][] SOLES = {{3.9f, 0.6f, 7}, {-3.9f, 0.6f, 7}, {3.9f, 0.6f, -8}, {-3.9f, 0.6f, -8}};
    private static final int[][] COATS = {FIGURE.colours(), FIGURE.dyed(Bodies.WOOL, 0xb79f7c, Bodies.WOOL2, 0x94795a), FIGURE.dyed(Bodies.WOOL, 0x7a5f47, Bodies.WOOL2, 0x5f4937),
            FIGURE.dyed(Bodies.WOOL, 0xd8d2c8, Bodies.WOOL2, 0x8b8680)};
    private static final float SHY = 7;

    private enum Does {GRAZE, WALK, LOOK, FLEE, LOWER, BUTT, REST}

    private Does does = Does.GRAZE;
    private float left;
    private double toX;
    private double toZ;
    private float asks;
    private float again;
    private final int[] coat;
    private Quarry from;
    private double butX;
    private double butZ;

    Goat(Pit pit, Home home, int slot) {
        super(pit, home, slot, Bodies.UNIT * (slot > 1 && home.dice(40 + slot) < 0.4 ? 0.62f : 1), 3.9f, 7, 0, -3.9f, 7, 1, 3.9f, -8, 1, -3.9f, -8, 0);
        coat = COATS[(int) (home.dice(20 + slot) * COATS.length)];
        left = random.nextFloat() * 5;
    }

    @Override
    Creature creature() {
        return Creature.STAIRGOAT;
    }

    @Override
    float tough() {
        return 46;
    }

    @Override
    float weight() {
        return 1;
    }

    @Override
    float wide() {
        return 0.28f;
    }

    @Override
    double apart() {
        return 0.95;
    }

    @Override
    float tall() {
        return 1.4f;
    }

    @Override
    float reach() {
        return 1.4f;
    }

    @Override
    float stride(double speed) {
        return speed > 3.4 ? 1.9f : 1;
    }

    @Override
    float lift() {
        return does == Does.FLEE ? 0.3f : 0.14f;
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
    int drops() {
        return does == Does.FLEE ? 4 : 2;
    }

    @Override
    double turns() {
        return does == Does.FLEE ? 9 : 4;
    }

    @Override
    void lives(float dt) {
        left -= dt;
        again -= dt;
        asks -= dt;
        if (asks <= 0) {
            asks = 0.2f;
            alarmed();
        }
        boolean night = pit.night;
        switch (does) {
            case FLEE -> {
                go(toX, toZ, 6.6f);
                wantsDown = 0;
                if (away(toX, toZ) < 1.2 || stuckFor > 0) {
                    boolean near = from != null && from.there() && away(from) < 3;
                    if (stuckFor > 0 && near && again <= 0) {
                        does = Does.LOWER;
                        left = 0.8f;
                        stand();
                        pit.keeper.sound(Sound.GOAT_SNORT, x, y + 1, z, 1, 1);
                    } else if (from != null && from.there() && away(from) < 16) {
                        flee(from.x(), from.z(), from);
                    } else {
                        rest();
                    }
                }
                if (left <= 0) {
                    rest();
                }
            }
            case LOWER -> {
                stand();
                wantsDown = 0.8f;
                if (from == null || !from.there() || away(from) > 5) {
                    flee(from == null ? x : from.x(), from == null ? z : from.z(), from);
                } else {
                    face(from.x(), from.z(), dt, 5);
                    if (left <= 0) {
                        does = Does.BUTT;
                        left = 0.55f;
                        butX = x + Math.cos(yaw) * 4;
                        butZ = z + Math.sin(yaw) * 4;
                        pit.sound(Sound.GOAT_BLEAT, this, 1, 0.75f);
                    }
                }
            }
            case BUTT -> {
                wantsDown = 0.8f;
                go(butX, butZ, 7.5f);
                if (from != null && from.there() && away(from) < 1.15 + wide() && gets(from, BUTT, 0.6 + wide())) {
                    pit.hit(this, from, BUTT);
                    left = 0;
                }
                if (left <= 0) {
                    again = 5;
                    flee(from == null ? x : from.x(), from == null ? z : from.z(), from);
                }
            }
            default -> {
                if (night && does != Does.REST && left <= 0 && home.dice(60 + slot) < 0.85) {
                    does = Does.REST;
                } else if (!night && does == Does.REST) {
                    left = 0;
                    does = Does.LOOK;
                }
                if (does == Does.WALK) {
                    go(toX, toZ, 1.1f);
                    if (away(toX, toZ) < 0.6 || stuckFor > 0) {
                        left = 0;
                    }
                } else {
                    stand();
                }
                wantsLies = does == Does.REST ? 1 : 0;
                wantsDown = does == Does.GRAZE ? 1 : does == Does.REST ? 0.25f : 0;
                if (left <= 0 && does != Does.REST) {
                    next();
                }
            }
        }
        if (does != Does.REST) {
            wantsLies = 0;
        }
    }

    private void rest() {
        does = Does.LOOK;
        left = 3 + random.nextFloat() * 3;
        stand();
    }

    private void next() {
        double r = random.nextDouble();
        if (r < 0.35 || away(home.x(), home.z()) > 16) {
            does = Does.WALK;
            double a = random.nextDouble() * 6.28;
            double d = random.nextDouble() * 9;
            toX = home.x() + Math.cos(a) * d;
            toZ = home.z() + Math.sin(a) * d;
            left = 12;
            stuckFor = 0;
        } else if (r < 0.8) {
            does = Does.GRAZE;
            left = 4 + random.nextFloat() * 8;
        } else {
            does = Does.LOOK;
            left = 2 + random.nextFloat() * 4;
            if (random.nextInt(3) == 0) {
                pit.sound(Sound.GOAT_BLEAT, this, 0.7f, 0.9f + random.nextFloat() * 0.3f);
            }
        }
    }

    /** Looks round for what it had better run from. */
    private void alarmed() {
        if (does == Does.LOWER || does == Does.BUTT) {
            return;
        }
        Pit.Heard h = pit.heard(this, 0.8f, 9);
        if (h != null) {
            flee(h.x(), h.z(), nearest(20));
            return;
        }
        Quarry q = nearest(24);
        regardsNothing();
        if (q == null || !sees(q, 24, 0.4f)) {
            return;
        }
        double d = away(q);
        double shy = SHY * (q.speed() > 5.5 ? 1.7 : q.speed() < 2.4 ? 0.6 : 1) * (does == Does.REST ? 0.7 : 1);
        if (d < shy) {
            flee(q.x(), q.z(), q);
        } else if (does != Does.FLEE && d < shy * 2.2) {
            if (does == Does.GRAZE) {
                does = Does.LOOK;
                left = 1.5f;
            }
            regards(q);
        }
    }

    @Override
    void startled(Mob by) {
        if (does != Does.FLEE && does != Does.BUTT) {
            flee(by.x, by.z, null);
        }
    }

    /** Off, along the ledge, whichever way leads off from there; and the others with it. */
    void flee(double fx, double fz, Quarry q) {
        boolean first = does != Does.FLEE;
        does = Does.FLEE;
        from = q;
        double best = -1;
        for (int s = -1; s <= 1; s += 2) {
            for (double far : new double[]{13, 7}) {
                double a = home.along() + (s < 0 ? Math.PI : 0) + (random.nextDouble() - 0.5) * 0.7;
                double tx = x + Math.cos(a) * far;
                double tz = z + Math.sin(a) * far;
                double score = Math.hypot(tx - fx, tz - fz) + (free(a, 2) ? 6 : 0) - Math.max(0, away(home.x(), home.z()) - 40);
                if (score > best) {
                    best = score;
                    toX = tx;
                    toZ = tz;
                }
            }
        }
        left = 4 + random.nextFloat() * 2;
        stuckFor = 0;
        if (first) {
            if (slot == 0 || random.nextInt(3) == 0) {
                pit.sound(Sound.GOAT_BLEAT, this, 1, 1.1f + random.nextFloat() * 0.2f);
            }
            shows(Creature.STAIRGOAT);
            for (Mob m : pit.of(home)) {
                if (m instanceof Goat g && g != this && !g.dead && g.does != Does.FLEE && g.does != Does.LOWER && g.does != Does.BUTT) {
                    g.flee(fx, fz, q);
                }
            }
        }
    }

    @Override
    boolean covets() {
        return true;
    }

    @Override
    boolean shaken() {
        rest();
        return true;
    }

    @Override
    void struck(Quarry by, float harm) {
        if (does != Does.LOWER && does != Does.BUTT) {
            flee(by == null ? x : by.x(), by == null ? z : by.z(), by);
        }
    }

    @Override
    void steps(int feet, double speed) {
        if (speed > 3.4) {
            pit.sound(Sound.GOAT_STEP, this, 0.6f, 0.9f + random.nextFloat() * 0.25f);
        }
    }

    @Override
    Sound voice() {
        return Sound.GOAT_BLEAT;
    }

    @Override
    List<Item> leaves() {
        return List.of(one(Kind.HIDE));
    }

    @Override
    String taking() {
        return "take its hide";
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
        float nod = down * (does == Does.LOWER || does == Does.BUTT ? 1 : 1.5f) - 0.1f + (does == Does.GRAZE && down > 0.8f ? 0.07f * (float) Math.sin(t * 5.2) : 0);
        rig.joint(Bodies.NECK).turn(looks * 0.6f).pitch(nod);
        rig.joint(Bodies.HEAD).turn(looks * 0.5f).pitch(does == Does.LOWER || does == Does.BUTT ? 0.75f : -nod * 0.25f);
        rig.joint(Bodies.TAIL).turn(t % 6 < 0.8f ? 0.6f * (float) Math.sin(t * 24) : 0).pitch(does == Does.FLEE ? -0.9f : 0);
        return rig;
    }

    @Override
    float[] eyes(Rig r) {
        float[] a = r.where(Bodies.HEAD, 3.6f, 42.8f, 21.4f);
        float[] b = r.where(Bodies.HEAD, -3.6f, 42.8f, 21.4f);
        return new float[]{a[0], a[1], a[2], b[0], b[1], b[2]};
    }

    // ------------------------------------------------------------------ being fought: see Hurtable

    private static final Attack BUTT = new Attack("butt", Cut.Way.WEIGHT, false, Bodies.HEAD, 0.45f, false, 4.5f, Attack.Stopped.SLOWED, false, "A cornered goat finished you.");

    @Override
    public Hide hide(Touch.Spot s) {
        return looks(s, Bodies.HORN) ? Hide.HORN : Hide.FUR;
    }

    @Override
    public void maimed(Quarry by) {
        does = Does.GRAZE; // no more butting
        flee(by == null ? x : by.x(), by == null ? z : by.z(), by);
    }

    @Override
    public void dies(Quarry by) {
    }

    @Override
    public boolean knows(Quarry q) {
        return does != Does.GRAZE && does != Does.WALK && does != Does.REST;
    }

    @Override
    public List<Attack> attacks() {
        return List.of(BUTT);
    }
}
