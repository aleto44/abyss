package com.example.abyss.mob;

import com.example.abyss.item.Creature;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Footing;
import com.example.abyss.sound.Sound;
import java.util.List;

/**
 * An islehopper. It has never been on anything that is fast to the ground: it grazes one island bare and leaps to the next, all of the herd after the first. It looks
 * long before it does, and only goes where there is ground for four feet and rock under that; whoever follows one has a way that holds. Only one that can't see leaps
 * anywhere.
 */
final class Hopper extends Deep {

    private static final Anatomy BODY = GardenBodies.hopper();

    private enum Does {GRAZE, WALK, LISTEN, CROUCH, LEAP, LIE}

    private Does does = Does.GRAZE;
    private final Legs legs;
    private float left;
    private float bows;
    private float ears;
    private double toX;
    private double toZ;
    /** Where the herd is going, once the first has chosen. */
    private double[] next;
    private float stays;
    private double[] aims;
    private boolean blind;
    private final boolean young;

    Hopper(Pit pit, Home home, int slot) {
        super(pit, home, slot, BODY, ThroatBodies.SMALL * (slot == home.many() - 1 && home.many() > 3 ? 0.55f : 1));
        young = slot == home.many() - 1 && home.many() > 3;
        Legs.Leg[] l = new Legs.Leg[4];
        for (int k = 0; k < 4; k++) {
            float[] f = GardenBodies.HOPS[k];
            l[k] = new Legs.Leg(GardenBodies.LEG + k * 2, GardenBodies.LEG + k * 2 + 1, f[0], f[1], f[2], 0, 0, k < 2 ? 1 : -1, k == 0 || k == 3 ? 0 : 1);
        }
        legs = new Legs(scale, l);
        left = 2 + random.nextFloat() * 5;
        stays = 60 + random.nextFloat() * 160;
        food = 0.3f;
    }

    @Override
    boolean place() {
        for (int i = 0; i < 24; i++) {
            double a = random.nextDouble() * 6.28;
            double r = (2 + i * 0.4) * Math.sqrt(random.nextDouble());
            double g = holds(home.x() + Math.cos(a) * r, home.y(), home.z() + Math.sin(a) * r, 0.4, 5, 9);
            if (!Double.isNaN(g)) {
                x = wasX = home.x() + Math.cos(a) * r;
                z = wasZ = home.z() + Math.sin(a) * r;
                y = wasY = g;
                yaw = wasYaw = random.nextDouble() * 6.28;
                return true;
            }
        }
        return pit.pictured() && super.place();
    }

    /** Looks for somewhere else: another island than this one, that holds, and rather away from what frightens it. */
    private double[] looksFor(boolean flees) {
        double[] best = null;
        double most = -1e9;
        for (int i = 0; i < 46; i++) {
            double a = random.nextDouble() * 6.28;
            double d = 9 + random.nextDouble() * 38;
            double px = x + Math.cos(a) * d;
            double pz = z + Math.sin(a) * d;
            double g = holds(px, y + 6, pz, 0.7, 12, 24);
            if (Double.isNaN(g)) {
                continue;
            }
            double over = 0;
            for (double s = 0.3; s < 0.8; s += 0.2) { // the more there is nothing between, the more it is somewhere else
                over += Double.isNaN(Footing.ground(pit.world, x + (px - x) * s, Math.max(y, g) + 1, z + (pz - z) * s, 1, 7)) ? 1 : 0;
            }
            double from = far(px - home.x(), g - home.y(), pz - home.z());
            double score = over * 14 - d * 0.35 - Math.abs(g - y) * 0.5 - Math.max(0, from - 90) + random.nextDouble() * 6;
            if (flees) {
                score += 1.4 * Math.hypot(px - fearX, pz - fearZ);
            }
            if (score > most && (flees || over > 0)) {
                most = score;
                best = new double[]{px, g, pz};
            }
        }
        return best;
    }

    private void crouches(double[] to) {
        aims = to;
        does = Does.CROUCH;
        left = blind ? 0.25f : afraid > 0 ? 0.45f + random.nextFloat() * 0.3f : 1 + random.nextFloat() * 0.5f;
        stand();
    }

    @Override
    void minds() {
        super.minds();
        if (does == Does.LEAP || falls) {
            return;
        }
        Quarry q = nearest(26);
        at = q != null && sees(q, 24, 0.5f) ? q : null;
        if (q != null && !blind && q.glare() > 0 && pit.day < 0.5f && away(q) < Math.min(15, q.glare()) && Math.cos(Math.atan2(q.z() - z, q.x() - x) - yaw) > 0.5 && sees(q, 15, 1)) {
            // It has a lamp in its eyes, and sees nothing else.
            blind = true;
            scared(q.x(), q.y(), q.z(), 5);
            double a = Math.atan2(z - q.z(), x - q.x()) + (random.nextDouble() - 0.5) * 1.6;
            double d = 12 + random.nextDouble() * 14;
            crouches(new double[]{x + Math.cos(a) * d, y + (random.nextDouble() - 0.5) * 6, z + Math.sin(a) * d});
            return;
        }
        Pit.Heard h = pit.din(this, 1.4f, 12);
        if (h != null) {
            scared(h.x(), h.y(), h.z(), 6);
        }
        if (at != null && away(at) < (at.speed() > 3 ? 13 : 7)) {
            scared(at.x(), at.y(), at.z(), 5);
        }
        if (afraid > 0 && does != Does.CROUCH) {
            Hopper f = (Hopper) first();
            if (f.next == null || pit.age - f.chosen > 9) {
                f.next = looksFor(true);
                f.chosen = pit.age;
                pit.sound(Sound.HOPPER_CALL, this, 0.8f, 1.3f);
                pit.cry(this, 20);
            }
            for (Mob m : pit.of(home)) { // one that goes is enough for all
                if (m instanceof Hopper o && !m.dead) {
                    o.scared(fearX, fearY, fearZ, 4);
                }
            }
            follows(f.next);
        }
    }

    private double chosen = -99;

    /** After the first of them, to its own place by it. */
    private void follows(double[] to) {
        if (to == null || does == Does.CROUCH || does == Does.LEAP || away(to[0], to[2]) < 6) {
            return;
        }
        for (int i = 0; i < 12; i++) {
            double a = random.nextDouble() * 6.28;
            double r = i == 0 && slot == 0 ? 0 : 0.8 + random.nextDouble() * (1.5 + i * 0.4);
            double g = holds(to[0] + Math.cos(a) * r, to[1], to[2] + Math.sin(a) * r, 0.4, 4, 5);
            if (!Double.isNaN(g)) {
                crouches(new double[]{to[0] + Math.cos(a) * r, g, to[2] + Math.sin(a) * r});
                left += slot * (afraid > 0 ? 0.35f : 1.7f);
                return;
            }
        }
    }

    @Override
    void lives(float dt) {
        left -= dt;
        ears += dt;
        boolean sleeps = pit.night && afraid <= 0;
        legs.wantsLies = does == Does.LIE ? 0.86f : does == Does.CROUCH && left < 0.6f ? 0.35f : 0;
        bows += ((does == Does.GRAZE ? 1 : 0) - bows) * Math.min(1, dt * 2.4f);
        if (leaping(dt)) {
            legs.loose = true;
            if (!leapt()) {
                legs.loose = false;
                does = blind ? Does.LISTEN : Does.GRAZE;
                left = 2 + random.nextFloat() * 3;
                blind = false;
                pit.sound(Sound.HOPPER_LANDS, this, 0.6f, young ? 1.5f : 0.9f + random.nextFloat() * 0.2f);
                shows(60);
            }
            return;
        }
        switch (does) {
            case GRAZE -> {
                stand();
                food = Math.min(1, food + dt * 0.008f);
                if (sleeps) {
                    does = Does.LIE;
                    left = 20;
                } else if (left <= 0) {
                    does = random.nextInt(3) == 0 ? Does.LISTEN : Does.WALK;
                    left = does == Does.LISTEN ? 2 + random.nextFloat() * 2 : 4;
                    Mob m = young ? first() : null;
                    double a = random.nextDouble() * 6.28;
                    double r = 1.5 + random.nextDouble() * 4;
                    toX = (m == null ? x : m.x) + Math.cos(a) * r;
                    toZ = (m == null ? z : m.z) + Math.sin(a) * r;
                    if (Double.isNaN(holds(toX, y, toZ, 0.4, 2, 2))) {
                        does = Does.LISTEN;
                    }
                }
            }
            case WALK -> {
                go(toX, toZ, 0.9f);
                if (left <= 0 || away(toX, toZ) < 0.5) {
                    does = Does.GRAZE;
                    left = 4 + random.nextFloat() * 8;
                }
            }
            case LISTEN -> {
                stand();
                if (at != null) {
                    face(at.x(), at.z(), dt, 1.2);
                }
                if (left <= 0) {
                    does = Does.GRAZE;
                    left = 4 + random.nextFloat() * 6;
                    if (random.nextInt(4) == 0) {
                        pit.sound(Sound.HOPPER_CALL, this, 0.5f, young ? 1.6f : 0.9f + random.nextFloat() * 0.2f);
                    }
                }
            }
            case LIE -> {
                stand();
                if (!sleeps && (left <= 0 || afraid > 0)) {
                    does = Does.LISTEN;
                    left = 2;
                }
            }
            case CROUCH -> {
                stand();
                face(aims[0], aims[2], dt, 4);
                if (left <= 0) {
                    double d = Math.max(1, away(aims[0], aims[2]));
                    boolean off = blind ? blindly() : false;
                    for (double high = 1.5 + d * 0.16; high < 12 && !off && !blind; high += 3) {
                        off = !Double.isNaN(holds(aims[0], aims[1], aims[2], 0.35, 1, 2)) && leaps(aims[0], aims[1], aims[2], (float) (0.9 + d / 11 + high * 0.09), (float) high);
                    }
                    does = off ? Does.LEAP : Does.GRAZE;
                    left = 2;
                    if (off) {
                        pit.sound(Sound.GOAT_SNORT, this, 0.4f, 0.8f);
                        shows(70);
                    }
                }
            }
            case LEAP -> does = Does.GRAZE;
        }
        // Once the grass is short, the first goes, and the others go after it one by one.
        if (first() == this && !sleeps && afraid <= 0) {
            stays -= dt;
            if (stays <= 0 && does != Does.CROUCH) {
                stays = 70 + random.nextFloat() * 170;
                next = looksFor(false);
                chosen = pit.age;
                if (next != null) {
                    pit.sound(Sound.HOPPER_CALL, this, 0.8f, 0.9f);
                    for (Mob m : pit.of(home)) {
                        if (m instanceof Hopper o && !m.dead) {
                            o.follows(next);
                        }
                    }
                }
            }
        }
    }

    /** It leaps where there may be nothing. */
    private boolean blindly() {
        leaps(aims[0], aims[1], aims[2], 2.2f, 4);
        if (!leapt()) {
            falls = true;
            leap((float) (aims[0] - x) * 0.35f, 5, (float) (aims[2] - z) * 0.35f);
            blind = false;
        }
        return leapt();
    }

    @Override
    void follows(float dt) {
        legs.tick(this, dt, 0.9f, 0.4f);
    }

    @Override
    void struck(Quarry by, float harm) {
        super.struck(by, harm);
        if (by != null) {
            scared(by.x(), by.y(), by.z(), 8);
        }
    }

    @Override
    Creature creature() {
        return Creature.ISLEHOPPER;
    }

    @Override
    float sight() {
        return 30;
    }

    @Override
    float ears() {
        return 20;
    }

    @Override
    float wary() {
        return 24;
    }

    @Override
    float tough() {
        return young ? 18 : 40;
    }

    @Override
    float weight() {
        return young ? 0.4f : 1.1f;
    }

    @Override
    float wide() {
        return 9 * scale;
    }

    @Override
    float tall() {
        return 100 * scale * (1 - 0.5f * legs.lies);
    }

    @Override
    float reach() {
        return 2.2f;
    }

    @Override
    Sound voice() {
        return Sound.HOPPER_CALL;
    }

    @Override
    int[] crumbs() {
        return Bits.FUR;
    }

    @Override
    List<Item> leaves() {
        return young ? List.of() : List.of(one(Kind.HIDE), one(Kind.MEAT));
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
    Rig pose(double cx, double cy, double cz, float alpha) {
        Affine b = legs.body(this, cx, cy, cz, alpha, 0.8f);
        if (leapt()) {
            b.pitch(-climb * 0.45f);
        }
        float nod = bows * 1.75f * (1 - legs.lies);
        rig.joint(GardenBodies.NECK).pitch(-nod + (leapt() ? -0.4f : 0) + 0.05f * (float) Math.sin(t * 0.7));
        rig.joint(GardenBodies.HEAD).pitch(nod * 0.35f + 0.09f * bows * (float) Math.sin(t * 5)).turn(does == Does.LISTEN ? 0.7f * (float) Math.sin(ears * 0.9) : 0);
        rig.joint(GardenBodies.TAIL).pitch(leapt() ? 0.5f : afraid > 0 ? -0.7f : 0.1f * (float) Math.sin(t * 1.1)).turn(0.15f * (float) Math.sin(t * 2.3));
        legs.reach(this, cx, cy, cz, alpha);
        return rig;
    }

    @Override
    public List<Attack> attacks() {
        return HARMLESS;
    }
}
