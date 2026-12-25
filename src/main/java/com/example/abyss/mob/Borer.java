package com.example.abyss.mob;

import com.example.abyss.item.Creature;
import com.example.abyss.life.Cut;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.voxel.VoxelType;
import java.util.List;
import java.util.Set;

/**
 * A borer: a grub as thick as a barrel in the wood of the great dead tree. Knocking on wood means to it that there is another, or that the wood is good; it eats its
 * way there in a straight line, through whatever wooden is between, and leaves a way one can go through. Stone stops it and so does a light behind the last plank.
 * It can't turn round in what it has eaten.
 */
final class Borer extends Trailing {

    enum Does {CHEWS, GOES, OUT, BACKS, RESTS}

    private static final Anatomy BODY = SplinterBodies.borer();
    static final Attack JAWS = new Attack("jaws", Cut.Way.EDGE, true, SplinterBodies.BORE_HEAD, 0.7f, false, 3, Attack.Stopped.TURNED, true, "You were between it and the wood.");
    private static final Set<Sound> KNOCKS = Set.of(Sound.DIG_WOOD, Sound.PLACE_WOOD, Sound.NAIL_HOLDS, Sound.PEG_DRIVEN, Sound.HIT_WOOD, Sound.WOOD_BREAKS, Sound.CHISEL, Sound.TIMBER_LANDS, Sound.TOWN_CHOP);
    /** How many blocks one of them eats at most before it has had enough of digging, as long as it is about. */
    private static final int MOST = 520;

    Does does = Does.CHEWS;
    private float left;
    private double toX;
    private double toY;
    private double toZ;
    private double heardAt = -1;
    private double dx;
    private double dy;
    private double dz;
    private float gapes;
    private float chews;
    private float cools;
    private int dug;

    Borer(Pit pit, Home home, int slot) {
        super(pit, home, slot, BODY, 1 / 15f, SplinterBodies.BORE_PIECE, 0, SplinterBodies.BORE, SplinterBodies.BORES);
    }

    @Override
    boolean place() {
        double px = home.x();
        double py = home.y();
        double pz = home.z();
        if (pit.pictured()) {
            dx = Math.cos(home.along());
            dz = Math.sin(home.along());
            begins(px, py + 0.75, pz);
            does = Does.RESTS;
            left = 4;
            return true;
        }
        for (int i = 0; i < 160; i++) {
            double a = random.nextDouble() * 6.28;
            double wide = 14 + i * 0.12;
            double qx = px + (random.nextDouble() - 0.5) * wide;
            double qy = py + (random.nextDouble() - 0.5) * wide;
            double qz = pz + (random.nextDouble() - 0.5) * wide;
            if (i % 2 == 1) {
                // In from the face of the wood, wherever that is.
                double r = Math.max(1, Math.hypot(qx, qz));
                double ox = qx / r;
                double oz = qz / r;
                double back = 34 * random.nextDouble();
                if (pit.missing(qx - ox * back, qy, qz - oz * back) || pit.blocked(qx - ox * back, qy, qz - oz * back)) {
                    continue;
                }
                double d = pit.cast(qx - ox * back, qy, qz - oz * back, ox, 0, oz, 60) - back + length() + 2 + 5 * random.nextDouble();
                qx += ox * d;
                qz += oz * d;
            }
            dx = Math.cos(a);
            dy = (random.nextDouble() - 0.5) * 0.3;
            dz = Math.sin(a);
            boolean all = true;
            for (double d = -length(); d < 1.6 && all; d += 0.8) {
                all = wood(qx + dx * d, qy + dy * d, qz + dz * d) && wood(qx + dx * d, qy + dy * d + 1, qz + dz * d) && wood(qx + dx * d, qy + dy * d - 1, qz + dz * d);
            }
            if (all) {
                begins(qx, qy, qz);
                return true;
            }
        }
        return false;
    }

    private void begins(double px, double py, double pz) {
        track.clear();
        double l = length() + 0.5;
        track.add(px - dx * l, py - dy * l, pz - dz * l, 0, 1, 0);
        track.to(px, py, pz, 0, 1, 0);
        gone = track.length();
        moved(0);
        wasX = x;
        wasY = y;
        wasZ = z;
        toX = x;
        toY = y;
        toZ = z;
    }

    private boolean wood(double px, double py, double pz) {
        return !pit.missing(px, py, pz) && wooden(block(px, py, pz));
    }

    private static boolean wooden(int id) {
        VoxelType v = VoxelType.byId(id);
        return switch (v) {
            case WOOD, BARK, DEADWOOD, ROTWOOD, PLANK, TIMBER, THATCH, WICKER, LEAVES, FUNGUS, STEM, CAP, VINE, MOSS, FINE -> true;
            default -> false;
        };
    }

    @Override
    void boom(double fx, double fy, double fz, double d) {
        if (does == Does.OUT) {
            does = Does.BACKS;
            left = 7;
        }
    }

    @Override
    void minds() {
        Pit.Heard h = pit.felt(this, KNOCKS, 60);
        if (h == null || h.at() <= heardAt || pit.pictured() && does == Does.RESTS && far(h.x() - x, h.y() - y, h.z() - z) > 25) {
            return;
        }
        heardAt = h.at();
        if (does == Does.OUT) {
            return;
        }
        toX = h.x();
        toY = h.y();
        toZ = h.z();
        // Only to what is before it: it doesn't turn, it comes round in a wide bow.
        does = Does.GOES;
        left = 90;
    }

    /** Somebody in the way, right before its jaws. */
    private Quarry before(double far) {
        for (Quarry q : pit.quarries) {
            if (q.there() && far(q.x() - x - dx * 0.5, q.y() + q.height() * 0.5 - y, q.z() - z - dz * 0.5) < far) {
                return q;
            }
        }
        return null;
    }

    @Override
    void lives(float dt) {
        left -= dt;
        cools -= dt;
        chews -= dt;
        gapes += ((does == Does.OUT ? 0.65f + 0.35f * (float) Math.sin(t * 5) : 0) - gapes) * Math.min(1, dt * 6);
        switch (does) {
            case CHEWS -> {
                // At home, in wood all round: it hardly gets anywhere, and it is hardly heard.
                if (chews <= 0) {
                    chews = 1.2f + random.nextFloat() * 2.5f;
                    pit.sound(Sound.BORER_CHEWS, this, 0.35f, 0.8f + random.nextFloat() * 0.2f);
                    for (Quarry q : pit.quarries) {
                        if (q.there() && away(q) < 14) {
                            q.meets(creature(), false);
                        }
                    }
                }
                gone = track.length() - 0.1 - 0.1 * Math.sin(t * 0.8);
                moved(dt);
            }
            case GOES -> {
                double d = far(toX - x, toY - y, toZ - z);
                if (d < 1.4 && pit.age - heardAt > 6 || left <= 0 || dug > MOST) {
                    does = Does.CHEWS;
                    break;
                }
                if (chews <= 0) {
                    chews = 0.32f + random.nextFloat() * 0.12f;
                    pit.sound(Sound.BORER_CHEWS, this, 1, 0.95f + random.nextFloat() * 0.2f);
                    pit.cry(this, 24);
                }
                // A light behind the last plank: it goes to eat somewhere else.
                if (lamp(x + dx * 2.2, y + dy * 2.2, z + dz * 2.2)) {
                    toX = x + dz * 14 - dx * 6;
                    toZ = z - dx * 14 - dz * 6;
                    toY = y - 4;
                    heardAt = pit.age;
                }
                steers(dt, d);
            }
            case OUT -> {
                // Its head is through. It feels about with its jaws for what was knocking there.
                gone += Math.clamp(Math.min(track.length(), gone + 1) - gone, 0, dt * 1.2);
                moved(dt);
                Quarry q = before(1.25);
                if (q != null && cools <= 0) {
                    cools = 1.7f;
                    pit.hit(this, q, JAWS);
                    pit.sound(Sound.BORER_CHEWS, this, 1, 1.4f);
                    shows(20);
                }
                if (left <= 0) {
                    // Wood on the other side of the room, and still knocking: straight across.
                    if (pit.age - heardAt < 12 && far(toX - x, toY - y, toZ - z) > 2 && !Double.isNaN(across())) {
                        does = Does.GOES;
                        left = 60;
                    } else {
                        does = Does.BACKS;
                        left = 7;
                    }
                }
            }
            case BACKS -> {
                gone -= 0.8 * dt * lame();
                moved(dt);
                if (left <= 0 || gone < length() + 0.5) {
                    does = Does.RESTS;
                    left = 8 + random.nextFloat() * 10;
                }
            }
            case RESTS -> {
                moved(dt);
                Quarry q = before(1.2);
                if (q != null && cools <= 0 && !pit.pictured()) {
                    does = Does.OUT;
                    left = 2.5f;
                } else if (left <= 0 && !pit.pictured()) {
                    does = Does.CHEWS;
                    track.cut(gone);
                }
            }
        }
    }

    private double across() {
        for (double d = 1.5; d < 7; d += 0.5) {
            if (wood(x + dx * d, y + dy * d, z + dz * d)) {
                return d;
            }
        }
        return Double.NaN;
    }

    /** Eats on, in a bow towards where it wants to be, as fast as the wood lets it. */
    private void steers(float dt, double d) {
        double k = Math.min(1, dt * 0.9);
        double ux = (toX - x) / Math.max(0.1, d);
        double uy = (toY - y) / Math.max(0.1, d);
        double uz = (toZ - z) / Math.max(0.1, d);
        if (ux * dx + uy * dy + uz * dz < -0.6) { // it is behind it: round it goes, to one side
            ux += dz * 1.2;
            uz -= dx * 1.2;
        }
        dx += (ux - dx) * k;
        dy += (uy * 0.8 - dy) * k;
        dz += (uz - dz) * k;
        double l = Math.max(1e-3, far(dx, dy, dz));
        dx /= l;
        dy /= l;
        dz /= l;
        double nx = x + dx * 0.9;
        double ny = y + dy * 0.9;
        double nz = z + dz * 0.9;
        int eaten = 0;
        int stone = 0;
        int air = 0;
        for (int i = 0; i < 9; i++) {
            double a = i * Math.PI / 4;
            double r = i == 8 ? 0 : 0.62;
            double px = nx - dz * Math.cos(a) * r;
            double py = ny + Math.sin(a) * r;
            double pz = nz + dx * Math.cos(a) * r;
            if (pit.missing(px, py, pz)) {
                stone++;
                continue;
            }
            if (!pit.blocked(px, py, pz)) {
                air++;
                continue;
            }
            if (!wooden(block(px, py, pz)) || !pit.keeper.dig((int) Math.floor(px), (int) Math.floor(py), (int) Math.floor(pz))) {
                stone++;
                continue;
            }
            eaten++;
            dug++;
            food = Math.min(1, food + 0.004f);
            if (random.nextInt(3) == 0) {
                pit.bits.burst(px, py, pz, new int[]{Inks.SAW, Inks.DEADWOOD, Inks.DEADWOOD2}, 5, 1.6f, random);
            }
        }
        if (stone > 2) {
            // Stone, or somebody's ground that can't be eaten: it feels along that, and gives up.
            left -= dt * 14;
            dx = -dx * 0.3 + (random.nextDouble() - 0.5);
            dz = -dz * 0.3 + (random.nextDouble() - 0.5);
            return;
        }
        if (air > 6 && eaten == 0 && Double.isNaN(across())) {
            does = Does.OUT;
            left = 3.5f;
            pit.sound(Sound.WOOD_BREAKS, this, 1, 0.8f);
            shows(26);
            track.to(x + dx * 1.6, y + dy * 1.6, z + dz * 1.6, 0, 1, 0);
            return;
        }
        Quarry q = before(1.15);
        if (q != null && cools <= 0) {
            cools = 1.7f;
            pit.hit(this, q, JAWS);
        }
        double go = (eaten > 0 ? 0.5 : 1.5) * lame() * dt;
        track.to(x + dx * 0.41, y + dy * 0.41, z + dz * 0.41, 0, 1, 0);
        gone = Math.min(track.length(), gone + go);
        moved(dt);
        track.cut(gone + Track.STEP);
        if (track.length() > 60) {
            gone -= track.drop(20);
        }
    }

    /** Its own way is wherever it has eaten: it isn't frightened out of there. */
    @Override
    void struck(Quarry by, float harm) {
        super.struck(by, harm);
        if (does != Does.GOES) {
            does = Does.BACKS;
            left = 5;
        }
    }

    @Override
    boolean hunts() {
        return !dead && does == Does.OUT;
    }

    @Override
    void heads(float alpha) {
        for (int i = 0; i < 2; i++) {
            float s = i == 0 ? 1 : -1;
            float bite = does == Does.GOES ? 0.25f + 0.25f * (float) Math.sin(t * 13) : 0;
            rig.joint(SplinterBodies.MANDIBLE + i).turn(s * (0.6f * gapes + bite));
        }
    }

    @Override
    double sways(int i) {
        // It draws itself along, piece after piece.
        return dead ? 0 : 0.03 * Math.sin(t * (does == Does.GOES ? 6 : 1.6) - i * 0.9);
    }

    @Override
    Creature creature() {
        return Creature.BORERS;
    }

    @Override
    float sight() {
        return 0;
    }

    @Override
    float ears() {
        return 0;
    }

    @Override
    float tough() {
        return 90;
    }

    @Override
    float weight() {
        return 4;
    }

    @Override
    float wide() {
        return 0.65f;
    }

    @Override
    float tall() {
        return 0.7f;
    }

    @Override
    Sound voice() {
        return Sound.BORER_CHEWS;
    }

    @Override
    int[] crumbs() {
        return new int[]{Inks.WORM, Inks.PROOT2, Inks.RUST};
    }

    @Override
    String doing() {
        return does.name();
    }

    @Override
    public List<Attack> attacks() {
        return List.of(JAWS);
    }
}
