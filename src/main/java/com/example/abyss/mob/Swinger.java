package com.example.abyss.mob;

import com.example.abyss.item.Creature;
import com.example.abyss.item.Item;
import com.example.abyss.item.Loose;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Cut;
import com.example.abyss.sound.Sound;
import java.util.List;

/**
 * An underswinger. It goes from limb to limb by its arms and has never stood on anything. Whatever makes a noise or a light it has to look at, and whatever dangles or
 * lies about it has to have: it holds one thing at a time, in a foot, and lets go of that for the next. By night a band of them hangs asleep in a chain, each on the
 * feet of the one above. They know what hangs among the pods, and what comes up from below, and say so to each other long before anybody else has seen it.
 */
final class Swinger extends Deep {

    enum Does {HANGS, LOOKS, TAKES, FLEES, SLEEPS}

    private static final Anatomy BODY = CanopyBodies.swinger();
    static final Attack KICK = new Attack("hooks", Cut.Way.EDGE, false, CanopyBodies.SHIN + 1, 0.22f, true, 3, Attack.Stopped.TURNED, false, "You wouldn't let go of it either.");
    private static final float UNIT = 1 / 34f;

    Does does = Does.HANGS;
    private float left;
    /** Where its hands hold: the one it hangs by, and the one it reaches for. */
    private double ax;
    private double ay;
    private double az;
    private double bx;
    private double by;
    private double bz;
    private float swing = 1;
    private float lasts = 1;
    private double fromX;
    private double fromY;
    private double fromZ;
    private int hand;
    private float lean;
    private double lookX;
    private double lookY;
    private double lookZ;
    private double lookedAt = -99;
    /** What it holds in its foot, and what it let go of last. */
    private Loose held;
    private Loose left0;
    private Loose wants;
    private Quarry from;
    private float bored;
    private float chain;
    private float calls;

    Swinger(Pit pit, Home home, int slot) {
        super(pit, home, slot, BODY, UNIT * (slot > 3 ? 0.72f : 1));
        wings = true;
        left = random.nextFloat() * 6;
    }

    /** How far under its hands its shoulders are. */
    private double arm() {
        return 47 * scale;
    }

    @Override
    boolean place() {
        double c = Math.cos(home.along() + Math.PI / 2);
        double s = Math.sin(home.along() + Math.PI / 2);
        for (int i = 0; i < 90; i++) {
            double off = pit.pictured() ? 0.6 + random.nextDouble() * i * 0.3 : (random.nextDouble() - 0.5) * (6 + i * 0.4);
            double side = (random.nextDouble() - 0.5) * (1 + i * 0.3);
            double[] g = grip(home.x() + c * off - s * side, home.y() - (pit.pictured() ? -0.5 : 1.5), home.z() + s * off + c * side);
            if (g != null) {
                hold(g);
                yaw = wasYaw = random.nextDouble() * 6.28;
                return true;
            }
        }
        if (!pit.pictured()) {
            return false;
        }
        // Brought to where there is nothing over it: it holds on to nothing.
        hold(new double[]{home.x(), home.y() + 3.3, home.z()});
        return true;
    }

    private void hold(double[] g) {
        ax = bx = g[0];
        ay = by = g[1];
        az = bz = g[2];
        swing = 1;
        x = wasX = ax;
        y = wasY = ay - arm();
        z = wasZ = az;
    }

    /** What there is to hold on to over a place, that leaves it room below; or null. */
    private double[] grip(double px, double py, double pz) {
        if (pit.missing(px, py, pz) || pit.blocked(px, py, pz)) {
            return null;
        }
        double d = pit.cast(px, py, pz, 0, 1, 0, 10);
        if (d >= 10 || pit.missing(px, py + d + 0.2, pz)) {
            return null;
        }
        double g = py + d;
        for (double h = 0.4; h < arm() + 1.2; h += 0.5) {
            if (pit.blocked(px, g - h, pz)) {
                return null;
            }
        }
        return new double[]{px, g, pz};
    }

    /** Reaches for the next hold on the way to a place; false if there is none. */
    private boolean swings(double tx, double ty, double tz, float fast) {
        double base = Math.atan2(tz - z, tx - x);
        double[] best = null;
        double least = far(tx - x, ty - y, tz - z) + 1.5;
        for (int i = 0; i < 12; i++) {
            double a = base + (random.nextDouble() - 0.5) * (i < 6 ? 1.2 : 4.5);
            double d = 1.6 + random.nextDouble() * 3.6;
            double[] g = grip(x + Math.cos(a) * d, y + arm() * 0.6 - random.nextDouble() * 2, z + Math.sin(a) * d);
            if (g == null || g[1] - ay > 2.6) {
                continue;
            }
            double cost = far(tx - g[0], ty - g[1] + arm(), tz - g[2]);
            if (cost < least && pit.clear(x, y + 0.3, z, g[0], g[1] - arm(), g[2])) {
                least = cost;
                best = g;
            }
        }
        if (best == null) {
            return false;
        }
        fromX = x;
        fromY = y;
        fromZ = z;
        bx = best[0];
        by = best[1];
        bz = best[2];
        lasts = (float) Math.max(0.38, far(bx - ax, by - ay, bz - az) / (5.2 * fast * lame()));
        swing = 0;
        return true;
    }

    @Override
    void minds() {
        super.minds();
        if (does == Does.SLEEPS && afraid <= 0) {
            return;
        }
        if (afraid > 0) {
            does = Does.FLEES;
            left = afraid;
            if (calls <= 0) {
                calls = 2.2f + random.nextFloat();
                pit.sound(Sound.SWINGER_CALL, this, 1, 1.35f);
                pit.cry(this, 40);
                for (Mob m : pit.near(this, 30)) { // one has seen it, and all of them know
                    if (m instanceof Swinger s && s.afraid < 1) {
                        s.scared(fearX, fearY, fearZ, 3 + random.nextFloat());
                    }
                }
            }
            return;
        }
        // Whatever it holds may have been taken from it again.
        if (held != null && !pit.keeper.lying().contains(held)) {
            held = null;
        }
        Pit.Heard h = pit.heard(this, 1.3f, 5);
        if (h != null && h.carries() < 260 && h.at() > lookedAt + 7 && does != Does.TAKES) {
            looks(h.x(), h.y(), h.z());
        }
        for (Quarry q : pit.quarries) {
            if (q.there() && q.glare() > 0 && away(q) < 48 && does == Does.HANGS && pit.age > lookedAt + 9) {
                looks(q.x(), q.y(), q.z());
            }
        }
        if (does == Does.LOOKS || does == Does.HANGS) {
            tempted();
        }
    }

    private void looks(double px, double py, double pz) {
        does = Does.LOOKS;
        left = 7 + random.nextFloat() * 6;
        lookX = px;
        lookY = py;
        lookZ = pz;
        lookedAt = pit.age;
    }

    /** Something lies about, or hangs from somebody, that it hasn't got. */
    private void wants() {
        for (Loose l : pit.keeper.lying()) {
            double d = far(l.x - x, l.y - y, l.z - z);
            if (l == held || l == left0 || d > 13 || carried(l) || !pit.clear(x, y, z, l.x, l.y + 0.4, l.z) || held != null && pit.age - l.since > 40) {
                continue;
            }
            wants = l;
            from = null;
            does = Does.TAKES;
            left = 9;
            return;
        }
        for (Quarry q : pit.quarries) {
            if (q.there() && q.glare() > 0 && held == null && away(q) < 13 && !watched(q, 0.75)) {
                from = q;
                wants = null;
                does = Does.TAKES;
                left = 9;
                return;
            }
        }
    }

    private void tempted() {
        if (bored <= 0) {
            bored = 1.2f;
            wants();
        }
    }

    private boolean carried(Loose l) {
        for (Mob m : pit.mobs()) {
            if (m instanceof Swinger s && s.held == l) {
                return true;
            }
        }
        return false;
    }

    @Override
    void lives(float dt) {
        left -= dt;
        bored -= dt;
        calls -= dt;
        food = Math.min(1, food + dt * 0.002f); // leaves, and what is in them
        holds();
        boolean night = pit.night && !pit.pictured();
        if (swing < 1) {
            swing = Math.min(1, swing + dt / lasts);
            double s = swing * swing * (3 - 2 * swing);
            double d = far(bx - ax, 0, bz - az);
            double ox = x;
            double oy = y;
            double oz = z;
            x = fromX + (bx - fromX) * s;
            y = fromY + (by - arm() - fromY) * s - 0.16 * d * Math.sin(Math.PI * s);
            z = fromZ + (bz - fromZ) * s;
            vx = (float) ((x - ox) / dt);
            vy = (float) ((y - oy) / dt);
            vz = (float) ((z - oz) / dt);
            double to = Math.atan2(bz - az, bx - ax);
            yaw += Math.clamp(Math.IEEEremainder(to - yaw, 2 * Math.PI), -dt * 6, dt * 6);
            lean += (0.55f * (float) Math.cos(Math.PI * s) * (float) Math.min(1, d / 3) - lean) * Math.min(1, dt * 9);
            if (swing >= 1) {
                ax = bx;
                ay = by;
                az = bz;
                hand ^= 1;
            }
            return;
        }
        vx *= 0.8f;
        vy *= 0.8f;
        vz *= 0.8f;
        lean += (0.05f * (float) Math.sin(t * 1.4 + slot) - lean) * Math.min(1, dt * 3);
        if (night && does != Does.FLEES && does != Does.SLEEPS) {
            Mob top = first();
            if (top == this || far(top) < 3.4 + slot * 1.3) {
                does = Does.SLEEPS;
                chain = 0;
            } else if (left < 100) {
                swings(top.x, top.y, top.z, 0.9f);
                return;
            }
        }
        switch (does) {
            case HANGS -> {
                if (left <= 0) {
                    left = 2 + random.nextFloat() * 7;
                    Mob f = first();
                    double tx = f == this ? home.x() + (random.nextDouble() - 0.5) * 40 : f.x + (random.nextDouble() - 0.5) * 8;
                    double tz = f == this ? home.z() + (random.nextDouble() - 0.5) * 40 : f.z + (random.nextDouble() - 0.5) * 8;
                    swings(tx, home.y() - 2, tz, 0.8f);
                    if (random.nextInt(5) == 0) {
                        pit.sound(Sound.SWINGER_CALL, this, 0.5f, 0.9f + random.nextFloat() * 0.3f);
                    }
                }
            }
            case LOOKS -> {
                turnsTo(lookX, lookZ, dt);
                double d = far(lookX - x, lookY - y, lookZ - z);
                for (Quarry q : pit.quarries) {
                    if (q.there() && away(q) < 16) {
                        q.meets(creature(), false);
                        if (q.speed() > 5 && away(q) < 5) { // not so near, and not so fast
                            scared(q.x(), q.y(), q.z(), 2.5f);
                        }
                    }
                }
                if (d > 7) {
                    if (!swings(lookX, lookY + 3, lookZ, 1)) {
                        left -= 1;
                    }
                } else if (left <= 0) {
                    does = Does.HANGS;
                    left = 2;
                }
            }
            case TAKES -> takes(dt);
            case FLEES -> {
                double a = Math.atan2(z - fearZ, x - fearX);
                if (!swings(x + Math.cos(a) * 9, home.y() + 1, z + Math.sin(a) * 9, 1.7f)) {
                    swings(x + (random.nextDouble() - 0.5) * 9, y + 2, z + (random.nextDouble() - 0.5) * 9, 1.6f);
                }
                if (left <= 0 && afraid <= 0) {
                    does = Does.HANGS;
                    left = 4;
                }
            }
            case SLEEPS -> {
                Mob top = first();
                if (top != this && top instanceof Swinger s && s.does == Does.SLEEPS) {
                    // On the feet of the one over it.
                    int over = 0;
                    for (Mob m : pit.of(home)) {
                        if (m == this) {
                            break;
                        }
                        over += m.dead ? 0 : 1;
                    }
                    chain = Math.min(1, chain + dt * 0.25f);
                    double sway = 0.12 * over * Math.sin(t * 0.6 - over * 0.3);
                    double ty = top.y - over * 1.95;
                    if (!pit.blocked(top.x, ty - 1.2, top.z)) {
                        x += (top.x + sway - x) * Math.min(1, dt * 1.6);
                        y += (ty - y) * Math.min(1, dt * 1.6);
                        z += (top.z - z) * Math.min(1, dt * 1.6);
                        ax = x;
                        ay = y + arm();
                        az = z;
                    }
                }
                if (!night) {
                    does = Does.HANGS;
                    left = random.nextFloat() * 5;
                    double[] g = grip(x, y, z);
                    if (g != null) {
                        ax = g[0];
                        ay = g[1];
                        az = g[2];
                    }
                    fromX = x;
                }
                Quarry q = nearest(3.2);
                if (q != null && !q.quiet() && q.speed() > 2.4) {
                    scared(q.x(), q.y(), q.z(), 6);
                    does = Does.FLEES;
                    left = 6;
                }
            }
        }
    }

    private void turnsTo(double px, double pz, float dt) {
        yaw += Math.clamp(Math.IEEEremainder(Math.atan2(pz - z, px - x) - yaw, 2 * Math.PI), -dt * 3, dt * 3);
    }

    /** Hangs down as far as it can to have it. */
    private void takes(float dt) {
        double tx = wants != null ? wants.x : from != null ? from.x() : x;
        double ty = wants != null ? wants.y : from != null ? from.y() + 1 : y;
        double tz = wants != null ? wants.z : from != null ? from.z() : z;
        turnsTo(tx, tz, dt);
        boolean lost = left <= 0 || wants != null && !pit.keeper.lying().contains(wants) || from != null && (!from.there() || from.glare() <= 0);
        if (lost) {
            does = Does.LOOKS;
            left = 3;
            wants = null;
            from = null;
            return;
        }
        double side = Math.hypot(tx - x, tz - z);
        if (from != null && watched(from, 0.75)) { // seen: it was only looking
            looks(tx, ty, tz);
            from = null;
            return;
        }
        if (side > 1.7) {
            if (!swings(tx, ty + 2.6, tz, 1.25f)) {
                left -= 0.6f;
            }
            return;
        }
        // Down on one arm, or right off the limb and back, if it is far below.
        double low = Math.max(ty + 0.9, ay - 5.2);
        double to = Math.min(ay - arm(), low);
        y += Math.clamp(to - y, -dt * 5, dt * 3);
        x += (tx - x) * Math.min(1, dt * 2);
        z += (tz - z) * Math.min(1, dt * 2);
        if (Math.abs(y - to) < 0.3 && far(tx - x, ty - y, tz - z) < 2.4) {
            Item it = null;
            if (from != null) {
                it = from.snuffed();
                if (it != null) {
                    from.notes("It has your light, and is gone with it.");
                    held = pit.keeper.drop(it, x, y - 1, z, 0, 0, 0);
                }
            } else {
                if (held != null) { // one thing for another
                    held.x = wants.x;
                    held.y = wants.y + 0.2;
                    held.z = wants.z;
                    left0 = held;
                }
                held = wants;
            }
            pit.sound(Sound.SWINGER_CALL, this, 1, 1.6f);
            shows(24);
            Quarry q = nearest(20);
            wants = null;
            from = null;
            if (q != null) {
                scared(q.x(), q.y(), q.z(), 4.5f);
                does = Does.FLEES;
                left = 4.5f;
            } else {
                does = Does.HANGS;
                left = 2;
            }
        }
    }

    /** What it has goes where its foot goes, and can be had back out of it. */
    private void holds() {
        if (held == null) {
            return;
        }
        double c = Math.cos(yaw);
        double s = Math.sin(yaw);
        held.prevX = held.x;
        held.prevY = held.y;
        held.prevZ = held.z;
        held.x = x + (c * 17 + s * 13) * scale;
        held.y = y - 45 * scale;
        held.z = z + (s * 17 - c * 13) * scale;
        held.vx = held.vy = held.vz = 0;
    }

    @Override
    void struck(Quarry by, float harm) {
        super.struck(by, harm);
        held = null; // it needs that foot now
        if (by != null) {
            scared(by.x(), by.y(), by.z(), 8);
            does = Does.FLEES;
            left = 8;
            if (away(by) < 1.9) {
                pit.hit(this, by, KICK);
            }
        }
    }

    @Override
    public void dies(Quarry by) {
        super.dies(by);
        held = null;
    }

    @Override
    Creature creature() {
        return Creature.UNDERSWINGER;
    }

    @Override
    float sight() {
        return 34;
    }

    @Override
    float wary() {
        return 22;
    }

    @Override
    float tough() {
        return 26;
    }

    @Override
    float weight() {
        return 0.6f;
    }

    @Override
    float wide() {
        return 0.35f;
    }

    @Override
    float tall() {
        return 1;
    }

    @Override
    float reach() {
        return 3.6f;
    }

    @Override
    boolean solid() {
        return false;
    }

    @Override
    Sound voice() {
        return Sound.SWINGER_CALL;
    }

    @Override
    int[] crumbs() {
        return new int[]{Inks.FUR_A, Inks.FUR_B, Inks.HIDE};
    }

    @Override
    String doing() {
        return does.name();
    }

    @Override
    Rig pose(double cx, double cy, double cz, float alpha) {
        // Its middle is at its shoulders, a little under the first joint's place.
        Affine b = afloat(cx, cy, cz, alpha);
        if (dead) {
            for (int i = 0; i < 2; i++) {
                rig.joint(CanopyBodies.ARM + i * 2).pitch(-1.6f).roll((i == 0 ? 1 : -1) * 0.5f);
                rig.joint(CanopyBodies.ARM + i * 2 + 1).pitch(-0.7f);
            }
            return rig;
        }
        b.pitch(-lean).move(0, 0, 0);
        float look = does == Does.LOOKS || does == Does.TAKES ? 0.25f * (float) Math.sin(t * 1.1) : does == Does.SLEEPS ? 0.1f : 0.5f * (float) Math.sin(t * 0.5 + slot);
        float nod = does == Does.SLEEPS ? -0.75f : does == Does.LOOKS || does == Does.TAKES ? -0.35f : 0.1f * (float) Math.sin(t * 0.8);
        rig.joint(CanopyBodies.SWING_HEAD).turn(look).pitch(nod).roll(does == Does.LOOKS ? 0.3f * (float) Math.sin(t * 0.7) : 0);
        double c = Math.cos(yaw);
        double s = Math.sin(yaw);
        for (int i = 0; i < 2; i++) {
            boolean reaches = i != hand;
            double k = Math.clamp((swing - 0.22) / 0.3, 0, 1);
            double hx = reaches && swing < 1 || !reaches && swing >= 1 ? ax + (bx - ax) * (reaches ? k : 1) : ax;
            double hy = ay + (by - ay) * (reaches ? k : 0) - (reaches && swing < 1 ? 0.5 * Math.sin(Math.PI * k) : 0);
            double hz = az + (bz - az) * (reaches ? k : 0);
            hx = reaches ? hx : ax;
            float side = (i == 0 ? 1 : -1) * 6 * scale;
            if (does == Does.TAKES && swing >= 1 && reaches && y < ay - arm() - 0.4) {
                hx = x;
                hy = y - 0.4;
                hz = z;
            }
            rig.reach(CanopyBodies.ARM + i * 2, CanopyBodies.ARM + i * 2 + 1, CanopyBodies.HOOKS[i], (float) (hx + s * side - cx), (float) (hy - cy), (float) (hz - c * side - cz), (float) (s * side * 6), -0.4f, (float) (-c * side * 6));
        }
        float kick = swing < 1 ? 0.5f * (float) Math.sin(Math.PI * swing) : 0;
        for (int i = 0; i < 2; i++) {
            float w = 0.12f * (float) Math.sin(t * 1.3 + i * 2);
            rig.joint(CanopyBodies.SHIN + i * 2).pitch((i == 0 ? 0.1f : 0) + w + kick);
            rig.joint(CanopyBodies.SHIN + i * 2 + 1).pitch(-w - kick * 0.6f);
        }
        return rig;
    }

    @Override
    public List<Attack> attacks() {
        return List.of(KICK);
    }
}
