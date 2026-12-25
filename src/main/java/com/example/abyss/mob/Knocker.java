package com.example.abyss.mob;

import com.example.abyss.item.Creature;
import com.example.abyss.item.Item;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Cut;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.voxel.VoxelType;
import java.util.ArrayList;
import java.util.List;

/**
 * A Knocker. It lives in the rock, knocks on it, and hears what is hollow and what walks there; somebody who digs it hears from further than anything. Then it digs, as
 * straight as it can, and what it digs stays. It knocks as it comes, quicker the nearer it is. When that stops, it is behind the last block. Out in the open it has one
 * swing; if that goes into the stone, its hammer is fast there for three seconds.
 */
final class Knocker extends Deep {

    private static final Anatomy BODY = GardenBodies.knocker();
    /** Blocks a second through rock, and how many blocks it digs at the most before it has had enough of it. */
    private static final double DIGS = 1.25;
    private static final int MOST = 420;
    static final float STUCK = 3;

    private enum Does {LISTENS, DIGS, WAITS, OUT, STRIKES, STUCK, EATS, BACK, DONE}

    private Does does = Does.LISTENS;
    /** What it made on its way, from its hole on: it goes back the same way. */
    private final List<double[]> way = new ArrayList<>();
    private double toX;
    private double toY;
    private double toZ;
    private double heardAt = -99;
    private Mob walks;
    private float left;
    private float knocks;
    private int dug;
    private float digs;
    private float swing;
    private boolean hit;
    private float walk;
    /** Where it came out. */
    private double holeX;
    private double holeY;
    private double holeZ;
    private boolean inRock = true;

    Knocker(Pit pit, Home home, int slot) {
        super(pit, home, slot, BODY, ThroatBodies.SMALL);
        wings = true;
        food = 0.3f + 0.4f * random.nextFloat();
        left = 3 + random.nextFloat() * 6;
    }

    @Override
    boolean place() {
        for (int i0 = 0; i0 < 200 && !pit.pictured(); i0++) {
            // Straight in, and if there is no room for it there, a little to one side.
            int back = i0 % 40;
            double to = home.along() + new double[]{0, 0.35, -0.35, 0.7, -0.7}[i0 / 40];
            double px = home.x() - Math.cos(to) * back;
            double pz = home.z() - Math.sin(to) * back;
            if (pit.missing(px, home.y() + 1, pz)) {
                continue;
            }
            boolean all = true;
            for (int i = 0; i < 9 && all; i++) {
                all = pit.blocked(px + (i % 3 - 1) * 2.5, home.y() + 1 + (i / 3 - 1) * 2.5, pz) && pit.blocked(px, home.y() + 1 + (i / 3 - 1) * 2.5, pz + (i % 3 - 1) * 2.5);
            }
            if (all) {
                x = wasX = px;
                y = wasY = home.y();
                z = wasZ = pz;
                yaw = wasYaw = home.along();
                holeX = x;
                holeY = y;
                holeZ = z;
                return true;
            }
        }
        if (!pit.pictured()) {
            return false;
        }
        inRock = false;
        wings = false;
        does = Does.OUT;
        left = 60;
        holeX = home.x();
        holeY = home.y();
        holeZ = home.z();
        return settle(home.x(), home.y(), home.z(), 3, 5);
    }

    // ------------------------------------------------------------------ what it hears

    /** Somebody or something that walks, or digs, or lies hollow; or nothing. */
    private boolean listens() {
        double best = 0;
        for (Quarry q : pit.quarries) {
            if (!q.there() || q.quiet() || q.way() != Quarry.Way.GROUND && q.way() != Quarry.Way.ROPE || q.speed() < 0.4) {
                continue;
            }
            double d = away(q);
            double hears = 9 + 5 * Math.min(3, q.speed());
            if (d < hears && 1 - d / hears > best) {
                best = 1 - d / hears;
                to(q.x(), q.y(), q.z());
                walks = null;
                at = q;
            }
        }
        // A pick on stone goes through all of it.
        Pit.Heard h = pit.heard(this, 2.4f, 12);
        if (h != null && far(h.x() - x, h.y() - y, h.z() - z) < 96) {
            double w = 1.3 - far(h.x() - x, h.y() - y, h.z() - z) / 96;
            if (w > best) {
                best = w;
                to(h.x(), h.y() - 0.8, h.z());
                walks = null;
            }
        }
        if (best == 0 && food < 0.45f && dug < MOST / 2 && prey == null) {
            for (Mob m : pit.near(this, 26)) {
                if (!m.dead && !m.wings && Web.eats(creature(), m.creature()) && Math.hypot(m.vx, m.vz) > 0.3 && m.weight() < 3) {
                    walks = m;
                    to(m.x, m.y, m.z);
                    best = 0.4;
                    break;
                }
            }
        }
        if (best > 0) {
            heardAt = pit.age;
        }
        return best > 0;
    }

    private void to(double px, double py, double pz) {
        toX = px;
        toY = py;
        toZ = pz;
    }

    // ------------------------------------------------------------------ what it does

    @Override
    void minds() {
        if (does == Does.LISTENS || does == Does.DIGS) {
            boolean heard = listens();
            if (does == Does.LISTENS && heard && dug < MOST && hurt < tough() * 0.5f) {
                does = Does.DIGS;
                left = 1;
            }
        } else if (does == Does.OUT) {
            Quarry q = nearest(pit.night ? 18 : 6);
            at = q != null && (away(q) < 2.4 || q.speed() > 0.5 && !q.quiet()) ? q : at != null && away(at) < 18 && pit.age - heardAt < 4 ? at : null;
            if (at != null && q == at && q.speed() > 0.5) {
                heardAt = pit.age;
            }
        }
    }

    @Override
    void lives(float dt) {
        left -= dt;
        knocks -= dt;
        swing = Math.max(0, swing - dt);
        double fast = Math.hypot(vx, vz);
        walk += dt * (float) fast * 3.4f;
        switch (does) {
            case LISTENS -> {
                if (knocks <= 0) { // three, and a long time nothing
                    knocks = 0.42f;
                    if (--series < 0) {
                        series = 2 + random.nextInt(3);
                        knocks = 9 + random.nextFloat() * 16;
                    }
                    pit.sound(Sound.KNOCKER_TAP, this, 0.5f, 0.95f);
                    for (Quarry q : pit.quarries) {
                        if (q.there() && away(q) < 34) {
                            q.meets(creature(), false);
                        }
                    }
                }
            }
            case DIGS -> tunnels(dt);
            case WAITS -> {
                // Not a sound. It is right behind it.
                if (left <= 0) {
                    if (lamp(toX, toY, toZ) || lamp(x + Math.cos(yaw) * 2, y, z + Math.sin(yaw) * 2)) {
                        left = 2.5f;
                        if (random.nextInt(5) == 0) {
                            turnsBack();
                        }
                    } else {
                        breaks();
                    }
                }
            }
            case OUT -> hunts(dt);
            case STRIKES -> {
                stand();
                vx *= 0.8f;
                vz *= 0.8f;
                if (left < 0.42f && !hit) {
                    hit = true;
                    comesDown();
                }
                if (left <= 0 && does == Does.STRIKES) {
                    does = Does.OUT;
                    left = 4;
                }
            }
            case STUCK -> {
                stand();
                if (left <= 0) {
                    does = Does.OUT;
                    left = 3;
                    pit.sound(Sound.KNOCKER_GRUNT, this, 0.8f, 0.9f);
                }
            }
            case EATS -> {
                stand();
                if (prey == null || eats(prey, dt) || nearest(5) != null && !pit.night) {
                    turnsBack();
                }
            }
            case BACK, DONE -> goesBack(dt);
        }
    }

    private int series = 3;

    /** On through the rock, straight to where it heard that. */
    private void tunnels(float dt) {
        if (walks != null && !walks.dead && pit.age - heardAt < 8) {
            to(walks.x, walks.y, walks.z);
        }
        double dx = toX - x;
        double dy = toY - y;
        double dz = toZ - z;
        double level = Math.hypot(dx, dz);
        double d = Math.max(0.01, far(dx, dy, dz));
        // Never steeper than somebody can walk, unless it is right over or under it.
        if (level > 2) {
            dy = Math.clamp(dy, -0.7 * level, 0.7 * level);
        }
        double l = Math.max(0.01, far(dx, dy, dz));
        yaw += Math.clamp(Math.IEEEremainder(Math.atan2(dz, dx) - yaw, 2 * Math.PI), -2 * dt, 2 * dt);
        if (knocks <= 0) {
            knocks = (float) Math.clamp(d / 26, 0.22, 1.1);
            pit.sound(Sound.KNOCKER_TAP, this, (float) Math.clamp(1.2 - d / 60, 0.5, 1), 1);
        }
        if (d < 1.2 || dug > MOST) {
            // There was something here, and isn't any more.
            if (pit.age - heardAt > 5 || dug > MOST) {
                turnsBack();
                return;
            }
        }
        double nx = x + dx / l * DIGS * dt * lame();
        double ny = y + dy / l * DIGS * dt * lame();
        double nz = z + dz / l * DIGS * dt * lame();
        // What is behind the next block?
        double ax = x + dx / l * 1.9;
        double ay = y + 0.9 + dy / l * 1.6;
        double az = z + dz / l * 1.9;
        if (!pit.missing(ax, ay, az) && !pit.blocked(ax, ay, az) && !pit.blocked(ax, ay + 0.7, az)) {
            does = Does.WAITS;
            left = 2.2f + random.nextFloat() * 1.4f;
            return;
        }
        if (!clears(nx, ny, nz)) {
            turnsBack();
            return;
        }
        x = nx;
        y = ny;
        z = nz;
        if (way.isEmpty() || far(x - way.getLast()[0], y - way.getLast()[1], z - way.getLast()[2]) > 0.8) {
            way.add(new double[]{x, y, z});
        }
    }

    /** Digs away what is in its way at a place; false if that can't be dug. */
    private boolean clears(double px, double py, double pz) {
        for (int by = (int) Math.floor(py + 0.05); by <= (int) Math.floor(py + 1.95); by++) {
            for (int bx = (int) Math.floor(px - 0.55); bx <= (int) Math.floor(px + 0.55); bx++) {
                for (int bz = (int) Math.floor(pz - 0.55); bz <= (int) Math.floor(pz + 0.55); bz++) {
                    int id = pit.world.getBlock(bx, by, bz);
                    if (id < 0) {
                        return false;
                    }
                    if (id == VoxelType.AIR.ordinal()) {
                        continue;
                    }
                    if (VoxelType.isWater(id) || !pit.keeper.dig(bx, by, bz)) {
                        return false; // water it leaves where it is
                    }
                    dug++;
                    pit.bits.burst(bx + 0.5, by + 0.5, bz + 0.5, Bits.DUST, 5, 1.4f, random);
                }
            }
        }
        return true;
    }

    /** The last block goes, and it is there. */
    private void breaks() {
        double c = Math.cos(yaw);
        double s = Math.sin(yaw);
        for (double far = 0.5; far < 2.3; far += 0.6) {
            clears(x + c * far, y, z + s * far);
        }
        holeX = x + c * 1.6;
        holeY = y;
        holeZ = z + s * 1.6;
        inRock = false;
        wings = false;
        does = Does.OUT;
        left = pit.night ? 40 : 7;
        heardAt = pit.age;
        at = nearest(8);
        pit.sound(Sound.KNOCKER_BREAKS, this, 1, 1);
        pit.cry(this, 60);
        shows(40);
        pit.bits.burst(x + c * 1.5, y + 1, z + s * 1.5, Bits.DUST, 40, 4, random);
        if (at == null && walks != null && !walks.dead && far(walks) < 3) {
            if (bites(walks, 60)) {
                prey = walks;
                does = Does.EATS;
            }
            walks = null;
        }
    }

    private void hunts(float dt) {
        double off = away(holeX, holeZ);
        boolean near = at != null && (pit.night || off < 3.4 || away(at) < 2.6);
        if (at != null && lamp(x, y, z) && (!pit.night || away(at) > 2.2) && !pit.pictured()) {
            turnsBack(); // it can't bear that
            pit.sound(Sound.KNOCKER_GRUNT, this, 1, 1.2f);
            return;
        }
        if (left <= 0 && !pit.pictured() || hurt > tough() * 0.6f) {
            turnsBack();
            return;
        }
        if (!near) {
            stand();
            return;
        }
        double d = away(at);
        face(at.x(), at.z(), dt, 2.6);
        if (d < 2.3 && Math.abs(at.y() - y) < 2.2) {
            does = Does.STRIKES;
            left = 1.15f;
            hit = false;
            stand();
            pit.sound(Sound.KNOCKER_GRUNT, this, 0.7f, 1);
        } else {
            go(at.x(), at.z(), pit.night ? 3.1f : 2);
        }
    }

    /** The hammer comes down: on somebody, or into the stone. */
    private void comesDown() {
        Quarry q = nearest(4);
        if (q != null && gets(q, HAMMER, 1.2)) {
            pit.hit(this, q, HAMMER);
            pit.sound(Sound.KNOCKER_HAMMER, this, 0.8f, 0.9f);
            return;
        }
        does = Does.STUCK;
        left = STUCK;
        pit.sound(Sound.KNOCKER_HAMMER, this, 1, 1.1f);
        double c = Math.cos(yaw);
        double s = Math.sin(yaw);
        pit.bits.burst(x + c * 1.3, y + 0.5, z + s * 1.3, Bits.DUST, 24, 3, random);
        shows(30);
    }

    private void turnsBack() {
        does = hurt > tough() * 0.6f ? Does.DONE : Does.BACK;
        prey = null;
        walks = null;
        at = null;
        left = 30;
    }

    /** Down its own way, to where it listens. */
    private void goesBack(float dt) {
        if (!inRock) {
            double d = away(holeX, holeZ);
            go(holeX, holeZ, 3.4f);
            if (d < 0.9 || left < 0 && nearest(30) == null) {
                inRock = true;
                wings = true;
                x = holeX;
                y = holeY;
                z = holeZ;
            }
            return;
        }
        if (way.isEmpty()) {
            does = Does.LISTENS;
            left = 5;
            knocks = 20;
            return;
        }
        double[] p = way.getLast();
        double d = far(p[0] - x, p[1] - y, p[2] - z);
        double go = 2.6 * dt;
        if (d < go * 1.5) {
            way.removeLast();
            // It keeps the last stretch for the next time, or it would dig all of it anew.
            if (way.size() < 3) {
                way.clear();
            }
            return;
        }
        x += (p[0] - x) / d * go;
        y += (p[1] - y) / d * go;
        z += (p[2] - z) / d * go;
        yaw += Math.clamp(Math.IEEEremainder(Math.atan2(p[2] - z, p[0] - x) - yaw, 2 * Math.PI), -3 * dt, 3 * dt);
    }

    @Override
    void struck(Quarry by, float harm) {
        super.struck(by, harm);
        if (by != null && does != Does.STUCK && does != Does.STRIKES) {
            at = by;
            heardAt = pit.age;
        }
        if (hurt > tough() * 0.6f && does != Does.STUCK) {
            turnsBack();
        }
    }

    @Override
    boolean hunts() {
        return !dead && (does == Does.DIGS || does == Does.WAITS || does == Does.OUT && at != null || does == Does.STRIKES);
    }

    @Override
    boolean busy() {
        return hunts();
    }

    /** What its teeth and its hammer are for is stone. */
    @Override
    boolean lives(double px, double py, double pz) {
        return true;
    }

    @Override
    Creature creature() {
        return Creature.KNOCKER;
    }

    @Override
    float sight() {
        return 0;
    }

    @Override
    float ears() {
        return 40;
    }

    @Override
    float tough() {
        return 130;
    }

    @Override
    float weight() {
        return 2.4f;
    }

    @Override
    float wide() {
        return 0.46f;
    }

    @Override
    float tall() {
        return 1.8f;
    }

    @Override
    float reach() {
        return 2;
    }

    @Override
    Sound voice() {
        return Sound.KNOCKER_GRUNT;
    }

    @Override
    int[] crumbs() {
        return Bits.FUR;
    }

    @Override
    List<Item> leaves() {
        return List.of(one(com.example.abyss.item.Kind.KNUCKLE), one(com.example.abyss.item.Kind.HIDE));
    }

    @Override
    String doing() {
        return does.name();
    }

    @Override
    Rig pose(double cx, double cy, double cz, float alpha) {
        Rig r = rig;
        Affine b = afloat(cx, cy, cz, alpha);
        boolean strikes = does == Does.STRIKES;
        boolean fast = does == Does.STUCK;
        // The hammer goes up for most of a second, and down in a moment.
        float up = strikes ? left > 0.42f ? Math.min(1, (1.15f - left) / 0.55f) : Math.max(0, left / 0.42f - 0.7f) * 2 : 0;
        float moving = (float) Math.min(1, Math.hypot(vx, vz) / 1.2 + (does == Does.DIGS || does == Does.BACK && inRock ? 0.6 : 0));
        float step = (float) Math.sin(walk + (inRock ? t * 5 : 0));
        b.move(0, 17 + Math.abs(step) * 1.4f * moving, -9).pitch(-0.25f * up + (fast ? 0.5f : strikes && left < 0.42f ? 0.45f : moving * 0.18f) + 0.02f * (float) Math.sin(t * 1.7)).roll(0.09f * step * moving);
        float hears = does == Does.LISTENS || does == Does.WAITS || does == Does.OUT && at == null ? 1 : 0;
        r.joint(GardenBodies.KNOCK_HEAD).turn(0.55f * hears * (float) Math.sin(t * 0.8)).pitch(-0.25f * up + (fast ? -0.35f : 0)).roll(0.35f * hears * (float) Math.sin(t * 0.53));
        r.joint(GardenBodies.EAR_L).turn(0.35f * (float) Math.sin(t * 1.9) + (does == Does.DONE ? -1 : 0)).roll(does == Does.DONE ? -0.6f : 0);
        r.joint(GardenBodies.EAR_R).turn(0.35f * (float) Math.sin(t * 2.3 + 1) + (does == Does.DONE ? 1 : 0)).roll(does == Does.DONE ? 0.6f : 0);
        float taps = does == Does.DIGS ? (float) Math.max(0, Math.sin(t * 14)) : does == Does.LISTENS && knocks < 0.42f ? Math.max(0, 1 - knocks * 4) : 0;
        r.joint(GardenBodies.HAMMER_UP).pitch(2.1f * up + 0.5f * taps - (fast || strikes && left < 0.42f ? 0.55f : 0) + 0.25f * step * moving);
        r.joint(GardenBodies.HAMMER).pitch(0.5f * up - 0.6f * taps - (fast ? 0.35f : 0)).roll(fast ? 0.08f * (float) Math.sin(t * 17) : 0);
        r.joint(GardenBodies.ARM_UP).pitch(-0.3f * step * moving + 0.3f * up);
        r.joint(GardenBodies.ARM).pitch(0.3f * Math.max(0, step) * moving);
        r.joint(GardenBodies.KNOCK_LEG).pitch(0.55f * step * moving).move(0, 1.5f * Math.max(0, step) * moving, 0);
        r.joint(GardenBodies.KNOCK_LEG + 1).pitch(-0.55f * step * moving).move(0, 1.5f * Math.max(0, -step) * moving, 0);
        r.joint(GardenBodies.KNOCK_TAIL).turn(0.3f * (float) Math.sin(t * 1.1)).pitch(0.1f);
        return r;
    }

    // ------------------------------------------------------------------ being fought: see Hurtable

    static final Attack HAMMER = new Attack("hammer", Cut.Way.WEIGHT, false, GardenBodies.HAMMER, 0.85f, true, 6, Attack.Stopped.SLOWED, true, "The knocking had stopped. Then the wall opened.");

    /** With its hammer fast in the stone it can't turn on anybody. */
    @Override
    public boolean knows(Quarry q) {
        return does != Does.STUCK && (at == q || does == Does.OUT && away(q) < 4);
    }

    @Override
    public void maimed(Quarry by) {
        if (flesh != null && flesh.level(LEGS + 2) > 2) {
            turnsBack();
        }
    }

    @Override
    public void dies(Quarry by) {
        super.dies(by);
        wings = false;
    }

    @Override
    public List<Attack> attacks() {
        return List.of(HAMMER);
    }
}
