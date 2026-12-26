package com.example.abyss.mob;

import com.example.abyss.item.Creature;
import com.example.abyss.item.Loose;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Cut;
import com.example.abyss.life.Figure;
import com.example.abyss.life.Footing;
import com.example.abyss.life.Sculpt;
import com.example.abyss.life.Stage;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.air.Wind;
import com.example.abyss.world.gen.throat.Weave;
import com.example.abyss.world.voxel.VoxelType;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A net-spinner: what it strings across the Throat holds whatever the wind drives into it, and it feels every tug there through its feet. It can't see. It walks on
 * its strands, a foot on each, and goes out along the lines that hold them to the wall, where it has its crack and picks limpets off the rock. What tears it mends,
 * and one that has moved lays a new net turn by turn. What shakes the net it goes to and feels all over: a stone it cuts out, and whatever is alive it winds in silk
 * until that doesn't move any more: with its back to it and close to, going round it, its hind legs combing the silk out and over. Then it bites, and leaves it hanging,
 * and comes back to drink whenever it likes, or to mend what has come loose. In between it does what it likes: it goes up the wall and wanders about there, where it feels
 * nothing of them; or it mends the net round about, or sits beside them, or goes back to the middle.
 */
final class Spinner extends Deep {

    private static final Anatomy BODY = ThroatBodies.spinner();
    /** Seconds it takes to wind somebody in who lets it. */
    static final float WINDS = 8.5f;
    /** How long it leaves them hanging, at least and at most, if they hang still. */
    private static final float HANGS = 9;
    private static final float HANGS_ON = 34;
    /** Once so little is left of what somebody is wound in, it feels that as they move, and comes back to it. */
    static final float LOOSE = 0.6f;
    /** What it does while somebody hangs there: from any of it it goes back to them when it is time. */
    private static final java.util.Set<Does> AWAY = java.util.EnumSet.of(Does.SITS, Does.RESTS, Does.LEAVES, Does.BIDES, Does.WANDERS, Does.MENDS, Does.SPINS, Does.HUNTS, Does.FEASTS);
    /** How far from the middle of whatever it winds in it stands, and how fast it goes round that. */
    private static final double WINDS_AT = 2.45;
    private static final double ROUND = 1.5;
    private static final Figure BUNDLE = bundle();

    private enum Does {SITS, RESTS, GOES, FEELS, WRAPS, WINDS, BITES, DRINKS, NIPS, LEAVES, BIDES, WANDERS, MENDS, SPINS, HUNTS, FEASTS, FLEES}

    /** What it stands on: its net, one of the lines to the wall, the wall, or ground like anybody. */
    private enum On {NET, LINE, ROCK, THREAD, GROUND}

    private Does does = Does.SITS;
    private final Weave net;
    private On on;
    private final Stride stride;
    private final Legs.Leg[] legs;

    /** The line it goes out by: from the frame of the net, and where that meets the rock and which way is out of it there. */
    private record Line(Weave.Strand strand, double x, double y, double z, double nx, double ny, double nz, double length) {
    }

    private List<Line> lines;
    private Line line;
    private double along;

    private float left = 2;
    private float taps;
    private double seenTug = -99;
    private Object what;
    private double toX;
    private double toY;
    private double toZ;
    /** Who it winds in, how long it still draws back from a blow, and when it comes to look after them again. */
    private Quarry whom;
    private float shrinks;
    private double back = -99;
    private int bitten;
    private float draws;
    private float rears;
    /** How far it is into feeling something over, eating, and laying silk with its hind legs, 0 to 1: from one to the other its head and legs go, they don't jump. */
    private float feeling;
    private float eating;
    private float laying;
    private float warns;
    private float bites;
    /** The strand it is at, and whether it is fast at one end of that already; and those it couldn't get to. */
    private Weave.Strand job;
    private boolean fast;
    private boolean second;
    private float tries;
    private final Map<Integer, Double> skips = new HashMap<>();
    /** Whether it sits where it is, and not in the middle. */
    private boolean here;
    private double way;
    private double side = 1;
    private float steers;
    private float blocked;
    private final int wraps;

    Spinner(Pit pit, Home home, int slot) {
        super(pit, home, slot, BODY, ThroatBodies.SPUN);
        net = pit.pictured() ? null : pit.nets.of(home);
        on = net == null ? On.GROUND : On.NET;
        legs = new Legs.Leg[8];
        for (int k = 0; k < 8; k++) {
            legs[k] = new Legs.Leg(ThroatBodies.SPIN_LEG + k * 2, ThroatBodies.SPIN_LEG + k * 2 + 1, ThroatBodies.spinX(k), 0.6f, ThroatBodies.spinZ(k), k % 2 == 0 ? 0.35f : -0.35f, 1, 0, (k / 2 + k) % 2);
        }
        stride = new Stride(scale, legs);
        wings = net != null;
        wraps = 3 + (int) (home.dice(5) * 5);
    }

    private static Figure bundle() {
        Sculpt q = new Sculpt();
        q.joint(0, 0, 0);
        q.put(Sculpt.egg(0, 0, 0, 4.4f, 4, 7), (x, y, z) -> Sculpt.noise(x * 0.8f, y * 0.8f, z * 0.5f) > 0.42f ? 0xe9efe9 : 0xc9cfc6);
        q.put(Sculpt.rod(2, 2, 3, 6.5f, 3.4f, 8, 0.8f, 0.4f), 0x3a3a40).put(Sculpt.rod(-2.6f, 1, -4, -6, 2.4f, -7.6f, 0.7f, 0.3f), 0x565458);
        for (int i = 0; i < 4; i++) {
            q.put(Sculpt.rod(0, 3, -5 + i * 3.2f, (i - 1.5f) * 2, 11, -5 + i * 3.4f, 0.35f, 0.3f), 0xe9efe9);
        }
        return q.finish(ThroatBodies.CUBE);
    }

    // ------------------------------------------------------------------ where it is

    @Override
    boolean place() {
        if (net == null) {
            return super.place();
        }
        // It is about something already when somebody comes by: at its new net, at a tear in the old one, in its crack, or out on the wall.
        double roll = random.nextDouble();
        if (net.spun < 1 ? roll > 0.88 : roll > (pit.night ? 0.75 : 0.5)) {
            line = nearest(home.x(), home.z());
            if (line != null) {
                on = On.ROCK;
                puts(line.x, line.y, line.z);
                does = Does.RESTS;
                left = 3 + random.nextFloat() * 12;
                stride.up[0] = line.nx;
                stride.up[1] = line.ny;
                stride.up[2] = line.nz;
                stride.ahead[0] = 0;
                stride.ahead[1] = -1;
                stride.ahead[2] = 0;
                stride.squares();
                return true;
            }
        }
        double a = home.along() + random.nextDouble() * 2;
        double r = net.spun < 1 ? 30 : roll < 0.3 ? 0.5 : 8 + 30 * random.nextDouble();
        for (int i = 0; i < 40; i++) {
            double px = net.x + Math.cos(a + i * 0.7) * r;
            double pz = net.z + Math.sin(a + i * 0.7) * r;
            puts(px, net.high(px, pz), pz);
            if (stride.finds(x, y, z, this::foot) >= 6) {
                job = net.spun < 1 || roll > 0.3 ? wants() : null;
                does = job == null ? Does.SITS : net.spun < 1 ? Does.SPINS : Does.MENDS;
                left = 4 + random.nextFloat() * 10;
                return true;
            }
            r = 4 + 34 * random.nextDouble();
        }
        return false;
    }

    private void puts(double px, double py, double pz) {
        x = wasX = px;
        y = wasY = py;
        z = wasZ = pz;
    }

    /** The lines that hold its net, with where each comes to the rock. */
    private List<Line> lines() {
        if (lines == null) {
            List<Line> out = new ArrayList<>();
            for (Weave.Strand s : net.all()) {
                if (s.spoke() && s.length() > 20) {
                    double l = s.length();
                    double dx = (s.bx() - s.ax()) / l;
                    double dy = (s.by() - s.ay()) / l;
                    double dz = (s.bz() - s.az()) / l;
                    for (double d = 0; d < l; d += 0.2) {
                        double px = s.ax() + dx * d;
                        double py = s.ay() + dy * d;
                        double pz = s.az() + dz * d;
                        if (pit.missing(px, py, pz)) {
                            break;
                        }
                        if (rock(px, py, pz)) {
                            double[] n = out(px - dx * 0.2, py - dy * 0.2, pz - dz * 0.2, -dx, -dy, -dz);
                            out.add(new Line(s, px - dx * 0.2, py - dy * 0.2, pz - dz * 0.2, n[0], n[1], n[2], d));
                            break;
                        }
                    }
                }
            }
            if (out.size() < 4) {
                return out; // most of the wall isn't there yet
            }
            lines = out;
        }
        return lines;
    }

    private Line nearest(double px, double pz) {
        Line best = null;
        double least = Double.MAX_VALUE;
        for (Line l : lines()) {
            double d = Math.hypot(l.x - px, l.z - pz) + (pit.nets.there(net, l.strand) ? 0 : 60);
            if (d < least) {
                least = d;
                best = l;
            }
        }
        return best;
    }

    /** Whether there is rock at a place: silk isn't. */
    private boolean rock(double px, double py, double pz) {
        int id = block(px, py, pz);
        return id > 0 && VoxelType.isSolid(id) && id != VoxelType.SILK.ordinal();
    }

    /** Which way it is out of the rock at a place on its face. */
    private double[] out(double px, double py, double pz, double ax, double ay, double az) {
        double[] n = {ax * 2, ay * 2, az * 2};
        for (double r = 1; r < 3; r += 0.9) {
            for (int i = 0; i < 26; i++) {
                double h = 1 - 2 * (i + 0.5) / 26;
                double q = Math.sqrt(1 - h * h);
                double dx = Math.cos(i * 2.4) * q;
                double dz = Math.sin(i * 2.4) * q;
                double s = rock(px + dx * r, py + h * r, pz + dz * r) ? -1 : 1;
                n[0] += dx * s;
                n[1] += h * s;
                n[2] += dz * s;
            }
        }
        double l = far(n[0], n[1], n[2]);
        return l < 0.5 ? new double[]{ax, ay, az} : new double[]{n[0] / l, n[1] / l, n[2] / l};
    }

    /** Where a foot finds something near a place. */
    private double[] foot(double px, double py, double pz) {
        if (on == On.GROUND) {
            double g = Footing.ground(pit.world, px, py, pz, 2, 3);
            return Double.isNaN(g) ? null : new double[]{px, g, pz};
        }
        double[] silk = on == On.ROCK ? null : pit.nets.foothold(net, px, py, pz, on == On.LINE || on == On.THREAD ? 4.2 : 2.1);
        if (on == On.NET) {
            return silk;
        }
        double[] u = stride.up;
        for (double d = 2.6; d > -2.6; d -= 0.12) {
            double sx = px + u[0] * d;
            double sy = py + u[1] * d;
            double sz = pz + u[2] * d;
            if (rock(sx, sy, sz)) {
                if (d > 2.5) {
                    return silk;
                }
                double[] stone = {sx + u[0] * 0.1, sy + u[1] * 0.1, sz + u[2] * 0.1};
                return silk == null || far(stone[0] - px, stone[1] - py, stone[2] - pz) < far(silk[0] - px, silk[1] - py, silk[2] - pz) ? stone : silk;
            }
        }
        return silk;
    }

    // ------------------------------------------------------------------ getting about

    /**
     * Goes towards a place, over its net, along a line and over the rock, whichever lies between.
     *
     * @param wall  whether that place is on the rock
     * @param stops how near it goes
     * @return whether it is there
     */
    private boolean goes(boolean wall, double tx, double ty, double tz, double speed, double stops, float dt) {
        speed *= lame();
        switch (on) {
            case GROUND -> {
                double d = away(tx, tz);
                if (d < stops) {
                    stand();
                    face(tx, tz, dt, 3);
                    return true;
                }
                go(tx, tz, (float) speed);
                return false;
            }
            case NET -> {
                if (!wall) {
                    return crosses(tx, tz, speed, stops, dt);
                }
                if (line == null || !pit.nets.there(net, line.strand)) {
                    line = nearest(tx, tz);
                }
                if (line == null) {
                    halts();
                    return false;
                }
                if (crosses(line.strand.ax(), line.strand.az(), speed, 0.9, dt)) {
                    on = On.LINE;
                    along = 0;
                }
                return false;
            }
            case LINE -> {
                if (line == null) {
                    on = On.NET;
                    return false;
                }
                Weave.Strand s = line.strand;
                double l = Math.max(0.1, line.length);
                double go = speed * 0.8 * (wall ? 1 : -1);
                along += go * dt;
                double u = Math.clamp(along / l, 0, 1);
                double px = s.ax() + (line.x - s.ax()) * u;
                double py = s.ay() + (line.y - s.ay()) * u;
                double pz = s.az() + (line.z - s.az()) * u;
                moved(px, py, pz, 6, dt);
                double k = Math.max(0, 1 - (1 - u) * l / 3.4);
                Stride.turns(stride.up, line.nx * k, line.ny * k + (1 - k), line.nz * k, dt * 2.2);
                double w = wall ? 1 : -1;
                Stride.turns(stride.ahead, (line.x - s.ax()) * w, (line.y - s.ay()) * w, (line.z - s.az()) * w, dt * 2.6);
                if (wall && along >= l) {
                    on = On.ROCK;
                } else if (!wall && along <= 0) {
                    on = On.NET;
                }
                return false;
            }
            case ROCK -> {
                if (wall) {
                    return climbs(tx, ty, tz, speed, stops, dt);
                }
                if (line == null) {
                    line = nearest(x, z);
                }
                if (line == null) {
                    halts();
                } else if (climbs(line.x, line.y, line.z, speed, 2.4, dt)) { // it reaches for it: where it is made fast can be deep in a dent
                    on = On.LINE;
                    along = line.length;
                } else {
                    // In a dent, or under a ledge, the rock leads nowhere. Then it lets itself down to it on a thread.
                    double far = far(line.x - x, line.y - y, line.z - z);
                    if (far < nearest - 0.3 || line != towards) {
                        towards = line;
                        nearest = far;
                        stuck = 0;
                    }
                    stuck += dt;
                    if (stuck > 1.6) {
                        on = On.THREAD;
                        hung = 0;
                        hangs[0] = x;
                        hangs[1] = y;
                        hangs[2] = z;
                    }
                }
                return false;
            }
            case THREAD -> {
                if (line == null) {
                    line = nearest(x, z);
                }
                if (line == null) {
                    halts();
                    return false;
                }
                towards = null;
                blocked = 0;
                double l = Math.max(0.5, far(line.x - hangs[0], line.y - hangs[1], line.z - hangs[2]));
                hung = Math.min(1, hung + 3.4 * lame() * dt / l);
                // Out from the wall a little on the way, as far as it swings.
                double swing = Math.min(3, l * 0.25) * Math.sin(Math.PI * hung);
                moved(hangs[0] + (line.x - hangs[0]) * hung + line.nx * swing, hangs[1] + (line.y - hangs[1]) * hung, hangs[2] + (line.z - hangs[2]) * hung + line.nz * swing, 6, dt);
                Stride.turns(stride.up, line.nx, line.ny, line.nz, dt * 2.2);
                Stride.turns(stride.ahead, line.x - hangs[0], line.y - hangs[1], line.z - hangs[2], dt * 2.6);
                System.arraycopy(hangs, 0, drawn, 0, 3);
                drawnWide = 0;
                draw = 0.12f;
                if (hung >= 1) {
                    on = On.LINE;
                    along = line.length;
                }
                return false;
            }
        }
        return false;
    }

    /** The line it is on its way to over the rock, how near it has got to where that ends, and for how long it has got no nearer. */
    private Line towards;
    private double nearest;
    private float stuck;

    /** Where the thread is made fast that it lets itself down on, and how far down it is, 0 to 1. */
    private final double[] hangs = new double[3];
    private double hung;

    /** Has got to a place in this tick, and is as fast as that makes it. */
    private void moved(double px, double py, double pz, double most, float dt) {
        double dx = px - x;
        double dy = py - y;
        double dz = pz - z;
        double d = far(dx, dy, dz);
        double k = d > most * dt ? most * dt / d : 1; // never a jump
        x += dx * k;
        y += dy * k;
        z += dz * k;
        vx = (float) (dx * k / dt);
        vy = (float) (dy * k / dt);
        vz = (float) (dz * k / dt);
    }

    private static final double[] ASIDE = {0, 0.5, -0.5, 1, -1, 1.6, -1.6, 2.3, -2.3};

    /** Over the net: only where its feet find strands, round what is torn. */
    private boolean crosses(double tx, double tz, double speed, double stops, float dt) {
        double d = Math.hypot(tx - x, tz - z);
        if (d < stops + 0.05) {
            halts();
            return true;
        }
        steers -= dt;
        double want = Math.atan2(tz - z, tx - x);
        if (steers <= 0) {
            steers = 0.3f;
            double step = Math.min(2, d);
            int here = Math.min(4, stride.finds(x, y, z, this::foot));
            double from = Math.hypot(x - net.x, z - net.z);
            int most = 2;
            way = Double.NaN;
            for (double way : ASIDE) {
                double a = way * side; // once it goes round something on one side it stays on that
                double px = x + Math.cos(want + a) * step;
                double pz = z + Math.sin(want + a) * step;
                double r = Math.hypot(px - net.x, pz - net.z);
                if (r > 51.6 && r > from) {
                    continue; // past the frame there is nothing but the lines
                }
                int n = stride.finds(px, net.high(px, pz), pz, this::foot);
                if (n >= 5) {
                    this.way = a;
                    break;
                }
                if (n > most && n >= here - 1) {
                    most = n;
                    this.way = a; // better than nothing, if there is nothing better
                }
            }
        }
        if (Math.abs(way) > 0.1) {
            side = Math.signum(way);
        }
        if (Double.isNaN(way)) {
            blocked += dt;
            halts();
            return false;
        }
        blocked = Math.max(0, blocked - dt * 0.5f);
        double turn = Math.IEEEremainder(want + way - Math.atan2(stride.ahead[2], stride.ahead[0]), 2 * Math.PI);
        double go = speed * Math.min(1, (d - stops) * 0.9 + 0.15) * Math.max(0.25, Math.cos(turn));
        float k = Math.min(1, dt * 4);
        vx += (float) (Math.cos(want + way) * go - vx) * k;
        vz += (float) (Math.sin(want + way) * go - vz) * k;
        double wasAt = y;
        x += vx * dt;
        z += vz * dt;
        settles(dt);
        vy = (float) ((y - wasAt) / dt);
        Stride.turns(stride.ahead, Math.cos(want + way), 0, Math.sin(want + way), dt * 2.4);
        return false;
    }

    /** As high as its net is there, and square to it. */
    private void settles(float dt) {
        double h = net.high(x, z);
        y += (h - y) * Math.min(1, dt * 10);
        double k = 2 * net.sag / (50.0 * 50.0);
        Stride.turns(stride.up, -(x - net.x) * k, 1, -(z - net.z) * k, dt * 2);
    }

    /** Over the rock, whichever way up that is. */
    private boolean climbs(double tx, double ty, double tz, double speed, double stops, float dt) {
        double[] u = stride.up;
        double dx = tx - x;
        double dy = ty - y;
        double dz = tz - z;
        double d = far(dx, dy, dz);
        if (d < stops + 0.05) {
            halts();
            return true;
        }
        double out = dx * u[0] + dy * u[1] + dz * u[2];
        dx -= out * u[0];
        dy -= out * u[1];
        dz -= out * u[2];
        double l = Math.max(1e-6, far(dx, dy, dz));
        double go = speed * Math.min(1, d * 0.9);
        double px = x + dx / l * go * dt;
        double py = y + dy / l * go * dt;
        double pz = z + dz / l * go * dt;
        double[] g = face(px, py, pz);
        if (g == null) {
            blocked += dt;
            halts();
            return false;
        }
        double wx = x;
        double wy = y;
        double wz = z;
        moved(g[0], g[1], g[2], Math.max(2, speed * 1.6), dt);
        blocked = far(x - wx, y - wy, z - wz) < speed * dt * 0.15 ? blocked + dt : Math.max(0, blocked - dt);
        upright(dt);
        Stride.turns(stride.ahead, dx, dy, dz, dt * 2.6);
        return false;
    }

    private float feels;
    private final double[] outward = new double[3];

    private void upright(float dt) {
        feels -= dt;
        if (feels <= 0) {
            feels = 0.15f;
            double[] n = out(x + stride.up[0] * 0.3, y + stride.up[1] * 0.3, z + stride.up[2] * 0.3, stride.up[0], stride.up[1], stride.up[2]);
            System.arraycopy(n, 0, outward, 0, 3);
        }
        Stride.turns(stride.up, outward[0], outward[1], outward[2], dt * 2.6);
    }

    /** The face of the rock under a place, by what is up for it. */
    private double[] face(double px, double py, double pz) {
        double[] u = stride.up;
        for (double d = 2.4; d > -2.6; d -= 0.08) {
            double sx = px + u[0] * d;
            double sy = py + u[1] * d;
            double sz = pz + u[2] * d;
            if (pit.missing(sx, sy, sz)) {
                return null;
            }
            if (rock(sx, sy, sz)) {
                return d > 2.3 ? null : new double[]{sx + u[0] * 0.08, sy + u[1] * 0.08, sz + u[2] * 0.08};
            }
        }
        return null;
    }

    private void halts() {
        if (on == On.GROUND) {
            stand();
            return;
        }
        vx *= 0.8f;
        vy *= 0.8f;
        vz *= 0.8f;
    }

    /** Stays where it is, and keeps its feet. */
    private void sits(float dt) {
        halts();
        if (on == On.NET) {
            settles(dt);
        } else if (on == On.ROCK) {
            upright(dt);
        }
    }

    private void looksAt(double tx, double ty, double tz, float dt, double quick) {
        if (on == On.GROUND) {
            face(tx, tz, dt, quick);
        } else {
            Stride.turns(stride.ahead, tx - x, ty - y, tz - z, dt * quick);
        }
    }

    // ------------------------------------------------------------------ what it does with its day

    @Override
    void boom(double fx, double fy, double fz, double d) {
        // The whole net shakes: that is nothing it can eat. Into its crack.
        if (net != null && does != Does.FLEES) {
            flees(9 + random.nextFloat() * 8);
        }
    }

    private void flees(float seconds) {
        what = null;
        whom = null;
        job = null;
        does = Does.FLEES;
        left = seconds;
        line = on == On.NET ? nearest(x, z) : line;
    }

    @Override
    void minds() {
        // No eyes and no ears: what it knows it has from its net, or from its feet.
        food = Math.min(1, food + (float) (pit.shoal(x, y, z) * 0.01));
        at = nearest(net == null ? 9 : 3.4);
        if (net == null || does == Does.FLEES || does == Does.WINDS || does == Does.BITES || does == Does.DRINKS || does == Does.WRAPS || does == Does.NIPS || does == Does.WANDERS) {
            return;
        }
        Nets.Tug g = pit.nets.felt(net);
        // On the wall it has a foot on the line, as long as it hasn't gone far from that.
        if (g == null || g.at() <= seenTug || on == On.ROCK && (line == null || far(line.x - x, line.y - y, line.z - z) > 26)) {
            return;
        }
        seenTug = g.at();
        // What hangs on a line out by the wall is none of its business.
        if (g.how() < 0.3f || Math.hypot(g.x() - net.x, g.z() - net.z) > 53 || g.by() == this || g.by() instanceof Quarry q && q == whom && hangs(q) || does == Does.FEELS && g.by() == what) {
            return;
        }
        if (does != Does.GOES) {
            left = 0.5f + random.nextFloat() * 0.7f + (on == On.ROCK ? 0.8f : 0); // it feels where that came from, before it goes
        } else if (what instanceof Quarry && !(g.by() instanceof Quarry)) {
            return;
        }
        what = g.by();
        toX = g.x();
        toY = g.y();
        toZ = g.z();
        job = null;
        does = Does.GOES;
    }

    private Weave.Strand wants() {
        for (int i = 0; i < 6; i++) {
            Weave.Strand s = pit.nets.wants(net, x, z, skips.keySet());
            if (s == null) {
                return null;
            }
            fast = false;
            second = Math.hypot(s.bx() - x, s.bz() - z) < Math.hypot(s.ax() - x, s.az() - z);
            tries = 0;
            return s;
        }
        return null;
    }

    private void idles() {
        here = false;
        what = null;
        job = null;
        if (hangs(whom)) {
            back = Math.max(back, pit.age + 5); // it doesn't forget who hangs there
        } else {
            whom = null;
        }
        if (net == null) {
            does = Does.SITS;
            left = 4;
            return;
        }
        skips.values().removeIf(when -> pit.age - when > 90 || when > pit.age);
        // One that hangs there from before: that is what it is kept for.
        for (Mob m : food < 0.7f ? pit.mobs() : List.<Mob>of()) {
            if (m instanceof Deep d && d.snare != null && !d.snare.loose && d.snare.swathed >= 1 && d.meat > 0.1f && Math.abs(d.y - net.high(d.x, d.z)) < 4) {
                what = d;
                does = Does.GOES;
                left = 1;
                return;
            }
        }
        prey = null;
        if (food < 0.6f || random.nextFloat() < 0.2f) {
            prey = limpet();
        }
        if (prey != null) {
            does = Does.HUNTS;
            left = 40;
            return;
        }
        job = random.nextFloat() < (net.spun < 1 ? 0.92f : 0.7f) ? wants() : null;
        if (job != null) {
            does = net.spun < 1 ? Does.SPINS : Does.MENDS;
            return;
        }
        does = random.nextFloat() < (pit.night ? 0.2f : 0.5f) ? Does.RESTS : Does.SITS;
        left = 14 + random.nextFloat() * 26;
    }

    /** One on the wall that stands open, and that it needn't go far for. */
    private Mob limpet() {
        Mob best = null;
        double least = 34;
        Line l = on == On.ROCK ? null : nearest(x, z);
        double fx = l == null ? x : l.x;
        double fy = l == null ? y : l.y;
        double fz = l == null ? z : l.z;
        for (Mob m : pit.mobs()) {
            if (m instanceof Limpet p && !m.gone() && m.meat > 0.1f && !(p.isShut() && !m.dead)) {
                double d = far(m.x - fx, m.y - fy, m.z - fz);
                if (d < least) {
                    least = d;
                    best = m;
                }
            }
        }
        return best;
    }

    @Override
    void lives(float dt) {
        left -= dt;
        taps += dt;
        shrinks = Math.max(0, shrinks - dt);
        bites -= dt;
        rears += ((warns > 0 || (does == Does.BITES || does == Does.NIPS && sips == 0) && left < 0.5f ? 1 : 0) - rears) * Math.min(1, dt * 7);
        feeling = eases(feeling, does == Does.FEELS, dt);
        eating = eases(eating, does == Does.FEASTS || does == Does.DRINKS && left < 1.4f || does == Does.NIPS && sips > 0, dt);
        laying = eases(laying, draw > 0 && drawnWide > 0, dt);
        if (what instanceof Quarry q) {
            toX = q.x();
            toY = q.y();
            toZ = q.z();
        } else if (what instanceof Mob m) {
            toX = m.x;
            toY = m.y;
            toZ = m.z;
        }
        double d = away(toX, toZ);
        if (touched(dt)) {
            return;
        }
        if (whom != null && AWAY.contains(does)) {
            if (!hangs(whom)) {
                whom = null;
                if (does == Does.LEAVES || does == Does.BIDES || does == Does.WANDERS) {
                    idles();
                }
            } else if (pit.age > back || notices(dt)) {
                if (pit.age <= back) {
                    whom.notes("The whole net has gone still. Then it starts to hum.");
                }
                what = whom;
                job = null;
                prey = null;
                blocked = 0;
                does = Does.GOES;
                left = 0;
            }
        }
        switch (does) {
            case SITS -> {
                if (net != null && !here && !(on == On.NET && Math.hypot(net.x - x, net.z - z) < 1.6)) {
                    goes(false, net.x, 0, net.z, 2.6, 1, dt); // in the middle, where all of it comes together
                } else {
                    sits(dt);
                }
                if (left <= 0) {
                    idles();
                }
            }
            case RESTS -> {
                line = line == null ? nearest(home.x(), home.z()) : line;
                if (line == null || goes(true, line.x, line.y - 1, line.z, 2.6, 1.8, dt)) {
                    sits(dt);
                    looksAt(x, y - 9, z, dt, 1);
                } else if (left < 8) {
                    left = 8;
                }
                if (left <= 0 || blocked > 5) {
                    blocked = 0;
                    idles();
                }
            }
            case GOES -> {
                if (left > 0 && d > 6) {
                    sits(dt);
                    looksAt(toX, toY, toZ, dt, 2);
                    break;
                }
                if (net != null && Math.hypot(toX - net.x, toZ - net.z) > 54) {
                    idles();
                } else if (goes(false, toX, toY, toZ, 6.2, 3.1, dt)) {
                    does = Does.FEELS;
                    left = what instanceof Quarry ? 1.3f : 2.2f + random.nextFloat();
                    pit.sound(Sound.CRAB_CLATTER, this, 0.5f, 1.1f);
                    shows(40);
                } else if (blocked > 4 || left < -25) {
                    blocked = 0;
                    idles();
                }
            }
            case FEELS -> {
                sits(dt);
                looksAt(toX, toY, toZ, dt, 3);
                if (left <= 0) {
                    decides(d);
                }
            }
            case WRAPS -> {
                if (what instanceof Deep m && m.snare != null) {
                    winds(m, dt);
                    break;
                }
                circles(toX, toZ, dt);
                silk(toX, toY, toZ, what instanceof Mob m ? m.wide() : 0.3, what instanceof Mob m ? m.tall() : 1, dt);
                if (what instanceof Mob m) {
                    if (m.dead) {
                        m.meat -= dt * 0.12f;
                    } else {
                        m.hurt(dt * 18, 0, 0, null);
                    }
                }
                if (left <= 0) {
                    food = Math.min(1, food + 0.3f);
                    if (what instanceof Mob m) {
                        m.meat = 0;
                    }
                    idles();
                }
            }
            case WINDS -> winds(dt);
            case BITES -> {
                looksAt(toX, toY, toZ, dt, 4);
                goes(false, toX, toY, toZ, 5, 1.5, dt);
                if (whom == null || !whom.there() || away(whom) > 7) {
                    idles();
                } else if (left <= 0) {
                    if (gets(whom, VENOM, 3)) {
                        pit.hit(this, whom, VENOM);
                        whom.notes("It bites, and it burns, and then you can't feel where.");
                        bitten++;
                    }
                    if (food < 0.5f || random.nextFloat() < 0.3f) {
                        drinks(2.5f);
                    } else {
                        lets();
                    }
                }
            }
            case DRINKS -> {
                looksAt(toX, toY, toZ, dt, 4);
                goes(false, toX, toY, toZ, 3, 1.5, dt);
                if (whom == null || !whom.there() || away(whom) > 7) {
                    idles();
                } else if (left <= 0) {
                    if (gets(whom, DRINKS, 2)) {
                        pit.hit(this, whom, DRINKS);
                        if (sips == 0) {
                            whom.notes("It drinks.");
                        }
                        bitten++;
                        food = Math.min(1, food + 0.12f);
                    }
                    left = 1.9f;
                    if (++sips > 2) {
                        lets();
                    }
                }
            }
            case NIPS -> {
                looksAt(toX, toY, toZ, dt, 4);
                goes(false, toX, toY, toZ, 4, 1.7, dt);
                if (!(what instanceof Deep m) || m.snare == null || m.snare.loose || away(m.x, m.z) > 7) {
                    idles();
                } else if (left <= 0) {
                    if (!m.snare.bitten) {
                        m.snare.bites();
                        pit.sound(Sound.CRAB_CLATTER, this, 0.6f, 0.9f);
                    }
                    if (sips++ < (food < 0.8f ? 4 : 1) && m.meat > 0) {
                        left = 1.8f;
                        if (sips > 1) {
                            m.meat -= 0.13f;
                            food = Math.min(1, food + 0.09f);
                        }
                    } else {
                        idles();
                    }
                }
            }
            case LEAVES -> {
                if (net == null) {
                    goes(false, x * 2 - toX, y, z * 2 - toZ, 2, 0.2, dt);
                } else {
                    // Back to the middle, where it feels all of the net; and if they hang there, a way off from them.
                    double hx = net.x - toX;
                    double hz = net.z - toZ;
                    double l = Math.hypot(hx, hz);
                    if (l < 2) {
                        hx = x - toX;
                        hz = z - toZ;
                        l = Math.max(0.1, Math.hypot(hx, hz));
                    }
                    double k = Math.max(l, 15) / l;
                    goes(false, toX + hx * k, 0, toZ + hz * k, 3, 1, dt);
                }
                if (whom == null) {
                    idles();
                }
            }
            case BIDES -> {
                if (goes(false, spotX, 0, spotZ, 1.8, 0.8, dt) || blocked > 2) {
                    sits(dt);
                    if (left <= 0) { // it feels after them with one foot now and then
                        left = 4 + random.nextFloat() * 5;
                        pit.sound(Sound.CRAB_CLATTER, this, 0.25f, 1.2f);
                    }
                }
                if (whom == null) {
                    idles();
                }
            }
            case WANDERS -> {
                if (goes(true, spotX, spotY, spotZ, 2.4, 2.5, dt)) {
                    sits(dt);
                } else {
                    left = Math.max(left, 3);
                }
                balks = blocked > 1.2 ? balks + 1 : on == On.ROCK && blocked == 0 && far(vx, vy, vz) > 1 ? 0 : balks;
                if (balks > 7) {
                    nowhere.add(line.strand.id()); // there is no getting on from there
                    does = Does.LEAVES;
                } else if (left <= 0 || blocked > 1.2) {
                    blocked = 0;
                    left = 4 + random.nextFloat() * 9;
                    strolls();
                }
                if (whom == null) {
                    idles();
                }
            }
            case MENDS, SPINS -> strings(dt);
            case HUNTS -> {
                if (prey == null || prey.meat <= 0.05f || left < 0 || blocked > 4) {
                    blocked = 0;
                    prey = null;
                    does = Does.RESTS;
                    left = 5;
                } else if (goes(true, prey.x, prey.y, prey.z, 3.4, 1.5, dt)) {
                    does = Does.FEASTS;
                    left = 14;
                    pit.sound(Sound.CRAB_CLATTER, this, 0.5f, 1.2f);
                }
            }
            case FEASTS -> {
                sits(dt);
                if (prey == null || left < 0) {
                    does = Does.RESTS;
                    left = 6;
                } else {
                    looksAt(prey.x, prey.y, prey.z, dt, 3);
                    if (!prey.dead) {
                        prey.hurt(dt * 11, 0, 0, null); // it gets a claw under the rim, and pulls
                    } else if (eats(prey, dt)) {
                        prey = null;
                    }
                }
            }
            case FLEES -> {
                if (line == null) {
                    line = net == null ? null : nearest(x, z);
                }
                if (line != null) {
                    if (goes(true, line.x, line.y + 3, line.z, 6.5, 1.5, dt)) {
                        sits(dt);
                    }
                } else if (at != null) {
                    goes(false, x * 2 - at.x(), y, z * 2 - at.z(), 5, 0.5, dt);
                } else {
                    sits(dt);
                }
                if (left <= 0) {
                    idles();
                }
            }
        }
    }

    /** Somebody is at its feet who isn't in its net: it rears up, and whoever stays there is bitten. */
    private boolean touched(float dt) {
        boolean there = at != null && at.there() && away(at) < (on == On.ROCK ? 3.4 : 3.1);
        boolean minds = there && does != Does.WINDS && does != Does.BITES && does != Does.DRINKS && does != Does.LEAVES && does != Does.GOES && does != Does.FEELS && does != Does.FLEES && (on == On.ROCK || on == On.GROUND && (hurt > 0 || pit.bold));
        if (!minds) {
            warns = 0;
            return false;
        }
        if (on == On.GROUND && hurt > 0) {
            what = whom = at;
            does = Does.WINDS;
            return false;
        }
        if (warns == 0) {
            pit.sound(Sound.CRAB_CLATTER, this, 0.8f, 0.8f);
        }
        warns += dt;
        sits(dt);
        looksAt(at.x(), at.y() + 1, at.z(), dt, 5);
        if (warns > 1.1f && bites <= 0) {
            bites = 1.6f;
            if (gets(at, BITE, 1.8)) {
                pit.hit(this, at, BITE);
            }
        }
        return true;
    }

    private int sips;

    /** With no more than that gone, the silk round somebody is as good as new: it only drinks. */
    private static final float HOLDS = 0.8f;

    private void drinks(float in) {
        does = Does.DRINKS;
        left = in;
        sips = 0;
    }

    /** It lets them hang, for as long as it likes, and does what it pleases until then. */
    private void lets() {
        left = 4;
        blocked = 0;
        back = pit.age + HANGS + random.nextFloat() * (HANGS_ON - HANGS);
        does = Does.LEAVES;
        if (net == null || whom == null) {
            return;
        }
        float likes = pit.likes >= 0 ? pit.likes : random.nextFloat();
        if (likes < 0.36f) {
            Line l = on == On.ROCK ? line : somewhere();
            if (l != null) {
                // Off, and up the wall. There it feels nothing of the net.
                line = l;
                does = Does.WANDERS;
                balks = 0;
                back = pit.age + 38 + random.nextFloat() * 40;
                strolls();
                return;
            }
        } else if (likes < 0.62f) {
            job = pit.nets.wants(net, whom.x(), whom.z(), skips.keySet());
            if (job != null) {
                fast = false;
                second = Math.hypot(job.bx() - x, job.bz() - z) < Math.hypot(job.ax() - x, job.az() - z);
                tries = 0;
                does = Does.MENDS;
                back = pit.age + 16 + random.nextFloat() * 24;
                return;
            }
        }
        if (likes < 0.84f) {
            // It stays by them, a step or two off.
            double a = Math.atan2(z - whom.z(), x - whom.x()) + (random.nextBoolean() ? 1 : -1) * (0.4 + random.nextDouble());
            spotX = whom.x() + Math.cos(a) * 5;
            spotZ = whom.z() + Math.sin(a) * 5;
            does = Does.BIDES;
            back = pit.age + HANGS + random.nextFloat() * 18;
        }
    }

    /** Where it goes while it does as it pleases. */
    private double spotX;
    private double spotY;
    private double spotZ;

    /** How often it has turned back on the wall without getting on; and the lines that end where there is no getting on. */
    private int balks;
    private final java.util.Set<Integer> nowhere = new java.util.HashSet<>();

    /** One of the lines nearest to it that lead to a wall it can walk on; or null. */
    private Line somewhere() {
        List<Line> all = new ArrayList<>();
        for (Line l : lines()) {
            if (pit.nets.there(net, l.strand) && !nowhere.contains(l.strand.id())) {
                all.add(l);
            }
        }
        all.sort(java.util.Comparator.comparingDouble(l -> Math.hypot(l.x - x, l.z - z)));
        return all.isEmpty() ? null : all.get(random.nextInt(Math.min(4, all.size())));
    }

    /** Somewhere else on the wall over where its line is fast. */
    private void strolls() {
        // Up, for choice; and if that is no way to go, along the wall or down it.
        double a = Math.atan2(line.z, line.x) + (random.nextDouble() - 0.5) * (balks > 0 ? 0.9 : 0.5);
        spotY = line.y + (balks > 0 ? -14 + random.nextDouble() * 26 : 5 + random.nextDouble() * 15);
        double r = com.example.abyss.world.gen.throat.ThroatGenerator.wallAt((int) spotY, (float) Math.IEEEremainder(a, 2 * Math.PI));
        spotX = Math.cos(a) * r;
        spotZ = Math.sin(a) * r;
    }

    /** Whether somebody hangs in its silk, and isn't about to be out of it. */
    private boolean hangs(Quarry q) {
        return q != null && q.there() && q.swathed() > 0.2f && (net == null || pit.held(q));
    }

    /** Whether it feels that somebody gets loose there: at once beside them, sooner or later while it is at something else, and on the wall not at all. */
    private boolean notices(float dt) {
        return stirs(whom) && switch (does) {
            case WANDERS, RESTS, HUNTS, FEASTS -> false;
            case BIDES -> whom.swathed() < HOLDS;
            case MENDS, SPINS -> whom.swathed() < LOOSE && random.nextFloat() < dt * 0.3f;
            default -> whom.swathed() < LOOSE;
        };
    }

    /** Whether it has just felt somebody move in there. */
    private boolean stirs(Quarry q) {
        Nets.Tug g = net == null ? null : pit.nets.felt(net);
        return net == null || g != null && g.by() == q && g.how() > 0.5f && pit.age - g.at() < 1.5;
    }

    /** It lays silk round whoever that is, thread on thread, its back to them. */
    private void winds(float dt) {
        if (whom == null || !whom.there() || away(whom) > 9 || net != null && Math.abs(whom.y() - y) > 5) {
            // Cut loose, and gone.
            idles();
            left = Math.min(left, 3);
            return;
        }
        if (shrinks > 0) {
            looksAt(whom.x(), whom.y() + 0.5, whom.z(), dt, 4);
            goes(false, x * 2 - whom.x(), y, z * 2 - whom.z(), 3, 0.1, dt);
            return;
        }
        if (away(whom.x(), whom.z()) > 4.6) {
            goes(false, whom.x(), whom.y(), whom.z(), 5, 3, dt);
            return;
        }
        if (circles(whom.x(), whom.z(), dt)) {
            float was = whom.swathed();
            whom.swathe(dt / WINDS);
            silk(whom.x(), whom.y(), whom.z(), 0.32, whom.height(), dt);
            drawnLaid = whom.laid();
            drawnAlong = whom.along();
            float is = whom.swathed();
            if (was < 0.35f && is >= 0.35f) {
                whom.notes("Round and round. It is at your arms already.");
            } else if (was < 0.8f && is >= 0.8f) {
                whom.notes("You can't move your arms.");
            }
            if (is >= 1) {
                if (bitten == 0) {
                    does = Does.BITES;
                    left = 1.5f;
                } else if (food < 0.5f || random.nextFloat() < 0.5f) {
                    drinks(1.5f);
                } else {
                    lets();
                }
            }
        }
    }

    /** The same round one with wings that has flown into it: its wings first, that beat about, and then all of it. */
    private void winds(Deep m, float dt) {
        if (m.gone() || m.snare.loose || away(m.x, m.z) > 12) {
            idles();
        } else if (shrinks > 0) {
            looksAt(m.x, m.y, m.z, dt, 4);
            goes(false, x * 2 - m.x, y, z * 2 - m.z, 3, 0.1, dt);
        } else if (away(m.x, m.z) > 4.6) {
            goes(false, m.x, m.y, m.z, 5, 3, dt);
            blocked = blocked > 4 ? 0 : blocked;
        } else if (circles(m.x, m.z, dt)) {
            m.snare.swathe(dt / BINDS);
            silk(m.x, m.y - 0.35, m.z, 0.3 + 0.35 * (1 - m.snare.swathed), 0.9, dt);
            if (m.snare.swathed >= 1) {
                does = Does.NIPS;
                left = 1.4f;
                sips = 0;
            }
        }
    }

    /** Seconds it takes to wind in one of those. */
    private static final float BINDS = 7;

    private float turnsIn;

    /** Round about something, close to and with its back to it. Whether it stands so that its silk gets there. */
    private boolean circles(double tx, double tz, float dt) {
        double d = Math.max(0.05, Math.hypot(x - tx, z - tz));
        double ax = (x - tx) / d;
        double az = (z - tz) / d;
        if (on == On.GROUND) {
            face(x + ax * 5, z + az * 5, dt, 4);
            if (Math.abs(d - WINDS_AT) > 0.5) {
                double k = Math.signum(WINDS_AT - d) * 1.2;
                vx = (float) (ax * k);
                vz = (float) (az * k);
            } else {
                stand();
            }
        } else {
            Stride.turns(stride.ahead, ax, 0, az, dt * 3.6);
            steers -= dt;
            turnsIn -= dt;
            double a = Math.atan2(az, ax) + side * 0.4;
            double px = tx + Math.cos(a) * WINDS_AT;
            double pz = tz + Math.sin(a) * WINDS_AT;
            if (steers <= 0) {
                steers = 0.25f;
                // Only as far as there are strands to stand on; then back the other way.
                if (stride.finds(px, net.high(px, pz), pz, this::foot) < 5) {
                    side = -side;
                    turnsIn = turnsIn > 0 ? 1.4f : 0.5f;
                }
            }
            double go = turnsIn > 0 ? 0 : ROUND;
            double l = Math.max(0.1, Math.hypot(px - x, pz - z));
            double out = (WINDS_AT - d) * 1.6;
            float k = Math.min(1, dt * 5);
            vx += (float) ((px - x) / l * go + ax * out - vx) * k;
            vz += (float) ((pz - z) / l * go + az * out - vz) * k;
            double wasAt = y;
            x += vx * dt;
            z += vz * dt;
            settles(dt);
            vy = (float) ((y - wasAt) / dt);
        }
        double c = on == On.GROUND ? Math.cos(yaw) : stride.ahead[0];
        double s = on == On.GROUND ? Math.sin(yaw) : stride.ahead[2];
        return d < 3.5 && c * ax + s * az > 0.75;
    }

    private void silk(double tx, double ty, double tz, double wide, double tall, float dt) {
        draws -= dt;
        if (draws <= 0) {
            draws = 0.45f;
            pit.sound(Sound.NET_TWANG, this, 0.2f, 1.5f + 0.3f * random.nextFloat());
        }
        drawn[0] = tx;
        drawn[1] = ty;
        drawn[2] = tz;
        drawnWide = wide;
        drawnTall = tall;
        drawnLaid = 0;
        draw = 0.12f;
    }

    /** Where the thread goes that comes out of it, for as long as it draws one. */
    private final double[] drawn = new double[3];
    private float draw;
    /** How wide and tall that is, if it goes round something; 0 for the end of a strand. */
    private double drawnWide;
    private double drawnTall;
    /** How far whoever that is lies, and which way their feet are. */
    private float drawnLaid;
    private double drawnAlong;

    /** Lays the strand it is at: fast at one end, over to the other, and fast there. */
    private void strings(float dt) {
        Weave.Strand s = job;
        if (s == null || pit.nets.there(net, s)) {
            job = s == null ? null : wants();
            if (job == null || net.spun >= 1 && random.nextFloat() < 0.3f) {
                does = Does.SITS;
                left = 1 + random.nextFloat() * 4;
                job = null;
            }
            return;
        }
        boolean to = fast != second; // the near end first, then the far one
        double tx = to ? s.bx() : s.ax();
        double ty = to ? s.by() : s.ay();
        double tz = to ? s.bz() : s.az();
        tries += dt;
        boolean there = goes(false, tx, ty, tz, net.spun < 1 ? 3 : 2.6, 1.4, dt) || away(tx, tz) < 2.6 && blocked > 0.6;
        if (fast) {
            double fx = to ? s.ax() : s.bx();
            double fy = to ? s.ay() : s.by();
            double fz = to ? s.az() : s.bz();
            drawn[0] = fx;
            drawn[1] = fy;
            drawn[2] = fz;
            drawnWide = 0;
            draw = 0.12f;
        }
        if (there) {
            blocked = 0;
            if (!fast) {
                fast = true;
                tries = 0;
            } else {
                pit.nets.lays(net, s);
                pit.sound(Sound.NET_TWANG, this, 0.3f, 1.4f);
                // A new net is laid in one go; in a done one it stops between two gaps, and feels whether anything stirs.
                job = net.spun < 1 && random.nextFloat() > 0.03f || random.nextFloat() < 0.5f ? wants() : null;
                if (job == null) {
                    does = Does.SITS;
                    here = true;
                    left = 8 + random.nextFloat() * 25;
                }
            }
        } else if (tries > 20 || blocked > 3) {
            skips.put(s.id(), pit.age);
            blocked = 0;
            idles();
        }
    }

    /** It knows now what that is. */
    private void decides(double d) {
        if (what instanceof Quarry q) {
            q.meets(Creature.NET_SPINNER, true);
            if (!q.there() || d > 6) {
                idles();
                return;
            }
            if (whom != q) {
                whom = q;
                bitten = 0;
                q.notes("Something taps you all over. Then it begins to turn you.");
            }
            if (q.swathed() > (bitten > 0 ? HOLDS : 0.92f)) {
                if (bitten == 0) {
                    does = Does.BITES;
                    left = 1;
                } else {
                    drinks(1);
                }
            } else {
                does = Does.WINDS;
            }
        } else if (what instanceof Loose l) {
            // Nothing to eat: out with it.
            pit.nets.clears(l.x, l.y, l.z, 0.9);
            pit.keeper.sound(Sound.NET_TWANG, l.x, l.y, l.z, 0.7f, 1.3f);
            idles();
        } else if (what instanceof Deep m && m.snare != null && m.snare.swathed >= 1) {
            does = Does.NIPS;
            left = 1;
            sips = 0;
        } else if (what instanceof Mob m && m.weight() < 4 && !m.gone()) {
            does = Does.WRAPS;
            left = m.dead ? 3 : 5;
        } else {
            idles();
        }
    }

    @Override
    void follows(float dt) {
        if (on == On.GROUND) {
            stride.ahead[0] = Math.cos(yaw);
            stride.ahead[1] = 0;
            stride.ahead[2] = Math.sin(yaw);
        } else {
            yaw = Math.atan2(stride.ahead[2], stride.ahead[0]);
        }
        stride.squares();
        draw = Math.max(0, draw - dt);
        if (dead) {
            curls = Math.min(1, curls + dt * 1.4f);
        } else if (!falls) {
            stride.tick(x, y, z, vx, vy, vz, dt, 1.55, 0.75, this::foot);
            if (stride.landed() > 0 && on != On.ROCK && far(vx, vy, vz) > 4) {
                pit.sound(Sound.NET_TWANG, this, 0.16f, 0.7f + 0.2f * random.nextFloat());
            }
        }
    }

    private float curls;

    /** What a tick begins with for its feet: before anything has moved. */
    @Override
    void steps(float dt) {
        stride.begins();
    }

    // ------------------------------------------------------------------ being fought

    @Override
    void struck(Quarry by, float harm) {
        super.struck(by, harm);
        at = by;
        if (hurt > tough() * 0.6f) {
            flees(45 + random.nextFloat() * 25);
            return;
        }
        shrinks = 0.8f + 0.012f * harm; // it lets go of the thread and draws its legs in
        if (by != null && by.there() && away(by) < 6) {
            what = whom = by;
            does = Does.WINDS;
        }
    }

    @Override
    boolean busy() {
        return whom != null;
    }

    @Override
    Creature creature() {
        return Creature.NET_SPINNER;
    }

    @Override
    float sight() {
        return 0;
    }

    @Override
    float ears() {
        return 2;
    }

    @Override
    float tough() {
        return 150;
    }

    @Override
    float weight() {
        return 4;
    }

    @Override
    float wide() {
        return 1.3f;
    }

    @Override
    float tall() {
        return 2.2f;
    }

    @Override
    int steps() {
        return 2;
    }

    @Override
    int drops() {
        return 3;
    }

    @Override
    float reach() {
        return 5.4f;
    }

    @Override
    Sound voice() {
        return Sound.CRAB_CLATTER;
    }

    @Override
    int[] crumbs() {
        return Bits.SHELL;
    }

    @Override
    String doing() {
        return does.name();
    }

    /** How many of its feet stand on something, and what it is on: for checks. */
    int stands() {
        int n = 0;
        for (boolean b : stride.holds) {
            n += b ? 1 : 0;
        }
        return n;
    }

    double[][] feet() {
        return stride.at;
    }

    boolean onNet() {
        return on == On.NET;
    }

    Weave net() {
        return net;
    }

    private static float eases(float is, boolean on, float dt) {
        return Math.clamp(is + (on ? dt : -dt) * 3.5f, 0, 1);
    }

    /** Takes a leg from where its foot stands to another place, seen from the camera, so far of the way. */
    private void leads(int k, float[] to, float much, double cx, double cy, double cz, float alpha, float bx, float by) {
        if (flesh != null && flesh.level(LEGS + k) > 2) {
            return;
        }
        much = much * much * (3 - 2 * much);
        double[] f = stride.foot(k, alpha);
        float x0 = (float) (f[0] - cx);
        float y0 = (float) (f[1] - cy);
        float z0 = (float) (f[2] - cz);
        Legs.Leg l = legs[k];
        rig.reach(l.upper(), l.lower(), new float[]{l.sx(), l.sy(), l.sz()}, x0 + (to[0] - x0) * much, y0 + (to[1] - y0) * much, z0 + (to[2] - z0) * much,
                l.bx() + (bx - l.bx()) * much, l.by() + (by - l.by()) * much, l.bz() * (1 - much));
    }

    @Override
    Rig pose(double cx, double cy, double cz, float alpha) {
        Affine b = stride.body(this, cx, cy, cz, alpha);
        double quick = far(vx, vy, vz);
        fallen(b, 6).move(0, (float) (Math.sin(t * 1.3) * 0.25 + Math.min(0.5, quick * 0.12) * Math.sin(t * 9)) - (shrinks > 0 ? 2.5f : 0) - curls * 5, 0);
        b.pitch(0.12f * feeling - 0.38f * rears).roll(0.03f * (float) Math.min(1, quick * 0.3) * (float) Math.sin(t * 6));
        rig.joint(ThroatBodies.HEAD).pitch(feeling * (0.2f + 0.12f * (float) Math.sin(t * 7)) + eating * (0.35f + 0.1f * (float) Math.sin(t * 5)) - 0.2f * rears * (1 - feeling) * (1 - eating));
        stride.reach(this, cx, cy, cz, alpha, curls);
        if (!dead && (feeling > 0 || rears > 0.02f)) {
            // Its front pair goes over whatever is there; or it holds them up.
            for (int k = 6; k < 8; k++) {
                float s = k == 6 ? 1 : -1;
                float beat = (float) Math.sin(taps * 8 + k * 1.6);
                float up = rears / Math.max(1e-3f, rears + feeling); // of the two, how much it is holding them up
                leads(k, rig.where(0, s * (4 + 3 * beat + (9 - 2 * beat) * up), 3 + 5 * Math.max(0, beat) + (21 + 6 * rears - 5 * Math.max(0, beat)) * up, 25 + 4 * (float) Math.cos(taps * 5 + k) * (1 - up) - up),
                        Math.max(feeling, Math.min(1, rears)), cx, cy, cz, alpha, s * 0.5f, 1);
            }
        }
        if (!dead && laying > 0) {
            // Its hind legs take turns: out of its spinnerets, and over whatever it winds in.
            for (int k = 0; k < 2; k++) {
                float s = k == 0 ? 1 : -1;
                float u = 0.5f - 0.5f * (float) Math.cos(taps * COMBS + k * Math.PI);
                float[] w = rig.where(0, s * (1.6f + 2.4f * u), 7 + 5 * u * (1 - u) * 2 + 2 * u, -11.5f - 4.5f * u);
                leads(k, w, laying, cx, cy, cz, alpha, s, 1.4f);
            }
        }
        return rig;
    }

    /** How quickly its hind legs go, in radians a second. */
    private static final float COMBS = 7;

    /** The silk it lays round something: a sheaf of threads, out of its spinnerets over its feet and round behind that, each a little further on than the last. */
    private void sheaf(Stage stage, double cx, double cy, double cz) {
        double mx = drawn[0] - cx;
        double my = drawn[1] - cy;
        double mz = drawn[2] - cz;
        float[] from = rig.where(0, 0, 7.6f, -10);
        double toward = Math.atan2(from[2] - mz, from[0] - mx);
        for (int i = 0; i < 8; i++) {
            double turn = taps * COMBS / 6.283 + i / 8.0;
            double u = turn - Math.floor(turn);
            int nr = (int) Math.floor(turn);
            int k = i % 2;
            Legs.Leg l = legs[k];
            float[] foot = rig.where(l.lower(), l.sx(), l.sy(), l.sz());
            float[] w = rig.where(0, (i % 3 - 1) * 0.5f, 7.6f, -10);
            double a = toward + (k == 0 ? 1 : -1) * (0.15 + 1.7 * u);
            double r = drawnWide + 0.06;
            double high = drawnTall * (0.12 + 0.72 * Sculpt.hash(nr, i, 7));
            double[] b = {mx + Math.cos(a) * r, my + high + 0.12 * Math.sin(u * 5 + i), mz + Math.sin(a) * r};
            if (drawnLaid > 0) {
                // Over them and under them in turn, somewhere between their ankles and their shoulders.
                double lx = Math.cos(drawnAlong);
                double lz = Math.sin(drawnAlong);
                double near = Math.signum((from[0] - mx) * -lz + (from[2] - mz) * lx);
                double at = 1.3 * (Sculpt.hash(nr, i, 7) - 0.45);
                double over = (k == 0 ? 1 : -1) * (0.2 + 2.2 * u);
                double off = near * Math.cos(over) * r;
                b[0] += (mx + lx * at - lz * off - b[0]) * drawnLaid;
                b[1] += (my + Quarry.LIES + Math.sin(over) * r - b[1]) * drawnLaid;
                b[2] += (mz + lz * at + lx * off - b[2]) * drawnLaid;
            }
            double slack = 0.22 * (1 - u);
            double[] by = {foot[0] * 0.75 + (w[0] + b[0]) * 0.125, foot[1] * 0.75 + (w[1] + b[1]) * 0.125 - slack, foot[2] * 0.75 + (w[2] + b[2]) * 0.125};
            Nets.cord(stage, new double[]{w[0], w[1], w[2]}, by, b, 0.032f, 6);
        }
    }

    @Override
    void show(Stage stage, double cx, double cy, double cz, float alpha, boolean shines) {
        double eye = cy;
        float blown = (float) pit.breathed();
        if (net != null && (on == On.NET || on == On.LINE)) { // it goes up and down with its net
            cy -= Wind.belly((float) x, (float) y, (float) z, blown, (float) Math.sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy) + (z - cz) * (z - cz)));
        }
        super.show(stage, cx, cy, cz, alpha, shines);
        if (net == null) {
            return;
        }
        if (!dead && (draw > 0 || on == On.LINE && line != null && !pit.nets.there(net, line.strand))) {
            pose(cx, cy, cz, alpha);
            float[] w = rig.where(0, 0, 8, -11);
            double tx = draw > 0 ? drawn[0] : line.strand.ax();
            double ty = draw > 0 ? drawn[1] : line.strand.ay();
            double tz = draw > 0 ? drawn[2] : line.strand.az();
            if (draw > 0 && drawnWide > 0) {
                sheaf(stage, cx, cy, cz);
            } else {
                // It hangs through a little until it is pulled tight.
                double long_ = far(tx - cx - w[0], ty - cy - w[1], tz - cz - w[2]);
                Nets.cord(stage, new double[]{w[0], w[1], w[2]}, new double[]{(tx - cx + w[0]) / 2, (ty - cy + w[1]) / 2 - 0.12 * long_, (tz - cz + w[2]) / 2}, new double[]{tx - cx, ty - cy, tz - cz}, 0.05f, 8);
            }
        }
        int n = 0;
        for (int i = 0; n < wraps && i < 60; i++) {
            Weave.Strand s = net.all()[(int) (home.dice(10 + i) * net.all().length)];
            if (!s.spoke() || s.n() < 0 || s.n() > 9) {
                continue;
            }
            n++;
            float size = 0.8f + 1.2f * (float) home.dice(80 + i);
            float px = (float) ((s.ax() + s.bx()) / 2 - cx);
            float py = (float) ((s.ay() + s.by()) / 2 - 11 * ThroatBodies.BIG * size - eye);
            float pz = (float) ((s.az() + s.bz()) / 2 - cz);
            py += Wind.belly(s.ax(), s.ay(), s.az(), blown, (float) Math.sqrt(px * px + py * py + pz * pz));
            float d2 = px * px + py * py + pz * pz;
            if (d2 < 90 * 90 && pit.nets.there(net, s)) {
                Affine[] a = {new Affine().stand(px, py, pz, i * 2.3f + (float) Math.sin(t * 0.8 + i) * 0.2f, ThroatBodies.BIG * size)};
                stage.add(BUNDLE, BUNDLE.colours(), Stage.lod((float) Math.sqrt(d2)), a, open, px, py, pz, 1.6f);
            }
        }
    }

    private static final Attack BITE = new Attack("bite", Cut.Way.POINT, false, ThroatBodies.HEAD, 0.55f, true, 3, Attack.Stopped.TURNED, false, "You came too near to it, and it bit.");
    private static final Attack VENOM = new Attack("venom", Cut.Way.POINT, false, ThroatBodies.HEAD, 1.1f, true, 0, Attack.Stopped.TURNED, false, "It wound you in, and bit, and went to wait.");
    private static final Attack DRINKS = new Attack("drinks", Cut.Way.POINT, false, ThroatBodies.HEAD, 0.8f, true, 0, Attack.Stopped.TURNED, false, "You hung in its net, and it was hungry.");

    @Override
    public List<Attack> attacks() {
        return List.of(BITE, VENOM, DRINKS);
    }

    @Override
    public boolean knows(Quarry q) {
        return whom == q || what == q || net == null && at == q;
    }

    @Override
    public void dies(Quarry by) {
        boolean stays = on == On.NET || on == On.LINE;
        super.dies(by);
        if (stays) {
            wings = true; // it stays where it hung on
            falls = false;
        }
    }

    @Override
    boolean drifts(float dt) {
        return !dead && on != On.GROUND || dead && (on == On.NET || on == On.LINE) || super.drifts(dt);
    }
}
