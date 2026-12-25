package com.example.abyss.mob;

import com.example.abyss.item.Creature;
import com.example.abyss.life.Cut;
import com.example.abyss.sound.Sound;
import java.util.List;
import java.util.Set;

/**
 * A seamsnake: flat as a belt, and at home between the slabs. Whoever digs is felt through the rock from far off, and comes to; it is out of the nearest seam before
 * the dust has settled. Its tail stays in there: beyond its own length it doesn't get, and it goes back in the way it came, tail first and slowly. By night it lies
 * out along the way through. It keeps from any light.
 */
final class Seamsnake extends Trailing {

    enum Does {HIDES, FEELS, OUT, BACKS, LIES}

    private static final Anatomy BODY = SplinterBodies.seamsnake();
    static final Attack BITE = new Attack("bite", Cut.Way.POINT, false, SplinterBodies.SEAM_HEAD, 0.5f, false, 1.5f, Attack.Stopped.TURNED, false, "It came out of a crack you could have put your hand in.");
    private static final Set<Sound> DIGGING = Set.of(Sound.DIG_STONE, Sound.DIG_RUBBLE, Sound.DIG_EARTH, Sound.DIG_SAND, Sound.STRIKE, Sound.CHISEL, Sound.ROCK_SPLITS, Sound.ROCK_CRUMBLES, Sound.KNOCKER_HAMMER);

    Does does = Does.HIDES;
    private float left;
    private float cools;
    /** How far along its way the seam opens that it lives in just now. */
    private double inside;
    private Hold seam;
    private double toX;
    private double toY;
    private double toZ;
    private double feltAt = -1;
    /** Seconds until it is where it felt that, and how many it takes. */
    private float comes;
    private boolean blasted;
    private float scrapes;
    /** How far its head darts, in blocks, how long it draws back first, and how long it has been at it, or less than 0. */
    private static final double DART = 1.7;
    private static final float DRAWS = 0.4f;
    private float dart = -1;
    /** How far off they were when it hissed: that far it darts, and hardly further. */
    private double meant;
    private double atX;
    private double atY;
    private double atZ;

    Seamsnake(Pit pit, Home home, int slot) {
        super(pit, home, slot, BODY, 1 / 24f, SplinterBodies.SEAM_PIECE, 2.2f, SplinterBodies.SEAM, SplinterBodies.SEAMS);
    }

    @Override
    boolean place() {
        if (pit.pictured()) {
            Hold h = Hold.onto(pit, home.x(), home.y() + 1, home.z(), 0, -1, 0, 6);
            if (h == null) {
                return false;
            }
            opens(h);
            lies(h, Math.cos(home.along()), 0, Math.sin(home.along()));
            inside = gone - length() * 0.5;
            does = Does.LIES;
            moved(0);
            left = 1e9f;
            return true;
        }
        for (int i = 0; i < 20; i++) {
            double a = random.nextDouble() * 6.28;
            Hold h = Hold.onto(pit, home.x(), home.y() + 0.6 + random.nextDouble() * 2, home.z(), Math.cos(a), (random.nextDouble() - 0.5) * 0.5, Math.sin(a), 9);
            if (h != null && deep(h)) {
                opens(h);
                return true;
            }
        }
        return false;
    }

    /** Whether it is rock there far enough in for all of it. */
    private boolean deep(Hold h) {
        for (double d = 0.5; d < 4; d += 0.7) {
            if (!pit.blocked(h.x() - h.nx() * d, h.y() - h.ny() * d, h.z() - h.nz() * d)) {
                return false;
            }
        }
        return true;
    }

    /** It is in the seam there now, its head right behind the edge. */
    private void opens(Hold h) {
        seam = h;
        lies(h, h.nx(), h.ny(), h.nz());
        inside = gone;
        gone -= 0.5;
        moved(0);
        wasX = x;
        wasY = y;
        wasZ = z;
    }

    @Override
    void minds() {
        super.minds();
        if (does == Does.FEELS || does == Does.OUT) {
            return;
        }
        Pit.Heard h = pit.felt(this, DIGGING, 46);
        if (h != null && h.at() > feltAt && does == Does.HIDES && cools <= 0) {
            feltAt = h.at();
            toX = h.x();
            toY = h.y();
            toZ = h.z();
            comes = 1.2f + (float) far(toX - x, toY - y, toZ - z) / 8;
            does = Does.FEELS;
            return;
        }
        Pit.Heard loud = pit.heard(this, 1, 260);
        if (loud != null && loud.at() > feltAt && does == Does.HIDES) {
            // The rock jumps: all of them are out of all their seams, and not one knows after what.
            feltAt = loud.at();
            blasted = true;
            comesOut(3 + random.nextFloat());
        }
    }

    private void comesOut(float seconds) {
        does = Does.OUT;
        left = seconds + 3;
        cools = Math.min(cools, 0.2f); // it doesn't come out to look
        at = null;
        pit.sound(Sound.SNAKE_SLIDES, this, 1, 1);
        pit.bits.burst(seam.x(), seam.y(), seam.z(), Bits.DUST, 14, 2, random);
    }

    /** Somebody who can be had without leaving its seam altogether. */
    private Quarry near() {
        Quarry best = null;
        double least = does == Does.LIES || pit.pictured() ? 5 : length() + 0.8;
        for (Quarry q : pit.quarries) {
            double d = far(q.x() - seam.x(), q.y() + 0.5 - seam.y(), q.z() - seam.z());
            if (q.there() && !q.hidden() && d < least && !lamp(seam.x() + seam.nx(), seam.y() + seam.ny(), seam.z() + seam.nz())) {
                least = d;
                best = q;
            }
        }
        return best;
    }

    @Override
    void lives(float dt) {
        left -= dt;
        cools -= dt;
        scrapes -= dt;
        boolean light = !pit.pictured() && lamp(x, y, z);
        switch (does) {
            case HIDES -> {
                // Now and then a head looks out, where nothing shines.
                double out = !light && Math.sin(t * 0.23 + slot * 2) > 0.86 ? 0.32 : -0.5;
                gone += Math.clamp(inside + out - gone, -dt * 1.4, dt * 0.7);
                moved(dt);
                if (!light && cools <= 0) {
                    Quarry q = near();
                    if (q != null && q.speed() > 0.4 && far(q.x() - x, q.y() - y, q.z() - z) < 4.5) {
                        at = q;
                        comesOut(5);
                        at = q;
                    } else if (pit.night && pit.day < 0.35) {
                        does = Does.LIES;
                        left = 30 + random.nextFloat() * 60;
                    } else if (prey != null && far(prey) < length() * 0.9) {
                        comesOut(4);
                    }
                }
            }
            case FEELS -> {
                // Something slides along behind the wall, nearer with every breath.
                comes -= dt;
                if (scrapes <= 0) {
                    scrapes = 0.55f + random.nextFloat() * 0.3f;
                    double k = Math.clamp(comes / 5, 0, 1);
                    pit.keeper.sound(Sound.SNAKE_SLIDES, toX + (x - toX) * k, toY + (y - toY) * k, toZ + (z - toZ) * k, (float) (1 - 0.6 * k), 1.1f);
                }
                if (comes <= 0) {
                    Hold h = way();
                    if (h == null) {
                        does = Does.HIDES;
                        cools = 4;
                    } else {
                        opens(h);
                        comesOut(6);
                    }
                }
            }
            case OUT -> {
                if (light && cools > -30 && at == null && prey == null) {
                    does = Does.BACKS;
                    break;
                }
                Quarry q = near();
                at = q;
                double most = pit.pictured() ? 40 : inside + length() * 0.94;
                boolean on = true;
                if (q != null) {
                    double d = far(q.x() - x, Math.clamp(y, q.y() + 0.2, q.y() + 1.3) - y, q.z() - z);
                    if (dart >= 0 || d < DART && cools <= 0) {
                        strikes(q, dt);
                    } else {
                        // As near as its head can dart, and no nearer. Where it can't get that near it soon gives up.
                        on = gone < most && (d < DART * 0.8 || crawls(q.x(), q.y() + 0.4, q.z(), 6.2, dt));
                        left = on ? left : Math.min(left, 1.5f);
                    }
                } else if (prey != null && !prey.dead) {
                    on = gone < most && crawls(prey.x, prey.y, prey.z, 5.5, dt);
                    if (far(prey) < 1 + prey.wide()) {
                        if (bites(prey, 25)) {
                            food = Math.min(1, food + 0.5f);
                            prey.meat = Math.max(0, prey.meat - 0.6f);
                        }
                        does = Does.BACKS;
                    }
                } else if (blasted) {
                    on = gone < most && crawls(seam.x() + seam.nx() * 6 + Math.cos(slot + t) * 5, seam.y() - 2, seam.z() + seam.nz() * 6 + Math.sin(slot + t) * 5, 3.5, dt);
                } else if (gone < inside + 1.4) {
                    on = crawls(toX, toY, toZ, 5, dt);
                }
                moved(dt);
                if (left <= 0 || !on && q == null || light && q == null) {
                    does = Does.BACKS;
                    blasted = false;
                }
            }
            case BACKS -> {
                dart = -1;
                double k = Math.exp(-dt * 7);
                dartX *= k;
                dartY *= k;
                dartZ *= k;
                // It can't turn round in there: back it goes as it came.
                gone -= 2 * dt * lame();
                moved(dt);
                if (gone <= inside - 0.5) {
                    gone = inside - 0.5;
                    does = Does.HIDES;
                    cools = 6 + random.nextFloat() * 8;
                }
            }
            case LIES -> {
                if (pit.pictured()) {
                    moved(dt);
                    Quarry q = near();
                    if (q != null && cools <= 0) {
                        does = Does.OUT;
                        left = 8;
                    }
                    break;
                }
                if (gone < inside + length() * 0.9 && !light) {
                    double a = Math.atan2(seam.nz(), seam.nx()) + (home.dice(3) > 0.5 ? 1.1 : -1.1);
                    if (!crawls(seam.x() + Math.cos(a) * 9, seam.y() - 4, seam.z() + Math.sin(a) * 9, 1.3, dt)) {
                        left = Math.min(left, 20);
                    }
                }
                moved(dt);
                if (light || !pit.night && left <= 0) {
                    does = Does.BACKS;
                    break;
                }
                // Whoever steps on it, or right beside it.
                double[] p = new double[6];
                for (Quarry q : pit.quarries) {
                    for (int i = 0; i < SplinterBodies.SEAMS && q.there(); i++) {
                        piece(i, p);
                        if (far(q.x() - p[0], q.y() - p[1], q.z() - p[2]) < 0.9 && cools <= 0) {
                            pit.sound(Sound.SNAKE_HISSES, this, 1, 1);
                            does = Does.OUT;
                            left = 7;
                            cools = 0.45f;
                            break;
                        }
                    }
                }
            }
        }
    }

    boolean isStriking() {
        return dart >= 0;
    }

    /** Its head goes back a little, and it hisses; then it is where they stood when it let go. */
    private void strikes(Quarry q, float dt) {
        if (dart < 0) {
            dart = 0;
            meant = far(q.x() - x, Math.clamp(y, q.y() + 0.25, q.y() + 1.2) - y, q.z() - z) - 0.15; // and its head is a hand and a half long
            pit.sound(Sound.SNAKE_HISSES, this, 1, 1.2f);
            shows(20);
        }
        float before = dart;
        dart += dt;
        double tx = q.x() - x;
        double ty = Math.clamp(y, q.y() + 0.25, q.y() + 1.2) - y;
        double tz = q.z() - z;
        if (dart < DRAWS) {
            double l = Math.max(0.1, far(tx, ty, tz));
            double k = 0.35 * Math.sin(dart / DRAWS * Math.PI / 2) / l;
            dartX = -tx * k;
            dartY = -ty * k + 0.25 * Math.sin(dart / DRAWS * Math.PI / 2);
            dartZ = -tz * k;
            return;
        }
        if (before < DRAWS) {
            double k = Math.min(1, meant / Math.max(0.1, far(tx, ty, tz)));
            atX = tx * k;
            atY = ty * k;
            atZ = tz * k;
        }
        double k = Math.min(1, dt * 26);
        dartX += (atX - dartX) * k;
        dartY += (atY - dartY) * k;
        dartZ += (atZ - dartZ) * k;
        boolean bites = gets(q, BITE, 0);
        if (bites || dart > DRAWS + 0.2f) {
            if (bites) {
                pit.hit(this, q, BITE);
            }
            cools = 2.4f;
            does = Does.BACKS;
        }
    }

    /** The seam nearest to what it felt that opens a little way off from there, and that no light falls into. */
    private Hold way() {
        Hold best = null;
        double least = 99;
        double fx = toX;
        double fy = toY;
        double fz = toZ;
        for (Quarry q : pit.quarries) {
            if (q.there() && far(q.x() - toX, q.y() - toY, q.z() - toZ) < 7) {
                fx = q.x();
                fy = q.y() + 1;
                fz = q.z();
            }
        }
        for (int i = 0; i < 40; i++) {
            double a = random.nextDouble() * 6.28;
            double up = (random.nextDouble() - 0.4) * 1.2;
            double c = Math.cos(up);
            Hold h = Hold.onto(pit, fx, fy, fz, Math.cos(a) * c, Math.sin(up), Math.sin(a) * c, 7);
            if (h == null || !deep(h) || lamp(h.x() + h.nx(), h.y() + h.ny(), h.z() + h.nz())) {
                continue;
            }
            double d = Math.abs(far(h.x() - fx, h.y() - fy, h.z() - fz) - 3);
            if (d < least) {
                least = d;
                best = h;
            }
        }
        return best;
    }

    @Override
    boolean may(Mob m) {
        return far(m.x - seam.x(), m.y - seam.y(), m.z - seam.z()) < length();
    }

    @Override
    void struck(Quarry by, float harm) {
        super.struck(by, harm);
        if (does == Does.OUT || does == Does.LIES || does == Does.HIDES) {
            does = Does.BACKS;
            cools = Math.max(cools, 3);
        }
        pit.sound(Sound.SNAKE_HISSES, this, 0.8f, 1.3f);
    }

    @Override
    boolean hunts() {
        return !dead && (does == Does.OUT || does == Does.FEELS);
    }

    @Override
    double sways(int i) {
        return dead ? 0 : 0.012 * Math.sin(t * 2 + i);
    }

    @Override
    Creature creature() {
        return Creature.SEAMSNAKE;
    }

    @Override
    float sight() {
        return 9;
    }

    @Override
    float dark() {
        return 0.9f;
    }

    @Override
    float tough() {
        return 40;
    }

    @Override
    float weight() {
        return 0.8f;
    }

    @Override
    float wide() {
        return 0.2f;
    }

    @Override
    float tall() {
        return 0.2f;
    }

    @Override
    Sound voice() {
        return Sound.SNAKE_HISSES;
    }

    @Override
    int[] crumbs() {
        return new int[]{Inks.SNAKE, Inks.SNAKE2, Inks.ROSE};
    }

    @Override
    String doing() {
        return does.name();
    }

    @Override
    public List<Attack> attacks() {
        return List.of(BITE);
    }
}
