package com.example.abyss.mob;

import com.example.abyss.life.Cut;
import com.example.abyss.life.Touch;
import com.example.abyss.life.Hide;
import com.example.abyss.item.Creature;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Figure;
import com.example.abyss.life.Footing;
import com.example.abyss.sound.Sound;
import java.util.List;

/**
 * The curtain cat: hangs by its tail among the vines and is one of them, but for that it doesn't sway. It hunts with its eyes, and only what isn't looking: once
 * somebody's back is turned under it, it creaks, and comes down. Looked at, it won't. Missed, it goes round behind them and tries again, a few times.
 */
final class Cat extends Beast {

    private static final Figure FIGURE = Bodies.cat();
    private final Rig rig = new Rig(FIGURE, Bodies.ON_CAT);
    private static final float[][] SOLES = {{5.6f, 0, 14}, {-5.6f, 0, 14}, {5.6f, 0, -14}, {-5.6f, 0, -14}};
    private static final int[] OPEN = FIGURE.colours();
    /** Its eyes shut to slits. */
    private static final int[] SHUT = FIGURE.dyed(com.example.abyss.life.Sculpt.glow(0xffe36b, 0.8f), 0x4b4a2a);
    private static final int POUNCES = 3;
    /** From its tail's end to its nose, hanging, in units. */
    private static final float LONG = 100;

    private enum Does {HANG, CREAK, DROP, CROUCH, STALK, WIGGLE, POUNCE, OFF, PROWL, SLEEP}

    private Does does = Does.PROWL;
    private float left;
    private double toX;
    private double toZ;
    private float unseen;
    private float asks;
    private int tried;
    private float cools;
    private Quarry prey;
    private boolean hit;
    /** Where its tail holds on. */
    private double perchX;
    private double perchY;
    private double perchZ;
    private boolean perched;
    private float hangs;

    Cat(Pit pit, Home home, int slot) {
        super(pit, home, slot, Bodies.UNIT * 1.15f, 5.6f, 14, 0, -5.6f, 14, 1, 5.6f, -14, 1, -5.6f, -14, 0);
    }

    @Override
    Creature creature() {
        return Creature.CURTAIN_CAT;
    }

    @Override
    float tough() {
        return 100;
    }

    @Override
    float weight() {
        return 1.1f;
    }

    @Override
    float wide() {
        return 0.32f;
    }

    @Override
    double apart() {
        return 1.2;
    }

    @Override
    float tall() {
        return perched ? 3.2f : 1.2f;
    }

    @Override
    float reach() {
        return 3.6f;
    }

    @Override
    float stride(double speed) {
        return speed > 4 ? 2.6f : 1.2f;
    }

    @Override
    float lift() {
        return 0.12f;
    }

    @Override
    float[][] soles() {
        return SOLES;
    }

    @Override
    int steps() {
        return 2;
    }

    @Override
    int lands() {
        return 17;
    }

    @Override
    int drops() {
        return 4;
    }

    @Override
    double turns() {
        return 7;
    }

    /** Looks for something overhead to hang from, near its home. */
    boolean perch() {
        for (int i = 0; i < 40; i++) {
            double a = random.nextDouble() * 6.28;
            double d = Math.sqrt(random.nextDouble()) * 13;
            double px = home.x() + Math.cos(a) * d;
            double pz = home.z() + Math.sin(a) * d;
            double g = Footing.ground(pit.world, px, y, pz, 4, 6);
            if (Double.isNaN(g)) {
                continue;
            }
            for (int up = 1; up < 17; up++) {
                if (pit.blocked(px, g + up + 0.5, pz)) {
                    if (up >= 6) {
                        perchX = px;
                        perchY = Math.floor(g + up + 0.5);
                        perchZ = pz;
                        hang();
                        return true;
                    }
                    break;
                }
            }
        }
        return false;
    }

    /** It stands on the ground at its home, wherever it hung. */
    void down() {
        perched = wings = false;
        hangs = 0;
        does = Does.PROWL;
        left = 0;
        settle(home.x(), home.y(), home.z(), 2, 4);
    }

    private void hang() {
        does = Does.HANG;
        perched = true;
        wings = true;
        falls = false;
        vx = vy = vz = 0;
        x = wasX = perchX;
        z = wasZ = perchZ;
        y = wasY = perchY - LONG * scale;
        hangs = 1;
        tried = 0;
    }

    @Override
    void lives(float dt) {
        left -= dt;
        cools -= dt;
        asks -= dt;
        switch (does) {
            case HANG -> {
                if (asks <= 0) {
                    asks = 0.1f;
                    watches();
                }
            }
            case CREAK -> {
                // This is the warning. Whoever looks up now is safe.
                if (prey == null || !prey.there()) {
                    does = Does.HANG;
                } else if (watched(prey, 0.8)) {
                    does = Does.HANG;
                    cools = 1.2f;
                    prey.meets(Creature.CURTAIN_CAT, true);
                } else if (left <= 0) {
                    drop();
                }
            }
            case DROP, POUNCE -> {
                hangs = Math.max(0, hangs - dt * 3.5f);
                if (!hit && prey != null && prey.there() && (bites() || does == Does.POUNCE && prey.braces(POUNCE, x, z) > 0 && gets(prey, POUNCE, 0))) {
                    hit = true;
                    pit.hit(this, prey, does == Does.DROP ? DROP : POUNCE);
                }
                if (!falls) {
                    does = Does.CROUCH;
                    left = hit ? 0.7f : 1.5f; // missed: it has to gather itself
                    tried++;
                    stand();
                }
            }
            case CROUCH -> {
                wantsLies = 0.35f;
                stand();
                if (prey != null) {
                    face(prey.x(), prey.z(), dt, 2.5);
                }
                if (left <= 0) {
                    wantsLies = 0;
                    if (prey == null || !prey.there() || tried >= (pit.bold ? 99 : POUNCES) || away(prey) > 30) {
                        off();
                    } else {
                        does = Does.STALK;
                        left = 14;
                        unseen = 0;
                        pit.sound(Sound.CAT_GROWL, this, 0.8f, 1);
                    }
                }
            }
            case STALK -> stalks(dt);
            case WIGGLE -> {
                stand();
                wantsLies = 0.5f;
                face(prey.x(), prey.z(), dt, 9);
                if (!pit.bold && watched(prey, 0.75) && left > 0.15f) {
                    does = Does.STALK; // seen: not now
                    left = 9;
                    unseen = 0;
                } else if (left <= 0) {
                    pounce();
                }
            }
            case OFF -> {
                wantsLies = 0;
                go(toX, toZ, 7.6f);
                if (away(toX, toZ) < 1.5 || stuckFor > 1 || left <= 0) {
                    Quarry q = nearest(18);
                    if (q == null || !watched(q, 0.5)) {
                        cools = 45;
                        if (!perch()) {
                            does = Does.PROWL;
                            left = 0;
                        }
                    } else {
                        off();
                    }
                }
            }
            case PROWL, SLEEP -> prowls(dt);
        }
    }

    /** Hanging there, it looks at what goes by below. */
    private void watches() {
        prey = null;
        Quarry q = nearest(pit.night ? 17 : 13);
        if (q == null || cools > 0 || q.way() == Quarry.Way.WATER) {
            unseen = 0;
            return;
        }
        double flat = Math.hypot(q.x() - x, q.z() - z);
        double under = y - q.y();
        boolean lure = !pit.of(home).isEmpty() && pit.moths(q) > 2; // where the moths gather, there is something to be had
        if (flat > (lure ? 5.5 : 3.6) || under < -1 || under > 12 || !sees(q, 16, lure ? 1 : 0.5f)) {
            unseen = 0;
            return;
        }
        if (watched(q, 0.82)) {
            unseen = 0;
            q.meets(Creature.CURTAIN_CAT, false);
            return;
        }
        unseen += 0.1f;
        if (unseen > 0.4f) {
            prey = q;
            does = Does.CREAK;
            left = 0.85f;
            pit.sound(Sound.CAT_CREAK, this, 1, 0.95f + random.nextFloat() * 0.1f);
            pit.bits.burst(perchX, perchY - 0.3, perchZ, Bits.LEAF, 6, 0.6f, random);
        }
    }

    private void drop() {
        does = Does.DROP;
        perched = false;
        wings = false;
        hit = false;
        double under = Math.max(0.5, y - prey.y() - 0.6);
        double takes = (Math.sqrt(4 + 44 * under) - 2) / 22;
        double lead = 0.75 * prey.speed(); // where they will be, if they just go on
        double lx = (prey.x() - x) / takes + Math.cos(prey.yaw()) * lead;
        double lz = (prey.z() - z) / takes + Math.sin(prey.yaw()) * lead;
        yaw = Math.atan2(lz, lx);
        leap((float) Math.clamp(lx, -9, 9), -2, (float) Math.clamp(lz, -9, 9));
        pit.sound(Sound.CAT_YOWL, this, 0.7f, 1.1f);
    }

    private void pounce() {
        does = Does.POUNCE;
        hit = false;
        wantsLies = 0;
        double d = Math.max(1, Math.hypot(prey.x() - x, prey.z() - z));
        float takes = (float) Math.clamp(d / 11, 0.32, 0.62);
        float up = 11 * takes + (float) Math.clamp(prey.y() - y, -2, 2) / takes;
        double lead = 0.6 * prey.speed();
        double lx = (prey.x() - x) / takes + Math.cos(prey.yaw()) * lead;
        double lz = (prey.z() - z) / takes + Math.sin(prey.yaw()) * lead;
        yaw = Math.atan2(lz, lx);
        leap((float) lx, up, (float) lz);
        pit.sound(Sound.CAT_YOWL, this, 1, 1);
    }

    private boolean bites() {
        double dy = y + 0.6 - prey.y() - 0.9;
        return Math.hypot(prey.x() - x, prey.z() - z) < 1.15 && Math.abs(dy) < 1.5;
    }

    /** Round behind whoever it is after, out of their eyes. */
    private void stalks(float dt) {
        if (prey == null || !prey.there() || left <= 0 || away(prey) > 34 || prey.way() == Quarry.Way.WATER) {
            off();
            return;
        }
        double d = away(prey);
        boolean seen = !pit.bold && watched(prey, 0.5);
        // For practice it comes from wherever it is.
        double behind = pit.bold ? Math.atan2(z - prey.z(), x - prey.x()) + side() * 0.3 : prey.yaw() + Math.PI + side() * (seen ? 0.9 : 0.2);
        double far = seen ? 9 : 5;
        go(prey.x() + Math.cos(behind) * far, prey.z() + Math.sin(behind) * far, seen ? 4.6f : 5.2f);
        wantsLies = 0.22f;
        wantsDown = 0.4f;
        if (seen) {
            unseen = 0;
            if (d < 4) {
                go(x * 2 - prey.x(), z * 2 - prey.z(), 6); // too near for its liking
            }
        } else {
            unseen += dt;
            if (lame() > 0.5f && unseen > 0.7f && d < 7.5 && d > 1.8 && sees(prey, 16, 0.6f)) {
                does = Does.WIGGLE;
                left = 0.75f;
                pit.sound(Sound.CAT_GROWL, this, 0.9f, 1.15f);
            }
        }
        if (stuckFor > 1) {
            off();
        }
    }

    /** Where something went off that it wants to get away from, or null. */
    private double[] from;

    /** It is all nerves: it loses its hold up there, or lets go whoever it was after. */
    @Override
    void boom(double fx, double fy, double fz, double d) {
        if (falls || does == Does.OFF) {
            return;
        }
        from = new double[]{fx, fz};
        cools = 25;
        prey = null;
        if (perched && d < 32) {
            perched = wings = false;
            falls = true;
            hit = true;
            does = Does.DROP;
            pit.sound(Sound.CAT_YOWL, this, 1, 1.35f);
            pit.bits.burst(perchX, perchY - 0.3, perchZ, Bits.LEAF, 9, 1.2f, random);
        } else if (perched) {
            does = Does.HANG;
            from = null;
        } else {
            pit.sound(Sound.CAT_GROWL, this, 0.8f, 1.3f);
            off();
        }
    }

    private void off() {
        does = Does.OFF;
        wantsLies = 0;
        wantsDown = 0.1f;
        left = 8;
        stuckFor = 0;
        double a = prey == null ? random.nextDouble() * 6.28 : Math.atan2(z - prey.z(), x - prey.x()) + (random.nextDouble() - 0.5) * 1.2;
        if (from != null) {
            a = Math.atan2(z - from[1], x - from[0]) + (random.nextDouble() - 0.5) * 0.8;
            from = null;
        }
        toX = x + Math.cos(a) * 20;
        toZ = z + Math.sin(a) * 20;
    }

    /** With nothing to hang from it goes about at night, and sleeps by day. */
    private void prowls(float dt) {
        if (!pit.night) {
            does = Does.SLEEP;
            wantsLies = 1;
            stand();
        } else {
            does = Does.PROWL;
            wantsLies = 0;
            if (left <= 0 || away(toX, toZ) < 1 || stuckFor > 0) {
                left = 12;
                stuckFor = 0;
                double a = random.nextDouble() * 6.28;
                toX = home.x() + Math.cos(a) * 14;
                toZ = home.z() + Math.sin(a) * 14;
            }
            go(toX, toZ, 1.7f);
        }
        if (asks <= 0) {
            asks = 0.25f;
            Quarry q = nearest(18);
            if (q != null && cools <= 0 && sees(q, 15, 0.6f) && away(q) < 13) {
                prey = q;
                tried = 1;
                does = Does.STALK;
                left = 16;
                wantsLies = 0;
                unseen = 0;
                pit.sound(Sound.CAT_GROWL, this, 0.7f, 0.95f);
            }
        }
    }

    @Override
    boolean covets() {
        return true;
    }

    @Override
    boolean shaken() {
        falls |= perched;
        perched = wings = false;
        hangs = 0;
        off();
        return true;
    }

    @Override
    void struck(Quarry by, float harm) {
        if (perched) {
            perched = false;
            wings = false;
            falls = true;
            prey = by;
            does = Does.DROP;
            hit = true;
        } else if (hurt > tough() * 0.55f && !pit.bold) {
            prey = by;
            off();
        } else if (by != null && does != Does.POUNCE) {
            prey = by;
            does = Does.CROUCH;
            left = 0.5f;
        }
    }

    @Override
    public void maimed(Quarry by) {
        // It has had enough, for good.
        prey = by;
        tried = 99;
        off();
    }

    @Override
    public int part(int joint) {
        return joint >= Bodies.TAIL2 ? TAIL : super.part(joint);
    }

    @Override
    public int[] hangs(int joint) {
        return joint == Bodies.TAIL ? new int[]{Bodies.TAIL, Bodies.TAIL2, Bodies.TAIL3} : joint == Bodies.TAIL2 ? new int[]{Bodies.TAIL2, Bodies.TAIL3}
                : joint == Bodies.TAIL3 ? new int[]{Bodies.TAIL3} : super.hangs(joint);
    }

    @Override
    public int holds(int joint) {
        return joint == Bodies.TAIL2 ? Bodies.TAIL : joint == Bodies.TAIL3 ? Bodies.TAIL2 : super.holds(joint);
    }

    @Override
    public void dies(Quarry by) {
        perched = wings = false;
        hangs = 0;
    }

    @Override
    Sound voice() {
        return Sound.CAT_YOWL;
    }

    @Override
    int[] crumbs() {
        return Bits.LEAF;
    }

    @Override
    List<Item> leaves() {
        return List.of(one(Kind.CURTAIN_PELT));
    }

    @Override
    String taking() {
        return "take its pelt";
    }

    @Override
    String doing() {
        return does.name();
    }

    @Override
    boolean hunts() {
        return does == Does.CREAK || does == Does.STALK || does == Does.WIGGLE || does == Does.CROUCH;
    }

    @Override
    Figure figure() {
        return FIGURE;
    }

    @Override
    int[] coat() {
        return dead || does == Does.HANG || does == Does.SLEEP ? SHUT : OPEN;
    }

    @Override
    void follows(float dt) {
        if (perched) {
            // It does not sway; that is how one can tell. Now and then it breathes.
            gait.hang(x, y, z, yaw, 0, dt);
            return;
        }
        super.follows(dt);
    }

    @Override
    Rig pose(double cx, double cy, double cz, float alpha) {
        if (perched || hangs > 0 && falls) {
            float k = perched ? 1 : hangs;
            Affine b = rig.at[0].stand((float) (mix(wasX, x, alpha) - cx), (float) (mix(wasY, y, alpha) - cy), (float) (mix(wasZ, z, alpha) - cz), (float) yaw, scale);
            b.move(0, 36 * k + 12 * (1 - k), 0).pitch(1.5f * k);
            float reaches = does == Does.CREAK ? 1 - Math.max(0, left / 0.85f) : perched ? 0 : 1;
            for (int i = 0; i < 4; i++) {
                float s = i % 2 == 0 ? 1 : -1;
                float[] w = rig.where(0, s * (4 + 3 * reaches), 15 - 6 * reaches, i < 2 ? 8 + 16 * reaches : -9 - 4 * reaches);
                rig.joint(Bodies.NECK);
                rig.reach(Bodies.LEG + i * 2, Bodies.LEG + i * 2 + 1, SOLES[i], w[0], w[1], w[2], s * 0.3f, 0, -1);
            }
            rig.joint(Bodies.NECK).pitch(-0.35f * k);
            rig.joint(Bodies.HEAD).pitch(-0.75f * k);
            rig.joint(Bodies.TAIL).pitch(0.1f * k);
            rig.joint(Bodies.TAIL2).pitch(-0.15f * k);
            rig.joint(Bodies.TAIL3).pitch(0.3f * k);
            return rig;
        }
        body(rig, cx, cy, cz, alpha);
        boolean tense = does == Does.WIGGLE || does == Does.CROUCH;
        rig.at[0].turn(does == Does.WIGGLE ? 0.09f * (float) Math.sin(t * 26) : 0);
        float low = does == Does.STALK || tense ? 0.35f : 0.05f;
        rig.joint(Bodies.NECK).turn(looks * 0.5f).pitch(low);
        rig.joint(Bodies.HEAD).turn(looks * 0.5f).pitch(-low * 0.9f);
        float lash = tense ? 0.7f * (float) Math.sin(t * 7) : 0.35f * (float) Math.sin(t * 1.6);
        rig.joint(Bodies.TAIL).pitch(falls ? 0.3f : -0.35f).turn(lash * 0.4f);
        rig.joint(Bodies.TAIL2).pitch(-0.1f).turn(lash * 0.6f);
        rig.joint(Bodies.TAIL3).pitch(0.5f).turn(lash);
        return rig;
    }

    @Override
    float[] eyes(Rig r) {
        if (does == Does.SLEEP || does == Does.HANG && random.nextInt(90) == 0) {
            return null;
        }
        float[] a = r.where(Bodies.HEAD, 3.1f, 29.4f, 35);
        float[] b = r.where(Bodies.HEAD, -3.1f, 29.4f, 35);
        return new float[]{a[0], a[1], a[2], b[0], b[1], b[2]};
    }

    // ------------------------------------------------------------------ being fought: see Hurtable

    private static final Attack DROP = new Attack("drop", Cut.Way.EDGE, false, Bodies.HEAD, 1.05f, true, 3.5f, Attack.Stopped.TURNED, true, "Something green came out of the leaves, and you never got up.");
    private static final Attack POUNCE = new Attack("pounce", Cut.Way.EDGE, false, Bodies.HEAD, 0.9f, true, 3.5f, Attack.Stopped.TURNED, true, "Something green came out of the leaves, and you never got up.");

    @Override
    public Hide hide(Touch.Spot s) {
        return Hide.FUR;
    }

    @Override
    public boolean knows(Quarry q) {
        return prey == q && does != Does.SLEEP;
    }

    @Override
    public List<Attack> attacks() {
        return List.of(DROP, POUNCE);
    }
}
