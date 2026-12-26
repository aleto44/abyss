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
 * The stump. In any light it is the lower end of a broken tree, bark and all, and does nothing whatever. In the dark it opens, and it is a bird as tall as a
 * delver, nearly all of it mouth, which comes to whatever it can hear and makes no sound itself. Whoever keeps a light on it is safe, and whoever makes no noise
 * is not found; but it will stand there a while, right before them, and listen.
 */
final class Stump extends Mob {

    private static final Figure FIGURE = Bodies.stump();
    private final Rig rig = new Rig(FIGURE, Bodies.ON_STUMP);
    /** It moves only where it is darker than this. */
    static final float LIT = 0.17f;

    private enum Does {STANDS, COMES, LISTENS, GAPES, BITES, OFF}

    private Does does = Does.STANDS;
    private float left;
    private float asks;
    private double toX;
    private double toZ;
    private float shut = 1;
    private float wantsShut = 1;
    private float gapes;
    private boolean lit = true;
    private float cools;
    private Quarry prey;
    private double heardAt = -99;
    private float leans;
    private final Gait gait;
    private final float scale;
    private boolean met;
    /** How often it came while somebody had seen it standing elsewhere. */
    private double seenX;
    private double seenZ;
    private boolean seen;

    Stump(Pit pit, Home home, int slot) {
        super(pit, home, slot);
        scale = Bodies.UNIT * 1.12f * size;
        gait = new Gait(Bodies.STUMP_FOOT_X * scale, Bodies.STUMP_FOOT_Z * scale, 0, -Bodies.STUMP_FOOT_X * scale, Bodies.STUMP_FOOT_Z * scale, 1);
    }

    @Override
    Creature creature() {
        return Creature.STUMP;
    }

    @Override
    float tough() {
        return 150;
    }

    @Override
    float weight() {
        return 2.2f;
    }

    @Override
    float wide() {
        return 0.45f;
    }

    @Override
    double apart() {
        return 1.15;
    }

    @Override
    float tall() {
        return 2.2f;
    }

    @Override
    float reach() {
        return 2.8f;
    }

    @Override
    double turns() {
        return 4.5;
    }

    @Override
    void live(float dt) {
        left -= dt;
        cools -= dt;
        asks -= dt;
        if (asks <= 0) {
            asks = 0.1f;
            lit = pit.keeper.lit(x, y + 0.4, z) > LIT;
            if (lit) {
                shownTo();
            }
        }
        if (does != Does.BITES) {
            shut = Math.clamp(shut + (wantsShut > shut ? dt * 4.5f : -dt * 1.8f), 0f, 1f);
        }
        if (lit && does != Does.BITES && !(does == Does.OFF && hurt > 0)) {
            // Whatever it was about, it is a stump now.
            stand();
            vx = vz = 0;
            wantsShut = 1;
            gapes = Math.max(0, gapes - dt * 6);
            if (does != Does.STANDS) {
                does = Does.STANDS;
                left = 1.4f;
            }
            return;
        }
        listens();
        switch (does) {
            case STANDS -> {
                stand();
                wantsShut = 1;
                if (prey != null && left <= 0) {
                    does = Does.COMES;
                    left = 40;
                    stuckFor = 0;
                    if (random.nextInt(2) == 0) {
                        pit.sound(Sound.STUMP_CREAK, this, 0.7f, 0.9f + random.nextFloat() * 0.2f);
                    }
                }
            }
            case COMES -> {
                wantsShut = 0.55f;
                boolean fresh = pit.age - heardAt < 1.5;
                go(toX, toZ, fresh ? 4 : 2.9f);
                Quarry q = nearest(2.3);
                if (q != null && fresh && !q.hidden() && cools <= 0) {
                    gape(q);
                } else if (away(toX, toZ) < (fresh ? 1 : 2.4)) {
                    does = Does.LISTENS;
                    left = 5 + random.nextFloat() * 3;
                } else if (left <= 0 || stuckFor > 1) {
                    home();
                }
            }
            case LISTENS -> {
                // It is here because somebody was. It bends down to where they would be.
                stand();
                wantsShut = 0.35f;
                Quarry q = nearest(6);
                if (q != null) {
                    face(q.x() + Math.sin(t * 0.9) * 2, q.z() + Math.cos(t * 0.7) * 2, dt, 1.2);
                    if ((int) (t * 0.5) != (int) ((t - dt) * 0.5)) {
                        pit.sound(Sound.STUMP_BREATH, this, 0.45f, 0.8f);
                    }
                }
                if (pit.age - heardAt < 0.4) {
                    if (q != null && away(q) < 3 && cools <= 0) {
                        gape(q);
                    } else {
                        does = Does.COMES;
                        left = 20;
                    }
                } else if (left <= 0) {
                    home();
                }
            }
            case GAPES -> {
                stand();
                wantsShut = 0;
                gapes = Math.min(1, gapes + dt * 1.7f);
                if (prey == null || !prey.there()) {
                    home();
                    break;
                }
                face(prey.x(), prey.z(), dt, 2.2);
                if (left <= 0) {
                    does = Does.BITES;
                    left = 0.5f;
                    met = false;
                    pushed(prey.x() - x, prey.z() - z, 9);
                    pit.sound(Sound.STUMP_BITE, this, 1, 1);
                }
            }
            case BITES -> {
                gapes = Math.max(0, gapes - dt * 9);
                if (!met && prey != null && prey.there() && away(prey) < 4 && gets(prey, BITE, 0.7) && Math.cos(Math.atan2(prey.z() - z, prey.x() - x) - yaw) > 0.4) {
                    met = true;
                    pit.hit(this, prey, BITE);
                }
                if (left <= 0) {
                    cools = 1.5f;
                    does = met ? Does.LISTENS : Does.COMES;
                    left = 6;
                    prey = null;
                }
            }
            case OFF -> {
                wantsShut = 0.4f;
                gapes = 0;
                go(toX, toZ, hurt > tough() * 0.5f ? 5.4f : 2.3f);
                if (away(toX, toZ) < 1.4 || stuckFor > 1 || left <= 0) {
                    does = Does.STANDS;
                    left = hurt > 0 ? 25 : 6;
                    prey = null;
                }
            }
        }
    }

    /** Whoever sees it stand where it stood not see it stand. */
    private void shownTo() {
        for (Quarry q : pit.quarries) {
            if (q.there() && away(q) < 22 && watched(q, 0.6)) {
                if (seen && Math.hypot(x - seenX, z - seenZ) > 2.5) {
                    q.meets(Creature.STUMP, true);
                }
                seen = true;
                seenX = x;
                seenZ = z;
            }
        }
    }

    private void listens() {
        if (does == Does.GAPES || does == Does.BITES || does == Does.OFF && left > 4) {
            return;
        }
        Pit.Heard h = pit.heard(this, 1.7f, 0);
        if (h != null && h.carries() < Pit.BOOMS && pit.age > deaf && Math.hypot(h.x() - home.x(), h.z() - home.z()) < 60) {
            Quarry q = null;
            for (Quarry o : pit.quarries) {
                if (o.there() && Math.hypot(o.x() - h.x(), o.z() - h.z()) < 4) {
                    q = o;
                }
            }
            toX = h.x();
            toZ = h.z();
            heardAt = pit.age;
            prey = q == null ? nearest(60) : q;
        }
    }

    /** Until when it hears nothing. */
    private double deaf = -99;

    /** It is nearly all ears: it claps shut where it is, and for a while whoever walks by could sing. */
    @Override
    void boom(double fx, double fy, double fz, double d) {
        deaf = pit.age + 24 - d / 7;
        prey = null;
        met = true;
        wantsShut = 1;
        gapes = 0;
        does = Does.STANDS;
        left = (float) (deaf - pit.age);
        stand();
        pit.sound(Sound.STUMP_CREAK, this, 1, 0.75f);
    }

    private void gape(Quarry q) {
        prey = q;
        does = Does.GAPES;
        left = 0.75f;
        pit.sound(Sound.STUMP_BREATH, this, 1, 1);
    }

    private void home() {
        does = Does.OFF;
        prey = null;
        left = 14;
        stuckFor = 0;
        double a = random.nextDouble() * 6.28;
        toX = home.x() + Math.cos(a) * 8;
        toZ = home.z() + Math.sin(a) * 8;
    }

    /** Stays out of what light there is. */
    @Override
    boolean may(double px, double py, double pz) {
        return !pit.glimmers(px, py, pz);
    }

    @Override
    boolean shaken() {
        does = Does.STANDS;
        left = 2;
        prey = null;
        return true;
    }

    @Override
    void struck(Quarry by, float harm) {
        if (shut > 0.8f && does == Does.STANDS && by != null) {
            by.meets(Creature.STUMP, true);
        }
        shut = Math.min(shut, 0.5f);
        if (lit || hurt > tough() * 0.6f) {
            does = Does.OFF;
            left = 9;
            stuckFor = 0;
            double a = by == null ? yaw + 3 : Math.atan2(z - by.z(), x - by.x());
            toX = x + Math.cos(a) * 24;
            toZ = z + Math.sin(a) * 24;
        } else if (by != null && does != Does.GAPES && does != Does.BITES) {
            prey = by;
            heardAt = pit.age;
            toX = by.x();
            toZ = by.z();
            does = Does.COMES;
            left = 10;
        }
    }

    @Override
    void follows(float dt) {
        double speed = Math.hypot(vx, vz);
        if (falls || dead) {
            gait.hang(x, y, z, yaw, 0, dt);
        } else {
            gait.tick(pit.world, x, y, z, yaw, vx, vz, dt, 1.5f, 0.22f);
        }
        leans += ((float) Math.min(0.55, speed * 0.13) + (does == Does.LISTENS ? 0.4f + 0.12f * (float) Math.sin(t * 0.8) : 0) - leans) * Math.min(1, dt * 4);
    }

    @Override
    public void dies(Quarry by) {
        shut = 0.3f;
    }

    @Override
    Sound voice() {
        return Sound.STUMP_CREAK;
    }

    @Override
    int[] crumbs() {
        return Bits.BARK;
    }

    @Override
    List<Item> leaves() {
        return List.of(one(Kind.STUMP_FEATHER).times(2));
    }

    @Override
    String taking() {
        return "pull out its feathers";
    }

    @Override
    String doing() {
        return does.name();
    }

    @Override
    boolean hunts() {
        return does == Does.COMES || does == Does.LISTENS || does == Does.GAPES || does == Does.BITES;
    }

    @Override
    Figure figure() {
        return FIGURE;
    }

    @Override
    int[] coat() {
        return FIGURE.colours();
    }

    @Override
    Rig pose(double cx, double cy, double cz, float alpha) {
        float px = (float) (mix(wasX, x, alpha) - cx);
        float py = (float) (mix(wasY, y, alpha) - cy);
        float pz = (float) (mix(wasZ, z, alpha) - cz);
        float o = 1 - shut;
        float e = o * o * (3 - 2 * o);
        double a = turned(wasYaw, yaw, alpha);
        float walk = (float) Math.min(1, Math.hypot(vx, vz) / 3) * (dead ? 0 : 1);
        var b = rig.at[0].stand(px, py, pz, (float) a, scale);
        fallen(b, 30).move(0, 30 + e * 2 + walk * 1.2f * (float) Math.sin(t * 9), 0).pitch(leans * (0.35f + 0.65f * e) - gapes * 0.25f - flinch * 0.6f);
        // Shut, its head is down between its shoulders, under the broken edge.
        float bend = does == Does.LISTENS ? 0.35f : 0;
        rig.joint(Bodies.STUMP_HEAD).move(0, -9 * (1 - e) + 3 * e, -5 * (1 - e) + 3 * e).turn(does == Does.LISTENS ? 0.5f * (float) Math.sin(t * 0.63) : 0)
                .pitch(-0.1f * e - gapes * 0.75f + bend).roll(does == Does.LISTENS ? 0.45f * (float) Math.sin(t * 0.41) : 0).scale(0.72f + 0.28f * e);
        rig.joint(Bodies.STUMP_JAW).pitch(gapes * 1.15f + 0.12f * e);
        float flap = walk * 0.12f * (float) Math.sin(t * 9 + 1);
        for (int k = 0; k < 2; k++) {
            int s = k == 0 ? 1 : -1;
            float spread = e * 1.05f + gapes * 0.75f + flap;
            rig.joint(Bodies.WING + k).turn(s * spread).roll(-s * e * 0.1f).pitch(e * 0.08f);
        }
        float c = (float) Math.cos(a);
        float sn = (float) Math.sin(a);
        for (int k = 0; k < 2; k++) {
            int s = k == 0 ? 1 : -1;
            double[] f = gait.foot(k, alpha);
            float[] sole = {s * Bodies.STUMP_FOOT_X, 1.6f, 1};
            float tx = (float) (f[0] - cx) - c * 4 * scale;
            float tz = (float) (f[2] - cz) - sn * 4 * scale;
            float ty = (float) (f[1] - cy) + 1.6f * scale;
            if (dead) {
                float[] w = rig.where(0, sole[0], 4, 8);
                tx = w[0];
                ty = w[1];
                tz = w[2];
            }
            rig.reach(Bodies.STUMP_LEG + k * 2, Bodies.STUMP_LEG + k * 2 + 1, sole, tx, ty, tz, 0, 0, -1);
        }
        return rig;
    }

    @Override
    float[] eyes(Rig r) {
        return null; // they shine by themselves, and only when it is open
    }

    // ------------------------------------------------------------------ being fought: see Hurtable

    private static final Attack BITE = new Attack("bite", Cut.Way.POINT, true, Bodies.STUMP_JAW, 1.1f, true, 5, Attack.Stopped.TURNED, true, "That wasn't a stump.");

    /** Bark, but for what it keeps between it: a head, and legs like a bird's. */
    @Override
    public Hide hide(Touch.Spot s) {
        return part(s.joint()) == TRUNK || s.joint() >= Bodies.WING && s.joint() < Bodies.STUMP_LEG ? Hide.HORN : Hide.FLESH;
    }

    @Override
    public int part(int joint) {
        return joint == Bodies.STUMP_HEAD || joint == Bodies.STUMP_JAW ? HEAD : joint >= Bodies.STUMP_LEG ? LEGS + (joint - Bodies.STUMP_LEG) / 2
                : joint >= Bodies.WING ? WINGS + joint - Bodies.WING : TRUNK;
    }

    @Override
    public int[] hangs(int joint) {
        int part = part(joint);
        return part == TRUNK ? null : part == HEAD ? new int[]{Bodies.STUMP_HEAD, Bodies.STUMP_JAW} : part >= WINGS ? new int[]{joint}
                : holds(joint) == 0 ? new int[]{joint, joint + 1} : new int[]{joint};
    }

    @Override
    public int holds(int joint) {
        return joint == Bodies.STUMP_JAW ? Bodies.STUMP_HEAD : joint > Bodies.STUMP_LEG && (joint - Bodies.STUMP_LEG) % 2 == 1 ? joint - 1 : 0;
    }

    @Override
    public void thrown(int part, float left, float ahead, float how) {
        rocked(left, ahead, how);
    }

    @Override
    public void reels() {
        gapes = 0.25f + 0.2f * (float) Math.sin(t * 6);
        rocked((float) Math.sin(t * 5), 0.2f, 0.05f);
    }

    @Override
    public float lame() {
        return limps(2, 0.5f);
    }

    /** With one leg it stands, and is a stump. It has no choice. */
    @Override
    public void maimed(Quarry by) {
        prey = null;
        does = flesh.level(LEGS) > 2 || flesh.level(LEGS + 1) > 2 ? Does.STANDS : Does.OFF;
        left = 9;
        stuckFor = 0;
    }

    @Override
    public boolean knows(Quarry q) {
        return shut < 0.8f || does != Does.STANDS || prey == q; // else it hadn't thought that anybody could tell
    }

    @Override
    public List<Attack> attacks() {
        return List.of(BITE);
    }
}
