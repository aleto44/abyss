package com.example.abyss.mob;

import com.example.abyss.item.Creature;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Cut;
import com.example.abyss.life.Footing;
import com.example.abyss.sound.Sound;
import java.util.List;

/**
 * A heeler, one of a pack. What they live on is the {@link Trundler}, and nothing has teeth for a trundler once that has shut. A fall opens it. So they learnt to move
 * what they can't bite: they get behind it, on the side away from the gorge, and kick it over the edge, and sail down after it on their fans. Whatever else is on that
 * ground they treat the same. They stand round it with their fans up, on every side but one, and come nearer. Whoever goes where they want has only the edge to fear.
 * Whoever doesn't is pecked, and then kicked, by more of them and more often the longer it takes. Hurt one and it keeps off for a while; kill one, or hurt half of
 * them badly, and it was too dear for all of them.
 */
final class Heeler extends Deep {

    private static final Anatomy BODY = CloudBodies.heeler();
    static final Attack PECK = new Attack("peck", Cut.Way.POINT, false, CloudBodies.HEEL_HEAD, 0.45f, true, 2.6f, Attack.Stopped.TURNED, false, "It pecked at you until you went where it wanted.");
    static final Attack KICK = new Attack("kick", Cut.Way.BLUNT, false, CloudBodies.HEEL_LEG + 1, 0.9f, true, 8, Attack.Stopped.SLOWED, true, "They wanted you over the edge, and you wouldn't go.");

    private enum Does {ROAMS, CIRCLES, STANDS, WINDS, RUSHES, YIELDS, FLEES, DRIVES, DROPS, EATS, SLEEPS}

    private Does does = Does.ROAMS;
    private final Bound legs;
    private float left;
    private float fan;
    private float rattle;
    private float low;
    private double toX;
    private double toZ;
    /** How long they have been at it, how near they have come, how much they have had enough of being ignored, and until when they let be; the first of them counts. */
    private float ring;
    private double near = 15;
    private float anger;
    private double sulks = -99;
    /** What it runs in for: nothing but show, a peck, or a kick. */
    private int means;
    private boolean landed;
    private double yieldX;
    private double yieldZ;
    /** Until when it keeps off, since somebody hurt it. */
    private double shy = -99;
    /** Which way it looks round, and when it does that again: with a jerk, as birds do. */
    private float looks;
    private float wantsLooks;
    private float glance;
    private final Brink brink;
    private boolean sails;

    Heeler(Pit pit, Home home, int slot) {
        super(pit, home, slot, BODY, 1 / 27f);
        Legs.Leg[] l = new Legs.Leg[4];
        for (int k = 0; k < 4; k++) {
            float[] f = CloudBodies.HEEL_FEET[k];
            l[k] = new Legs.Leg(CloudBodies.HEEL_LEG + k * 2, CloudBodies.HEEL_LEG + k * 2 + 1, f[0], f[1], f[2], 0, 0, k < 2 ? 1 : -1, k == 0 || k == 3 ? 0 : 1);
        }
        legs = new Bound(scale, l);
        left = random.nextFloat() * 6;
        brink = new Brink(pit, home);
    }

    /** At night every other one is up the shaft, after the Risers. */
    @Override
    boolean here() {
        return slot % 2 == 0 || pit.hour > 6 && pit.hour < 20.4;
    }

    @Override
    boolean place() {
        for (int i = 0; i < 16; i++) {
            double a = random.nextDouble() * 6.28;
            double r = 1.5 + random.nextDouble() * (4 + i * 0.5);
            if (settle(home.x() + Math.cos(a) * r, home.y(), home.z() + Math.sin(a) * r, 5, 9) && (pit.pictured() || canStep())) {
                abroad = !pit.pictured() && !here();
                return true;
            }
        }
        return super.place();
    }

    /** Long legs, and it lives among boulders: a ledge somebody has to jump for it takes in its stride. */
    @Override
    int steps() {
        return 2;
    }

    @Override
    int drops() {
        return 4;
    }

    /** Only one that can be got to the edge: it takes them no time to see which that is. */
    @Override
    boolean may(Mob m) {
        return !(m instanceof Trundler) || lead().brink.far(m.x, m.y, m.z) < 160;
    }

    private Heeler lead() {
        return (Heeler) first();
    }

    // ------------------------------------------------------------------ the gorge

    /** Which way it is from a place to where the ground ends: the side they leave open. They know their own ground, and the way round what stands on it. */
    private double gorge(double fromX, double fromY, double fromZ) {
        double a = lead().brink.from(fromX, fromY, fromZ);
        return Double.isNaN(a) ? home.along() : a;
    }

    /** Whether somebody has the edge right behind them. */
    private boolean brink(double px, double py, double pz) {
        return over(px, py, pz, gorge(px, py, pz));
    }

    private boolean over(double px, double py, double pz, double a) {
        for (double d = 1.5; d < 6; d += 1.5) {
            double qx = px + Math.cos(a) * d;
            double qz = pz + Math.sin(a) * d;
            if (Double.isNaN(Footing.ground(pit.world, qx, py, qz, 3, 5)) && !pit.blocked(qx, py + 1, qz)) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ what it knows

    @Override
    void minds() {
        if (abroad) {
            return;
        }
        super.minds();
        Heeler f = lead();
        if (does == Does.FLEES || pit.age < f.sulks) {
            at = null;
            return;
        }
        Quarry q = nearest(100);
        boolean sees = false;
        if (q != null && (q.way() == Quarry.Way.GROUND || f.at == q)) {
            // A lamp on open ground is seen for miles; whoever crouches among the stones in the dark isn't.
            double far = q.glare() > 0 && pit.day < 0.5f ? 95 : f.at == q ? 48 : 34;
            sees = sees(q, far, 0.42f);
        }
        if (sees && (away(q) < 60 || f.at == q)) {
            if (f.at == null) {
                f.ring = 0;
                f.near = 15;
                f.anger = 0;
                f.nudge = 4;
                pit.sound(Sound.HEELER_CALL, this, 1, 1);
                pit.cry(this, 60);
            }
            f.at = q;
            f.sawAt = pit.age;
        } else if (sees && f == this && does == Does.ROAMS) {
            toX = q.x(); // what is that, over there?
            toZ = q.z();
            left = 5;
        }
        if (f.at != null && (!f.at.there() || pit.age - f.sawAt > 6)) {
            f.at = null;
        }
        at = f.at;
    }

    private double sawAt = -99;

    @Override
    void lives(float dt) {
        if (abroad || !here() && nearest(46) == null && !pit.pictured()) {
            abroad = !here();
            if (abroad) {
                return;
            }
            super.place();
        }
        left -= dt;
        Heeler f = lead();
        if (leaping(dt)) {
            if (!leapt()) {
                lights(y);
            }
            return;
        }
        if (f == this && (at != null || prey != null || food < HUNGRY + 0.1f)) {
            brink.looks(x, y, z);
        }
        boolean rings = at != null && (does == Does.CIRCLES || does == Does.STANDS || does == Does.WINDS || does == Does.RUSHES || does == Does.YIELDS);
        // The fan shuts when it means it.
        boolean opens = rings && (does == Does.STANDS || away(at) < 14) && does != Does.WINDS && does != Does.RUSHES || does == Does.DROPS && sails;
        fan += ((opens ? 1 : 0) - fan) * Math.min(1, dt * (opens ? 6 : 16));
        low += ((does == Does.EATS || does == Does.ROAMS && left % 5 < 2.5 && Math.hypot(vx, vz) < 0.4 ? 1 : 0) - low) * Math.min(1, dt * 5);
        legs.wantsLies = does == Does.SLEEPS ? 0.8f : 0;
        legs.wantsLow = does == Does.WINDS ? 1 : does == Does.EATS && Math.hypot(vx, vz) < 0.4 ? 1.3f : 0;
        legs.kicks = Math.max(0, legs.kicks - dt * 3.4f);
        legs.dances = does == Does.STANDS && at != null ? (f.near < 9 ? 0.2f + 0.16f * f.anger : 0) : 0;
        rattle -= dt;
        glance -= dt;
        if (glance <= 0) {
            glance = 0.5f + random.nextFloat() * 1.7f;
            wantsLooks = does == Does.ROAMS ? (random.nextFloat() - 0.5f) * 1.9f : (random.nextFloat() - 0.5f) * 0.35f;
        }
        looks += (wantsLooks - looks) * Math.min(1, dt * 17);
        if (fan > 0.6f && rattle <= 0) {
            rattle = 0.7f + random.nextFloat() * 0.8f;
            pit.sound(Sound.HEELER_RATTLE, this, 0.7f, 0.85f + 0.3f * random.nextFloat() + 0.25f * f.anger);
        }
        if (does == Does.DROPS) {
            drops(f, dt);
            return;
        }
        if (at != null && does != Does.FLEES && !rings) {
            does = Does.CIRCLES;
        }
        if (at != null && f == this) {
            presses(dt);
        }
        if (at == null && (does == Does.CIRCLES || does == Does.STANDS || does == Does.WINDS || does == Does.RUSHES || does == Does.YIELDS)) {
            does = Does.ROAMS; // gone, or that was enough
            left = 1;
        }
        if (at != null && at.there() && y - at.y() > 9 && f.anger > 0 && does != Does.FLEES && brink(x, y, z)) {
            sails(at.x(), at.z()); // over it went: they go and see
            return;
        }
        switch (does) {
            case ROAMS -> roams(f);
            case SLEEPS -> {
                stand();
                if (!pit.night || at != null || afraid > 0) {
                    does = Does.ROAMS;
                }
            }
            case CIRCLES, STANDS -> rings(f, dt);
            case WINDS -> {
                stand();
                face(at.x(), at.z(), dt, 7);
                if (left <= 0) {
                    does = Does.RUSHES;
                    left = 1.5f;
                    landed = false;
                }
            }
            case RUSHES -> rushes(f);
            case YIELDS -> {
                go(yieldX, yieldZ, 6);
                if (left <= 0) {
                    does = Does.CIRCLES;
                }
            }
            case FLEES -> {
                go(x * 2 - fearX, z * 2 - fearZ, 8);
                if (left <= 0) {
                    does = Does.ROAMS;
                }
            }
            case DRIVES -> drives(f, dt);
            case EATS -> {
                if (prey == null || !prey.dead || at != null) {
                    does = Does.ROAMS;
                } else if (y - prey.y > 7) {
                    double to = Math.atan2(prey.z - z, prey.x - x);
                    if (over(x, y, z, to) || brink(x, y, z)) {
                        sails(prey.x, prey.z);
                    } else {
                        double a = left > -6 && stuckFor == 0 ? to : gorge(x, y, z);
                        go(x + Math.cos(a) * 8, z + Math.sin(a) * 8, 5);
                    }
                    if (left < -20 || stuckFor > 3) {
                        prey = null;
                        does = Does.ROAMS;
                    }
                } else if (far(prey) > 1.6 + prey.wide()) {
                    go(prey.x, prey.z, 3);
                    if (left < -45) {
                        prey = null;
                    }
                } else {
                    stand();
                    face(prey.x, prey.z, dt, 3);
                    left = 0;
                    if (eats(prey, dt)) {
                        prey = null;
                        does = Does.ROAMS;
                    }
                }
            }
            case DROPS -> {
            }
        }
    }

    // ------------------------------------------------------------------ what they live on

    /** Whether that is something it takes all of them and an edge to open. */
    private static boolean round(Mob m) {
        return m instanceof Trundler && !m.dead;
    }

    private void roams(Heeler f) {
        if (y < home.y() - 8 && (nearest(70) == null || !watched(nearest(70), 0.5) && away(nearest(70)) > 30)) {
            place(); // there is a way up that they know, and nobody has seen it
            return;
        }
        if (f.prey != null && round(f.prey)) {
            does = Does.DRIVES;
            return;
        }
        if (prey != null && prey.dead && food < HUNGRY) {
            does = Does.EATS;
            left = 0;
            return;
        }
        if (prey != null && !prey.dead && f == this) { // what lives there they drive just the same
            toX = prey.x;
            toZ = prey.z;
            go(toX, toZ, 5);
            if (far(prey) < 1.8 && random.nextFloat() < 0.05f) {
                legs.kicks = 1;
                if (bites(prey, 22)) {
                    left = 0;
                }
            }
            return;
        }
        if (pit.night && slot != 0 && f.at == null && !hunts()) {
            does = Does.SLEEPS; // but for one, who stands
            return;
        }
        if (left <= 0) {
            left = 5 + random.nextFloat() * 9;
            double a = random.nextDouble() * 6.28;
            double r = f == this ? 6 + random.nextDouble() * (food < HUNGRY ? 30 : 16) : 1.6 + random.nextDouble() * 3.4;
            boolean below = y < home.y() - 8;
            double ox = below ? x : f == this ? home.x() : f.toX;
            double oz = below ? z : f == this ? home.z() : f.toZ;
            if (ox == 0 && oz == 0) {
                ox = home.x();
                oz = home.z();
            }
            toX = ox + Math.cos(a) * r;
            toZ = oz + Math.sin(a) * r;
        }
        if (stuckFor > 1) { // down in a hole, or up on something
            hops(home.x(), home.y(), home.z());
            left = Math.min(left, 1);
        }
        if (away(toX, toZ) > 1) {
            go(toX, toZ, away(toX, toZ) > 9 && f != this ? 4.6f : 1.7f);
        } else {
            stand();
        }
    }

    /** Behind it, and over with it: each in turn runs in and kicks, and the ones beside it keep it straight. */
    private void drives(Heeler f, float dt) {
        if (f.prey == null || at != null) {
            does = Does.ROAMS;
            return;
        }
        if (!round(f.prey)) {
            f.best = Float.MAX_VALUE;
            // It has gone over. All that is left is to go down after it.
            prey = f.prey;
            food = Math.min(food, HUNGRY * 0.8f);
            does = Does.EATS;
            left = 0;
            shows(50);
            return;
        }
        Trundler it = (Trundler) f.prey;
        double a = gorge(it.x, it.y, it.z);
        double dx = Math.cos(a);
        double dz = Math.sin(a);
        int nr = 0;
        for (Mob m : pit.of(home)) {
            if (m == this) {
                break;
            }
            nr += !m.dead && !m.gone() ? 1 : 0;
        }
        boolean turn = nr == f.whose;
        double behind = (x - it.x) * dx + (z - it.z) * dz;
        double aside = -(x - it.x) * dz + (z - it.z) * dx;
        double d = away(it.x, it.z);
        shows(34);
        if (behind < 0.4 && d < it.wide() + 1.2 && Math.abs(it.y - y) < 2) {
            it.shoved(dx, dz, 5.5f * dt); // with the shoulder, between the kicks: that keeps it straight
        }
        double late = pit.age - f.turned; // no room behind it: from wherever it gets at it, then
        if (turn && (behind < -0.7 && Math.abs(aside) < 1.7 || late > 2)) {
            go(it.x, it.z, 6.5f);
            if (d < it.wide() + 1.3 && Math.abs(it.y - y) < 2.3) {
                legs.kicks = 1;
                landed = true;
                it.kicked(dx - aside * 0.25 * -dz, dz - aside * 0.25 * dx, f.brink.ledge(it.x, it.z) ? 4.2f : 3.6f, f.brink.ledge(it.x, it.z) ? 8 : 1);
                pit.sound(Sound.HEELER_CALL, this, 0.6f, 1.3f);
                f.whose = (f.whose + 1) % Math.max(1, alive());
                f.turned = pit.age;
                left = 0.5f;
            } else if (late > 2 && stuckFor > 0 && !falls) {
                hops(it.x, it.y, it.z);
            } else if (late > 7) {
                f.whose = (f.whose + 1) % Math.max(1, alive());
                f.turned = pit.age;
            }
            return;
        }
        // Round to its place: the next one straight behind it, the others to both sides.
        double off = turn ? 0 : (nr % 2 == 0 ? 1 : -1) * (1.2 + 0.8 * (nr / 2));
        double back = turn ? 3.4 : 1.9;
        double tx = it.x - dx * back - dz * off;
        double tz = it.z - dz * back + dx * off;
        if (behind > 0 && Math.abs(aside) < 3) {
            tx = it.x - dz * 4 * Math.signum(aside == 0 ? 1 : aside); // not through it
            tz = it.z + dx * 4 * Math.signum(aside == 0 ? 1 : aside);
        }
        double to = away(tx, tz);
        if (to > 0.7) {
            go(tx, tz, (float) Math.clamp(to * 1.6, 2, 7));
        } else {
            stand();
            face(it.x, it.z, dt, 5);
        }
        if (stuckFor > 0 && !falls) {
            hops(tx, it.y, tz);
        }
        float now = f.brink.far(it.x, it.y, it.z);
        if (now < f.best - 1.5f) {
            f.best = now;
            f.drove = 0;
        }
        f.drove += dt / Math.max(1, alive()) * (now == Float.MAX_VALUE ? 3 : 1);
        if (f.drove > 30) { // it won't go: something is in the way
            f.drove = 0;
            f.best = Float.MAX_VALUE;
            f.prey = null;
            food = Math.max(food, HUNGRY + 0.15f);
        }
    }

    /** Stands where it has come down. */
    private void lights(double g) {
        double px = wasX;
        double py = wasY;
        double pz = wasZ;
        if (!settle(x, g, z, 1, 1)) {
            falls = true;
        }
        wasX = px;
        wasY = py;
        wasZ = pz;
    }

    /** Up or down a ledge in one leap, to there or somewhere on the way. */
    private void hops(double tx, double ty, double tz) {
        stuckFor = 0;
        double to = Math.atan2(tz - z, tx - x);
        double most = Math.min(6, away(tx, tz));
        for (double d = most; d > 1; d -= 0.8) {
            for (int side = 0; side < 5; side++) {
                double a = to + (side + 1) / 2 * (side % 2 == 0 ? 0.5 : -0.5);
                double px = x + Math.cos(a) * d;
                double pz = z + Math.sin(a) * d;
                double g = Footing.ground(pit.world, px, y, pz, 9, 5);
                if (Double.isNaN(g) || Math.abs(g - y) < 1 && d < 2 || pit.blocked(px, g + 1.6, pz) || pit.blocked(px, g + 2.3, pz)) {
                    continue;
                }
                if (leaps(px, g, pz, (float) (0.42 + 0.05 * d + 0.05 * Math.abs(g - y)), (float) (0.9 + 0.5 * Math.max(0, g - y)))) {
                    pit.sound(Sound.HEELER_CALL, this, 0.4f, 1.5f);
                    return;
                }
            }
        }
    }

    private int whose;
    private double turned = -99;
    private float drove;
    /** How near to the edge they have had it. */
    private float best = Float.MAX_VALUE;

    private int alive() {
        int n = 0;
        for (Mob m : pit.of(home)) {
            n += !m.dead && !m.gone() ? 1 : 0;
        }
        return n;
    }

    // ------------------------------------------------------------------ down on their fans

    /** Off the edge, to where something lies at the bottom. */
    private void sails(double px, double pz) {
        toX = px;
        toZ = pz;
        does = Does.DROPS;
        sails = false;
        left = 0;
        double a = Math.atan2(pz - z, px - x);
        leap((float) Math.cos(a) * 5.5f, 8, (float) Math.sin(a) * 5.5f);
        pit.sound(Sound.HEELER_CALL, this, 0.9f, 1.2f);
    }

    private void drops(Heeler f, float dt) {
        if (!falls && left < -0.3) {
            sails = false;
            does = prey != null && prey.dead ? Does.EATS : Does.ROAMS;
            left = 0;
            return;
        }
        sails = left < -0.35;
    }

    /** The fan carries it: down no faster than somebody runs, and to where it wants. */
    @Override
    boolean drifts(float dt) {
        if (does != Does.DROPS || !sails || dead || pit.world == null) {
            return super.drifts(dt);
        }
        double d = Math.max(0.1, away(toX, toZ));
        double go = Math.min(6, 0.5 + d);
        vx += (float) ((toX - x) / d * go - vx) * Math.min(1, dt * 1.5f);
        vz += (float) ((toZ - z) / d * go - vz) * Math.min(1, dt * 1.5f);
        // Out over it first, and then down.
        vy += ((d > 2.5 ? -1.6f : -6.5f) + (float) Math.sin(t * 2.3) - vy) * Math.min(1, dt * 3);
        yaw += Math.clamp(Math.IEEEremainder(Math.atan2(toZ - z, toX - x) - yaw, 2 * Math.PI), -2 * dt, 2 * dt);
        double nx = x + vx * dt;
        double nz = z + vz * dt;
        if (!pit.blocked(nx, y + 0.6, nz) && !pit.blocked(nx, y + 1.8, nz)) {
            x = nx;
            z = nz;
        } else {
            vx *= -0.4f;
            vz *= -0.4f;
        }
        double ny = y + vy * dt;
        if (pit.missing(x, ny, z)) {
            return true;
        }
        double g = Footing.ground(pit.world, x, y, z, 1, 1);
        if (!Double.isNaN(g) && ny <= g + 0.05) {
            falls = false;
            lights(g);
            sails = false;
            vy = 0;
            does = prey != null && prey.dead ? Does.EATS : Does.ROAMS;
            left = 0;
            pit.sound(Sound.THUD, this, 0.3f, 1.4f);
            return true;
        }
        y = ny;
        return true;
    }

    // ------------------------------------------------------------------ somebody who won't go

    /** The first of them has it in hand: how near they stand, who runs in and what for, and when it isn't worth it. */
    private void presses(float dt) {
        int stand = 0;
        for (Mob m : pit.of(home)) {
            stand += m instanceof Heeler h && !m.dead && h.does == Does.STANDS ? 1 : 0;
        }
        double a = gorge(at.x(), at.y(), at.z());
        double dx = Math.cos(a);
        double dz = Math.sin(a);
        double goes = velocity(dx, dz);
        boolean brink = brink(at.x(), at.y(), at.z());
        // Whoever goes where they want is let go there. Whoever stands is told again, and whoever comes the other way is told harder.
        if (stand > 1 || anger > 0.3f) {
            anger = Math.clamp(anger + dt * (goes > 0.8 && !brink ? -0.09f : goes < -0.8 ? 0.085f : 0.05f), 0, 1);
        }
        ring += stand > 0 ? dt : dt * 3; // nobody gets to them: that isn't worth much of a day
        near = Math.max(4.2, near - dt * (stand > 1 ? 0.55 + 0.5 * anger : 0.1));
        if (ring > 170) {
            sulks(120);
            return;
        }
        nudge -= dt;
        if (nudge > 0 || stand == 0 || near > 11 && anger < 0.4f) {
            return;
        }
        // At the edge there is no more waiting.
        nudge = brink ? 0.8f + random.nextFloat() * 0.5f : 3.6f - 2.5f * anger + random.nextFloat();
        int most = anger > 0.65f || brink && anger > 0.3f ? 2 : 1;
        for (int i = 0; i < most; i++) {
            Heeler best = null;
            double least = 1e9;
            for (Mob m : pit.of(home)) {
                if (m instanceof Heeler h && !m.dead && h.does == Does.STANDS && pit.age > h.shy) {
                    double score = random.nextDouble() * 2 + (h.watched(at, 0.6) ? 2.5 : 0) + ((m.x - at.x()) * dx + (m.z - at.z()) * dz) * 0.4;
                    if (score < least) {
                        least = score;
                        best = h;
                    }
                }
            }
            if (best != null) {
                best.does = Does.WINDS;
                best.left = 0.34f + 0.2f * random.nextFloat();
                best.means = anger < 0.22f ? 0 : anger < 0.5f && !brink ? 1 : random.nextFloat() < 0.75f ? 2 : 1;
                pit.sound(Sound.HEELER_CALL, best, 0.8f, 1.35f);
            }
        }
    }

    private double velocity(double dx, double dz) {
        double vx = pit.age - knew < 1 && pit.age > knew ? (at.x() - knewX) / (pit.age - knew) : 0;
        double vz = pit.age - knew < 1 && pit.age > knew ? (at.z() - knewZ) / (pit.age - knew) : 0;
        if (pit.age - knew > 0.5 || pit.age < knew) {
            knew = pit.age;
            knewX = at.x();
            knewZ = at.z();
            goes = vx * dx + vz * dz;
        }
        return goes;
    }

    private double knew = -99;
    private double knewX;
    private double knewZ;
    private double goes;

    private void sulks(float seconds) {
        sulks = pit.age + seconds;
        anger = 0;
        for (Mob m : pit.of(home)) {
            if (m instanceof Heeler h && !m.dead) {
                h.at = null;
                h.does = Does.ROAMS;
                h.left = 3;
                h.toX = home.x();
                h.toZ = home.z();
            }
        }
    }

    private float nudge = 4;
    private double stays = -99;

    private void rushes(Heeler f) {
        double d = away(at);
        double stop = means == 0 ? 3.1 : 0;
        go(at.x(), at.z(), 9);
        if (!landed && means == 0 && d < stop) {
            landed = true; // so far, and no further: this time
            legs.kicks = 0.7f;
            pit.sound(Sound.THUD, this, 0.4f, 1.5f);
        } else if (!landed && means > 0 && d < 3.4) {
            Attack with = means == 2 ? KICK : PECK;
            if (means == 2) {
                legs.kicks = 1;
            }
            if (gets(at, with, 0)) {
                landed = true;
                pit.hit(this, at, with);
                if (means == 2) {
                    at.notes("They mean it. They want you over there, where the ground stops.");
                }
            }
        }
        if (left <= 0 || landed || d < 0.8) {
            does = Does.YIELDS;
            left = 0.9f;
            yields(at);
        }
    }

    /** Stands in its place in the ring, or goes there; the open side is the gorge's. */
    private void rings(Heeler f, float dt) {
        int all = 0;
        int nr = 0;
        for (Mob m : pit.of(home)) {
            if (!m.dead && !m.gone()) {
                nr = m == this ? all : nr;
                all++;
            }
        }
        double spread = all < 2 ? 0 : (nr / (all - 1.0) - 0.5) * 2 * 1.85;
        double a = gorge(at.x(), at.y(), at.z()) + Math.PI + spread;
        double r = f.near + (pit.age < shy ? 5 : 0);
        double tx = at.x() + Math.cos(a) * r;
        double tz = at.z() + Math.sin(a) * r;
        double d = away(tx, tz);
        double from = away(at);
        // Somebody walks straight at it: it skips aside, and the one behind them has its turn.
        if (from < 4.4 && at.speed() > 1.2 && watched(at, 0.85) && does == Does.STANDS) {
            does = Does.YIELDS;
            left = 0.8f;
            yields(at);
            f.nudge = Math.min(f.nudge, 0.35f);
            pit.sound(Sound.HEELER_CALL, this, 0.7f, 1.5f);
            shows(20);
            return;
        }
        if (stuckFor > 1) {
            stuckFor = 0;
            stays = pit.age + 3 + random.nextDouble() * 4;
        }
        if (d > (does == Does.STANDS ? 2.4 : 0.9)) {
            if (pit.age < stays) { // a ledge between them: as near as it gets is its place then, and it tries another way after that
                does = from < f.near + 5 ? Does.STANDS : Does.CIRCLES;
                stand();
                face(at.x(), at.z(), dt, 5);
                return;
            }
            does = Does.CIRCLES;
            // Round, not through.
            double b = Math.atan2(z - at.z(), x - at.x());
            double by = Math.IEEEremainder(a - b, 2 * Math.PI);
            if (Math.abs(by) > 0.5 && from < f.near + 6) {
                double c = b + Math.signum(by) * 0.45;
                double wide = Math.max(f.near, from);
                tx = at.x() + Math.cos(c) * wide;
                tz = at.z() + Math.sin(c) * wide;
            }
            go(tx, tz, d > 7 ? 6.6f : 4);
        } else {
            does = Does.STANDS;
            stand();
            face(at.x(), at.z(), dt, 5);
            if (fan > 0.8f) {
                shows(26);
            }
        }
    }

    private void yields(Quarry q) {
        double b = Math.atan2(z - q.z(), x - q.x()) + (slot % 2 == 0 ? 0.8 : -0.8);
        yieldX = x + Math.cos(b) * 6;
        yieldZ = z + Math.sin(b) * 6;
    }

    /** The one that is hurt keeps off, and the others are only the angrier for a while. But they count. */
    @Override
    void struck(Quarry by, float harm) {
        super.struck(by, harm);
        Heeler f = lead();
        shy = pit.age + 5 + random.nextDouble() * 4;
        if (by == null) {
            scared(fearX, fearY, fearZ, 5);
            return;
        }
        if (f.at == null) {
            f.at = by;
            f.sawAt = pit.age;
            f.near = 9;
        }
        at = f.at;
        does = Does.YIELDS;
        left = 1.6f;
        yields(by);
        f.anger = Math.min(1, f.anger + 0.18f);
        f.nudge = Math.max(f.nudge, 1.3f); // that made them stop and look, for a breath
        pit.sound(Sound.HEELER_CALL, this, 1, 1.7f);
        int badly = 0;
        int all = 0;
        for (Mob m : pit.of(home)) {
            all++;
            badly += m.dead || m.hurt > m.tough() * 0.45f ? 1 : 0;
        }
        if (badly * 2 > all) {
            breaks(by.x(), by.z());
        }
    }

    /** All of them are off, and won't be back for a good while. */
    private void breaks(double fx, double fz) {
        for (Mob m : pit.of(home)) {
            if (m instanceof Heeler h && !m.dead) {
                h.does = Does.FLEES;
                h.left = 6 + h.random.nextFloat() * 5;
                h.afraid = 8;
                h.fearX = fx;
                h.fearY = y;
                h.fearZ = fz;
                h.at = null;
                h.anger = 0;
                h.sulks = pit.age + 150;
            }
        }
        pit.sound(Sound.HEELER_CALL, this, 1, 1.8f);
    }

    @Override
    public void dies(Quarry by) {
        super.dies(by);
        breaks(by == null ? x : by.x(), by == null ? z : by.z());
    }

    @Override
    void scared(double fx, double fy, double fz, float seconds) {
        super.scared(fx, fy, fz, seconds);
        if (does == Does.ROAMS || does == Does.SLEEPS || does == Does.EATS || does == Does.DRIVES) {
            does = Does.FLEES;
            left = Math.min(6, seconds);
        }
    }

    @Override
    void follows(float dt) {
        if (!abroad) {
            legs.tick(this, dt);
        }
    }

    @Override
    boolean hunts() {
        return !dead && !abroad && (at != null || super.hunts());
    }

    @Override
    Creature creature() {
        return Creature.HEELERS;
    }

    @Override
    float sight() {
        return 40;
    }

    @Override
    float dark() {
        return 0.5f;
    }

    @Override
    float ears() {
        return 10;
    }

    @Override
    float tough() {
        return 62;
    }

    @Override
    float weight() {
        return 1.2f;
    }

    @Override
    float wide() {
        return 9 * scale;
    }

    @Override
    float tall() {
        return 64 * scale;
    }

    /** It lands on its feet from higher than most. */
    @Override
    int lands() {
        return 9;
    }

    @Override
    float reach() {
        return 1.9f;
    }

    @Override
    double turns() {
        return 6.5;
    }

    @Override
    Sound voice() {
        return Sound.HEELER_CALL;
    }

    @Override
    int[] crumbs() {
        return Bits.FEATHER;
    }

    @Override
    List<Item> leaves() {
        return List.of(one(Kind.MEAT));
    }

    @Override
    String doing() {
        return abroad ? "ABROAD" : leapt() ? "LEAPS" : does.name();
    }

    /** How angry the pack is, for checks. */
    float anger() {
        return lead().anger;
    }

    @Override
    Rig pose(double cx, double cy, double cz, float alpha) {
        Affine b = legs.body(this, cx, cy, cz, alpha, 0.7f);
        float breath = 0.035f * (float) Math.sin(t * 2.1 + slot);
        boolean sails = does == Does.DROPS && this.sails;
        if (sails) {
            b.pitch(-0.3f + 0.06f * (float) Math.sin(t * 1.9)).roll(0.12f * (float) Math.sin(t * 1.4 + slot));
        }
        if (does == Does.EATS) {
            b.pitch(0.3f * low);
        }
        float neck = legs.neck(alpha);
        rig.joint(CloudBodies.HEEL_NECK).pitch((does == Does.EATS ? 1.75f : 1.15f) * low + neck * 0.75f + breath).turn(looks * 0.45f * (1 - low));
        rig.joint(CloudBodies.HEEL_HEAD).pitch(0.25f * low + neck * 0.35f + (does == Does.EATS ? 0.35f * (float) Math.sin(t * 9) : does == Does.RUSHES && means == 1 ? 0.35f : 0)).turn(looks * 0.55f);
        float shake = fan > 0.5f ? 0.05f * (float) Math.sin(t * 31) : 0;
        Affine open = rig.joint(CloudBodies.FAN).roll(shake).pitch(-0.5f * low - neck * 0.5f - (sails ? 1.25f : 0));
        Affine shut = rig.joint(CloudBodies.FOLDED);
        if (fan < 0.12f) {
            open.hide();
        } else {
            open.scale((0.35f + 0.65f * fan) * (sails ? 1.35f : 1));
            shut.hide();
        }
        rig.joint(CloudBodies.HEEL_TAIL).pitch(0.75f * fan * (sails ? 0.3f : 1) + legs.tail(alpha)).turn(fan > 0.5f && !sails ? 0.16f * (float) Math.sin(t * 43) : 0.2f * (float) Math.sin(t * 1.7));
        legs.reach(this, cx, cy, cz, alpha);
        return rig;
    }

    @Override
    public List<Attack> attacks() {
        return List.of(PECK, KICK);
    }
}
