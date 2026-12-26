package com.example.abyss.mob;

import com.example.abyss.life.Cut;
import com.example.abyss.life.Touch;
import com.example.abyss.life.Hide;
import com.example.abyss.item.Creature;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Loose;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Figure;
import com.example.abyss.sound.Sound;
import java.util.List;

/**
 * The follower. It walks where somebody walked, however long ago, at the pace of somebody who has all night, up the walls and up the ropes they left. It is slower
 * than a walk; but it does not stop. A wet sniffing from below is all there is to be warned by. It loses the trail over water, where somebody flew, and where the
 * rope was pulled up; and it can't pass meat.
 */
final class Follower extends Beast {

    private static final Figure FIGURE = Bodies.follower();
    private final Rig rig = new Rig(FIGURE, Bodies.ON_FOLLOWER);
    private static final float[][] SOLES = {{10.6f, 3, 25}, {-10.6f, 3, 25}, {10.6f, 3, -27}, {-10.6f, 3, -27}};
    private static final int[][] COATS = {FIGURE.colours(), FIGURE.dyed(Bodies.PALE, 0xa9a39f, Bodies.PALE2, 0x8b8583, Bodies.PALE3, 0x5f5a5c)};

    private enum Does {SLEEPS, SEEKS, TRACKS, CLIMBS, LOST, RUSH, REARS, SWIPES, HEAVES, EATS, OFF}

    private Does does = Does.SLEEPS;
    private float left;
    private float asks;
    private Trail trail;
    private long next;
    private Quarry prey;
    private float cools;
    private float breath;
    private boolean met;
    private double toX;
    private double toZ;
    private Loose food;
    private float upright;
    private float sniffs = 3;
    private double climbY;
    private int tries;
    private boolean runs;

    Follower(Pit pit, Home home, int slot) {
        super(pit, home, slot, Bodies.UNIT * 1.22f, 10.6f, 25, 0, -10.6f, 25, 2, 10.6f, -27, 3, -10.6f, -27, 1);
    }

    @Override
    Creature creature() {
        return Creature.FOLLOWER;
    }

    @Override
    float tough() {
        return 185;
    }

    @Override
    float weight() {
        return 1.8f;
    }

    @Override
    float wide() {
        return 0.42f;
    }

    @Override
    public int part(int joint) {
        return joint >= Bodies.HAND ? LEGS + joint - Bodies.HAND : super.part(joint);
    }

    @Override
    public int[] hangs(int joint) {
        int part = part(joint);
        int hand = Bodies.HAND + part - LEGS;
        return part < LEGS ? super.hangs(joint) : joint == hand ? new int[]{hand} : holds(joint) == 0 ? new int[]{joint, joint + 1, hand} : new int[]{joint, hand};
    }

    @Override
    public int holds(int joint) {
        return joint >= Bodies.HAND ? firstLeg() + (joint - Bodies.HAND) * 2 + 1 : super.holds(joint);
    }

    @Override
    double apart() {
        return 1.55;
    }

    @Override
    float tall() {
        return 1.6f;
    }

    @Override
    float reach() {
        return 2.8f;
    }

    @Override
    float stride(double speed) {
        return speed > 4 ? 3 : 1.9f;
    }

    @Override
    float lift() {
        return 0.26f;
    }

    @Override
    float outward(int i) {
        return i % 2 == 0 ? 0.8f : -0.8f;
    }

    @Override
    float kneeBack() {
        return 1;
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
    int drops() {
        return 5;
    }

    @Override
    boolean busy() {
        return does == Does.TRACKS || does == Does.CLIMBS || does == Does.RUSH;
    }

    @Override
    boolean gone() {
        return does == Does.SLEEPS && !dead;
    }

    /** It is out of sight, and can't be hit there. */
    @Override
    boolean solid() {
        return !gone();
    }

    @Override
    void lives(float dt) {
        left -= dt;
        cools -= dt;
        asks -= dt;
        sniffs -= dt;
        wantsRears = does == Does.REARS ? 0.75f : does == Does.HEAVES ? 0.1f : 0;
        upright += ((does == Does.CLIMBS ? 1 : 0) - upright) * Math.min(1, dt * 5);
        if (sniffs <= 0 && does != Does.SLEEPS && does != Does.EATS) {
            Quarry q = nearest(46);
            sniffs = q == null ? 4 : 2.2f + (float) Math.min(3, away(q) / 12) + random.nextFloat();
            pit.sound(Sound.FOLLOWER_SNIFF, this, 1, 0.92f + random.nextFloat() * 0.16f);
        }
        switch (does) {
            case SLEEPS -> {
                stand();
                if (asks <= 0) {
                    asks = 1.5f;
                    wakes();
                }
            }
            case SEEKS -> {
                Trail.Step s = trail == null ? null : trail.at(next);
                if (s == null) {
                    lost();
                    break;
                }
                go(s.x(), s.z(), 3);
                if (away(s.x(), s.z()) < 1.2 || stuckFor > 0) {
                    does = Does.TRACKS;
                    stuckFor = 0;
                }
            }
            case TRACKS -> tracks(dt);
            case CLIMBS -> climbs(dt);
            case LOST -> {
                wantsDown = 1;
                go(toX, toZ, 1.6f);
                if (away(toX, toZ) < 0.8 || stuckFor > 0) {
                    stuckFor = 0;
                    double a = random.nextDouble() * 6.28;
                    toX = x + Math.cos(a) * 5;
                    toZ = z + Math.sin(a) * 5;
                }
                if (asks <= 0) {
                    asks = 1;
                    long n = pit.nearestStep(this, 7, 60);
                    if (n >= 0 && n > next + 2) {
                        trail = pit.lastTrail;
                        next = n;
                        does = Does.SEEKS;
                    }
                }
                if (left <= 0) {
                    off(false);
                }
            }
            case RUSH -> {
                wantsDown = 0.1f;
                breath -= dt;
                if (prey == null || !prey.there() || breath <= 0) {
                    does = Does.HEAVES;
                    left = 3.4f;
                    break;
                }
                go(prey.x(), prey.z(), 5.7f);
                double d = away(prey);
                if (d < 2.1 && cools <= 0) {
                    does = Does.REARS;
                    left = 0.72f;
                    pit.sound(Sound.FOLLOWER_HISS, this, 1, 1);
                } else if (d > 19 || stuckFor > 0) {
                    resume();
                }
            }
            case REARS -> {
                stand();
                if (prey == null || !prey.there()) {
                    resume();
                    break;
                }
                face(prey.x(), prey.z(), dt, 3);
                if (left <= 0) {
                    does = Does.SWIPES;
                    left = 0.38f;
                    met = false;
                    pushed(prey.x() - x, prey.z() - z, 8);
                }
            }
            case SWIPES -> {
                if (!met && prey != null && prey.there() && away(prey) < 4 && gets(prey, SWIPE, 0.8) && Math.cos(Math.atan2(prey.z() - z, prey.x() - x) - yaw) > 0.2) {
                    met = true;
                    pit.hit(this, prey, SWIPE);
                }
                if (left <= 0) {
                    cools = met ? 1.1f : 1.7f;
                    does = Does.RUSH;
                    breath -= 1;
                }
            }
            case HEAVES -> {
                stand();
                breath = Math.min(7, breath + dt * 1.6f);
                wantsDown = 0.7f;
                if (left <= 0) {
                    resume();
                }
            }
            case EATS -> {
                wantsDown = 1;
                if (food == null || !pit.keeper.lying().contains(food)) {
                    resume();
                } else if (away(food.x, food.z) > 1) {
                    go(food.x, food.z, 3.4f);
                    left = 11;
                    if (stuckFor > 1) {
                        food = null;
                    }
                } else {
                    stand();
                    if ((int) (t * 0.7) != (int) ((t - dt) * 0.7)) {
                        pit.sound(Sound.FOLLOWER_EATS, this, 0.8f, 0.9f + random.nextFloat() * 0.2f);
                    }
                    if (left <= 0) {
                        pit.keeper.take(food);
                        food = null;
                        resume();
                    }
                }
            }
            case OFF -> {
                wantsDown = 0.2f;
                go(toX, toZ, runs || hurt > tough() * 0.5f ? 6 : 2.4f);
                if (away(toX, toZ) < 1.5 || left <= 0 || stuckFor > 1) {
                    // Into some crack. It has time.
                    Quarry q = nearest(60);
                    if (q == null || !watched(q, 0.4) || away(q) > 26) {
                        does = Does.SLEEPS;
                        asks = hurt > 0 ? 260 : 120;
                        hurt *= 0.6f;
                        settle(home.x(), home.y(), home.z(), 6, 14);
                    } else {
                        left = 4;
                        stuckFor = 0;
                    }
                }
            }
        }
        if (does == Does.TRACKS || does == Does.SEEKS || does == Does.LOST || does == Does.RUSH) {
            smells();
        }
    }

    /** At night at once, by day only once somebody has been about for a good while, it notices that they were. */
    private void wakes() {
        long n = pit.nearestStep(this, 46, pit.night ? 900 : 240);
        if (n < 0) {
            return;
        }
        Trail tr = pit.lastTrail;
        Trail.Step s = tr.at(n);
        Quarry q = tr.of;
        if (s == null || !q.there() || away(q) < 15 && watched(q, 0.3) || !pit.night && tr.long_() < 260) {
            return;
        }
        trail = tr;
        prey = q;
        next = n;
        does = Does.SEEKS;
        breath = 7;
        pit.sound(Sound.FOLLOWER_CALL, this, 1, 1);
    }

    private void tracks(float dt) {
        wantsDown = 0.9f;
        breath = Math.min(7, breath + dt);
        Trail.Step s = trail == null ? null : trail.at(next);
        if (s == null) {
            // This is where they are, or should be.
            if (prey != null && prey.there() && away(prey) < 12) {
                rush();
            } else {
                lost();
            }
            return;
        }
        Trail.Step before = trail.at(next - 1);
        if (broken(before, s)) {
            lost();
            return;
        }
        go(s.x(), s.z(), 2.65f);
        boolean above = Math.abs(s.y() - y) > 2.2;
        if (Math.hypot(s.x() - x, s.z() - z) < 0.9 && !above) {
            next++;
            tries = 0;
        } else if (above || s.way() == Quarry.Way.ROPE || stuckFor > 0) {
            // Up it goes, where they did.
            does = Does.CLIMBS;
            wings = true;
            stand();
            stuckFor = 0;
            climbY = 0;
        }
        if (asks <= 0) {
            asks = 0.2f;
            if (prey != null && prey.there() && away(prey) < 13 && Math.abs(prey.y() - y) < 4 && (sees(prey, 12, 0.55f) || prey.speed() > 3 && !prey.quiet())) {
                rush();
            }
        }
    }

    /** Whether nobody could have walked from one step to the next: they flew, fell, swam, or the rope is gone. */
    private boolean broken(Trail.Step a, Trail.Step b) {
        if (b.way() == Quarry.Way.WATER && a != null && a.way() == Quarry.Way.WATER) {
            return true;
        }
        if (b.way() == Quarry.Way.ROPE && !pit.keeper.roped(b.x(), b.y() + 1, b.z())) {
            return true;
        }
        return a != null && (Math.hypot(b.x() - a.x(), b.z() - a.z()) > 6 || b.y() < a.y() - 7 && b.way() != Quarry.Way.ROPE);
    }

    /** Hand over hand, along where they went. */
    private void climbs(float dt) {
        Trail.Step s = trail == null ? null : trail.at(next);
        if (s == null || broken(trail.at(next - 1), s)) {
            letsGo();
            return;
        }
        double dx = s.x() - x;
        double dy = s.y() - y;
        double dz = s.z() - z;
        double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double go = Math.min(d, 1.9 * dt);
        if (d > 1e-3) {
            x += dx / d * go;
            y += dy / d * go;
            z += dz / d * go;
        }
        if (Math.hypot(dx, dz) > 0.3) {
            face(s.x(), s.z(), dt, 3);
        }
        climbY += go;
        if (d < 0.35) {
            next++;
            Trail.Step n = trail.at(next);
            if (n == null || n.way() != Quarry.Way.ROPE && !Double.isNaN(com.example.abyss.life.Footing.ground(pit.world, x, y, z, 1, 1))) {
                wings = false;
                does = Does.TRACKS;
                stuckFor = 0;
            }
        }
        if (prey != null && prey.there() && prey.way() == Quarry.Way.ROPE && away(prey) < 1.9 && cools <= 0) {
            cools = 1.8f;
            pit.sound(Sound.FOLLOWER_HISS, this, 1, 1.1f);
            pit.hit(this, prey, CLAWS);
        }
        if (prey != null && prey.there() && prey.way() == Quarry.Way.GROUND && away(prey) < 3 && !Double.isNaN(com.example.abyss.life.Footing.ground(pit.world, x, y, z, 1, 1))) {
            wings = false;
            rush();
        }
    }

    private void letsGo() {
        wings = false;
        falls = true;
        leap(0, 0, 0);
        lost();
    }

    private void rush() {
        does = Does.RUSH;
        stuckFor = 0;
        if (cools < -6) {
            pit.sound(Sound.FOLLOWER_CALL, this, 1, 1.3f);
        }
        prey.meets(Creature.FOLLOWER, true);
    }

    /** Takes the trail up again where it is freshest near by. */
    private void resume() {
        stuckFor = 0;
        long n = pit.nearestStep(this, 24, 90);
        if (n < 0 || ++tries > 12) {
            lost();
            return;
        }
        trail = pit.lastTrail;
        next = Math.max(n, 0);
        does = Does.TRACKS;
    }

    private void lost() {
        does = Does.LOST;
        left = 16;
        asks = 1;
        stuckFor = 0;
        toX = x;
        toZ = z;
        for (Quarry q : pit.quarries) {
            if (q.there() && away(q) < 45) {
                q.meets(Creature.FOLLOWER, true);
            }
        }
    }

    private void off(boolean fast) {
        does = Does.OFF;
        runs = false;
        wings = false;
        left = fast ? 7 : 16;
        stuckFor = 0;
        double a = prey == null ? random.nextDouble() * 6.28 : Math.atan2(z - prey.z(), x - prey.x()) + (random.nextDouble() - 0.5) * 0.8;
        toX = x + Math.cos(a) * 26;
        toZ = z + Math.sin(a) * 26;
    }

    /** It goes by its nose, and the air is all powder and dust: it gives up, and gets out of there. */
    @Override
    void boom(double fx, double fy, double fz, double d) {
        if (does == Does.CLIMBS) {
            letsGo();
        }
        prey = null;
        food = null;
        pit.sound(Sound.FOLLOWER_HISS, this, 1, 1.3f);
        off(true);
        double a = Math.atan2(z - fz, x - fx) + (random.nextDouble() - 0.5) * 0.6;
        toX = x + Math.cos(a) * 30;
        toZ = z + Math.sin(a) * 30;
        runs = true;
    }

    /** Meat, anywhere near. */
    private void smells() {
        if (((int) (t * 3)) == ((int) ((t - 1 / 60f) * 3))) {
            return;
        }
        for (Loose l : pit.keeper.lying()) {
            Kind k = l.item.kind();
            if ((k == Kind.MEAT || k == Kind.GAME || k == Kind.CATCH || k == Kind.FISH) && Math.abs(l.y - y) < 3 && away(l.x, l.z) < 11) {
                food = l;
                does = Does.EATS;
                left = 11;
                stuckFor = 0;
                return;
            }
        }
    }

    @Override
    boolean covets() {
        return true;
    }

    @Override
    boolean shaken() {
        falls |= does == Does.CLIMBS;
        off(false);
        return true;
    }

    @Override
    void struck(Quarry by, float harm) {
        if (does == Does.CLIMBS) {
            if (hurt > tough() * 0.3f) {
                letsGo();
            }
            return;
        }
        if (hurt > tough() * 0.66f) {
            prey = by;
            pit.sound(Sound.FOLLOWER_HISS, this, 1, 1.4f);
            off(true);
        } else if (by != null && does != Does.REARS && does != Does.SWIPES) {
            prey = by;
            breath = Math.max(breath, 3);
            rush();
        }
    }

    @Override
    void steps(int feet, double speed) {
        pit.sound(Sound.FOLLOWER_CLICK, this, speed > 4 ? 1 : 0.55f, 0.85f + random.nextFloat() * 0.3f);
    }

    @Override
    public void dies(Quarry by) {
        wings = false;
    }

    @Override
    Sound voice() {
        return Sound.FOLLOWER_HISS;
    }

    @Override
    int[] crumbs() {
        return Bits.SKIN;
    }

    @Override
    List<Item> leaves() {
        return List.of(one(Kind.PALE_SKIN));
    }

    @Override
    String taking() {
        return "take its skin";
    }

    @Override
    String doing() {
        return does.name();
    }

    @Override
    boolean hunts() {
        return does == Does.TRACKS || does == Does.CLIMBS || does == Does.RUSH || does == Does.REARS || does == Does.SWIPES;
    }

    @Override
    Figure figure() {
        return FIGURE;
    }

    @Override
    int[] coat() {
        return COATS[home.dice(9) < 0.5 ? 0 : 1];
    }

    @Override
    Rig pose(double cx, double cy, double cz, float alpha) {
        if (upright > 0.02f && !dead) {
            float px = (float) (mix(wasX, x, alpha) - cx);
            float py = (float) (mix(wasY, y, alpha) - cy);
            float pz = (float) (mix(wasZ, z, alpha) - cz);
            float k = upright;
            Affine b = rig.at[0].stand(px, py, pz, (float) turned(wasYaw, yaw, alpha), scale);
            b.move(0, 36 - 4 * k, -6 * k).pitch(-1.42f * k);
            for (int i = 0; i < 4; i++) {
                float s = i % 2 == 0 ? 1 : -1;
                float w = (float) Math.sin(climbY * 3.4 + (i == 0 || i == 3 ? 0 : Math.PI));
                float[] to = rig.where(0, s * 4, 14, (i < 2 ? 34 : -20) + 11 * w);
                rig.reach(Bodies.LEG + i * 2, Bodies.LEG + i * 2 + 1, SOLES[i], to[0], to[1], to[2], s, 0, i < 2 ? -0.6f : 0.4f);
                rig.joint(Bodies.HAND + i).pitch(-0.5f);
            }
            rig.joint(Bodies.NECK).pitch(-0.2f);
            rig.joint(Bodies.HEAD).pitch(0.3f + 0.1f * (float) Math.sin(t * 8)).turn(0.3f * (float) Math.sin(t * 1.3));
            rig.joint(Bodies.TAIL);
            return rig;
        }
        body(rig, cx, cy, cz, alpha);
        float sniff = down > 0.5f ? 0.07f * (float) Math.sin(t * 13) * (sniffs > 1 ? 0.4f : 1) : 0;
        float sweep = down > 0.5f ? 0.35f * (float) Math.sin(t * 1.9) : 0;
        rig.joint(Bodies.NECK).turn(looks * 0.5f + sweep).pitch(down * 0.42f - 0.35f * (1 - down) + (does == Does.SWIPES ? 0.3f : 0));
        rig.joint(Bodies.HEAD).turn(looks * 0.4f + sweep * 0.6f).pitch(sniff + (1 - down) * 0.25f - down * 0.25f);
        rig.joint(Bodies.TAIL).turn(0.2f * (float) Math.sin(t * 2.2));
        for (int i = 0; i < 4; i++) {
            Affine h = rig.joint(Bodies.HAND + i);
            if (i < 2 && rears > 0.2f) {
                h.pitch(-0.7f);
            }
        }
        // The arm comes round.
        if (does == Does.SWIPES) {
            float u = 1 - left / 0.38f;
            int i = side() > 0 ? 0 : 1;
            float s = i == 0 ? 1 : -1;
            float[] to = rig.where(0, s * (22 - 30 * u), 24 - 14 * u, 34 + 10 * (float) Math.sin(u * 3.14));
            rig.reach(Bodies.LEG + i * 2, Bodies.LEG + i * 2 + 1, SOLES[i], to[0], to[1], to[2], s, 0.4f, -1);
            rig.joint(Bodies.HAND + i).pitch(0.4f);
        }
        return rig;
    }

    @Override
    float[] eyes(Rig r) {
        float[] a = r.where(Bodies.HEAD, 5.8f, 26.3f, 45.4f);
        float[] b = r.where(Bodies.HEAD, -5.8f, 26.3f, 45.4f);
        return new float[]{a[0], a[1], a[2], b[0], b[1], b[2]};
    }

    // ------------------------------------------------------------------ being fought: see Hurtable

    private static final Attack SWIPE = new Attack("swipe", Cut.Way.EDGE, false, Bodies.HAND, 1, true, 4, Attack.Stopped.TURNED, true, "It had followed you a long way.");
    private static final Attack CLAWS = new Attack("claws", Cut.Way.EDGE, false, Bodies.HAND + 1, 0.7f, false, 0, Attack.Stopped.TURNED, false, "It had followed you a long way.");

    @Override
    public Hide hide(Touch.Spot s) {
        return Hide.FLESH;
    }

    @Override
    public void maimed(Quarry by) {
        falls |= does == Does.CLIMBS;
        off(false);
    }

    @Override
    public boolean knows(Quarry q) {
        return prey == q && does != Does.SLEEPS && does != Does.EATS;
    }

    @Override
    public List<Attack> attacks() {
        return List.of(SWIPE, CLAWS);
    }
}
