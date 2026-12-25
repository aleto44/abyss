package com.example.abyss.art;

import com.example.abyss.life.Affine;
import com.example.abyss.life.Cut;
import com.example.abyss.life.Relics;
import com.example.abyss.life.Stage;
import com.example.abyss.life.Things;
import com.example.abyss.life.Weapon;
import com.example.abyss.light.Lights;
import com.example.abyss.sound.Sound;

import java.util.HashSet;
import java.util.Set;

/** The Small Moon on its chain: it hangs from the hand, circles whoever swings it, and shoots off and comes back. It is there for as long as somebody holds the other end. */
public final class Moon implements Going {

    /** Seconds until it circles as fast as it can. */
    public static final float FULL = 2;
    private static final double HANGS = 0.62;
    /** How far under the hand it stays at the least while it only hangs. */
    private static final double LOWER = 0.36;
    /** How near their middle it gets at the most. */
    private static final double BODY = 0.5;
    /** How big it is, from its middle. */
    public static final double SIZE = 0.24;

    private enum State {HANGS, CIRCLES, FLIES, RETURNS}

    private final Field field;
    private final User by;
    private State state = State.HANGS;
    private double x;
    private double y;
    private double z;
    private double wasX;
    private double wasY;
    private double wasZ;
    private double vx;
    private double vy;
    private double vz;
    private double angle;
    private float charge;
    private double out;
    private boolean held = true;
    private double t;
    private final Set<Object> met = new HashSet<>();
    private double forgets;
    private double hummed;

    public Moon(Field field, User by) {
        this.field = field;
        this.by = by;
        double[] h = by.hand();
        x = h[0];
        y = h[1] - HANGS;
        z = h[2];
    }

    /** Whoever held it holds it no more. */
    public void letGo() {
        held = false;
    }

    private static final double FALLS = 6;

    /** How fast it circles, 0 to 1; 0 while it doesn't. */
    public float charge() {
        return state == State.CIRCLES ? charge : 0;
    }

    /** Which way from them it is, as it goes round. */
    public double angle() {
        return angle;
    }

    /** How fast it goes round, radians a second: to the left, which is below 0. */
    public double fast() {
        return state == State.CIRCLES ? -(4.5 + 11.5 * charge) : 0;
    }

    /** Whether the chain has come tight since this was asked last. */
    public boolean snapped() {
        boolean is = snapped;
        snapped = false;
        return is;
    }

    private boolean snapped;

    /** Whether it is almost back in the hand. */
    public boolean comes() {
        double[] h = by.hand();
        return state == State.RETURNS && Math.hypot(Math.hypot(x - h[0], y - h[1]), z - h[2]) < 4;
    }

    public boolean away() {
        return state == State.FLIES || state == State.RETURNS;
    }

    /** It circles, faster and faster for as long as this is called. */
    public void circles(float dt) {
        if (away()) {
            return;
        }
        if (state != State.CIRCLES) {
            state = State.CIRCLES;
            angle = Math.atan2(z - by.z(), x - by.x());
            charge = 0.05f;
            met.clear();
        }
        charge = Math.min(1, charge + dt / FULL);
    }

    /** One round, as fast as the arm can give at once. */
    public void once() {
        if (!away()) {
            circles(0);
            charge = Math.max(charge, 0.22f);
            out = 0.55;
        }
    }

    /** Off it goes, that way. */
    public void shoots(float[] ray) {
        if (state != State.CIRCLES) {
            return;
        }
        state = State.FLIES;
        met.clear();
        out = 0;
        double[] v = Aim.at(field, by, x, y, z, ray, 15 + 25 * charge, FALLS, 4 + 12 * charge);
        vx = v[0];
        vy = v[1];
        vz = v[2];
        field.heard(Sound.SWISH, x, y, z, 0.6f + 0.4f * charge, 0.7f);
    }

    @Override
    public boolean tick(float dt) {
        if (!held || !by.there()) {
            return false;
        }
        t += dt;
        wasX = x;
        wasY = y;
        wasZ = z;
        switch (state) {
            case HANGS -> hangs(dt);
            case CIRCLES -> circling(dt);
            case FLIES -> flies(dt);
            case RETURNS -> returns(dt);
        }
        return true;
    }

    @Override
    public void moved() {
        double[] h = by.hand();
        state = State.HANGS;
        x = wasX = h[0];
        y = wasY = h[1] - HANGS;
        z = wasZ = h[2];
        vx = vy = vz = 0;
    }

    private void hangs(float dt) {
        double[] h = by.hand();
        vy -= 15 * dt;
        double k = Math.exp(-1.6 * dt);
        vx *= k;
        vy *= k;
        vz *= k;
        double nx = x + vx * dt - h[0];
        double ny = y + vy * dt - h[1];
        double nz = z + vz * dt - h[2];
        double d = Math.max(1e-3, Math.sqrt(nx * nx + ny * ny + nz * nz));
        if (d > HANGS) {
            nx *= HANGS / d;
            ny *= HANGS / d;
            nz *= HANGS / d;
        }
        ny = Math.min(ny, -LOWER); // it is heavy: a jump or a step swings it, and never up into their face
        // Nor through them: it stays outside their body.
        double bx = h[0] + nx - by.x();
        double bz = h[2] + nz - by.z();
        double b = Math.hypot(bx, bz);
        if (b < BODY) {
            nx += b < 0.05 ? h[0] - by.x() : bx * (BODY / b - 1);
            nz += b < 0.05 ? h[2] - by.z() : bz * (BODY / b - 1);
        }
        double tx = h[0] + nx;
        double ty = Math.max(h[1] + ny, by.y() + SIZE);
        double tz = h[2] + nz;
        vx = Math.clamp((tx - x) / dt, -9, 9);
        vy = Math.clamp((ty - y) / dt, -9, 9);
        vz = Math.clamp((tz - z) / dt, -9, 9);
        x = tx;
        y = ty;
        z = tz;
    }

    private void circling(float dt) {
        double fast = 4.5 + 11.5 * charge;
        double r = 0.95 + 1.15 * charge;
        double high = by.y() + by.eyes() * 0.86 + 0.25 * charge;
        int steps = Math.max(1, (int) Math.ceil(fast * dt / 0.2));
        if ((forgets -= dt) < 0) {
            forgets = Math.PI / fast; // once each time it comes round
            met.clear();
        }
        if (t - hummed > 2 * Math.PI / fast) {
            hummed = t;
            field.heard(Sound.SWISH, by.x(), high, by.z(), 0.35f + 0.4f * charge, 0.55f + 0.5f * charge);
        }
        for (int i = 0; i < steps; i++) {
            angle -= fast * dt / steps;
            double tx = by.x() + Math.cos(angle) * r;
            double tz = by.z() + Math.sin(angle) * r;
            double ty = high + 0.16 * Math.sin(angle * 1 + t * 0.6) * (1 - charge * 0.5);
            // It swings up from where it hung before it is all the way out.
            double q = Math.min(1, 0.25 + charge * 6);
            tx = x + (tx - x) * q;
            ty = y + (ty - y) * q;
            tz = z + (tz - z) * q;
            double dx = tx - x;
            double dy = ty - y;
            double dz = tz - z;
            double d = Math.max(1e-4, Math.sqrt(dx * dx + dy * dy + dz * dz));
            float[] ray = {(float) (dx / d), (float) (dy / d), (float) (dz / d)};
            if (hits(ray, d + SIZE, 0.45f + 1.0f * charge, charge > 0.3f, 3 + 7 * charge)) {
                charge *= 0.75f;
            }
            if (field.free(x, y, z, ray, d + SIZE) < d + SIZE - 0.02) {
                // A tunnel's wall gives way to it, or throws it back.
                int broken = charge > 0.35f ? field.breaks(by, tx, ty, tz, 0.35 + 0.55 * charge, new float[]{ray[0], ray[2]}) : 0;
                field.heard(Sound.ROCK_HIT, x, y, z, 0.5f + 0.5f * charge, 0.8f);
                charge = Math.max(0.05f, charge - (broken > 0 ? 0.28f : 0.2f));
                if (broken == 0) {
                    angle += fast * dt / steps * 2;
                    return;
                }
            }
            x = tx;
            y = ty;
            z = tz;
        }
        if (out > 0 && (out -= dt) <= 0) {
            rests();
        }
    }

    private void rests() {
        state = State.HANGS;
        charge = 0;
        vx = vy = vz = 0;
    }

    /** It is wide: whoever its edge meets is hit as well. */
    private boolean hits(float[] ray, double far, float more, boolean heavy, double throws_) {
        float[] side = {-ray[2], 0, ray[0]};
        for (int i = 0; i < 5; i++) {
            double ox = (i == 1 ? SIZE : i == 2 ? -SIZE : 0) * side[0];
            double oz = (i == 1 ? SIZE : i == 2 ? -SIZE : 0) * side[2];
            double oy = i == 3 ? SIZE : i == 4 ? -SIZE : 0;
            Field.Met s = i > 0 ? null : field.steel(x, y, z, ray, far, 0.2);
            if (s != null && s.who().self() != by.self() && !met.contains(s.who().self())) {
                met.add(s.who().self());
                field.parried(by, s, ray, true);
                field.heard(Sound.HELMET_RING, x, y, z, 1, 0.8f);
                s.who().flings(ray[0] * throws_ * 0.5, 0.5, ray[2] * throws_ * 0.5, 0.4);
                return true;
            }
            Field.Met on = field.touch(x + ox, y + oy, z + oz, ray, far, not());
            if (on != null) {
                met.add(on.who().self());
                Cut c = field.lands(by, new Field.Blow(Weapon.SMALL_MOON, heavy, false, 1, more, true), on, x + ox, y + oy, z + oz, ray, ray);
                double k = c != null && c.stopped ? 0.2 : 1;
                on.who().flings(ray[0] * throws_ * k, (1.5 + throws_ * 0.22) * k, ray[2] * throws_ * k, heavy ? 1.2 : 0);
                return true;
            }
        }
        return false;
    }

    private Set<Object> not() {
        Set<Object> s = new HashSet<>(met);
        s.add(by.self());
        return s;
    }

    private void flies(float dt) {
        out += dt;
        vy -= FALLS * dt;
        double v = Math.sqrt(vx * vx + vy * vy + vz * vz);
        double go = v * dt;
        float[] ray = {(float) (vx / v), (float) (vy / v), (float) (vz / v)};
        if (hits(ray, go + SIZE, 0.6f + 1.9f * charge, true, 6 + 13 * charge)) {
            vx *= 0.75;
            vy *= 0.75;
            vz *= 0.75;
        }
        double free = field.free(x, y, z, ray, go + SIZE);
        if (free < go + SIZE) {
            x += ray[0] * Math.max(0, free - SIZE);
            y += ray[1] * Math.max(0, free - SIZE);
            z += ray[2] * Math.max(0, free - SIZE);
            double hard = Math.min(1, v / 40);
            field.breaks(by, x + ray[0] * 0.4, y + ray[1] * 0.4, z + ray[2] * 0.4, 0.4 + 1.5 * hard, new float[]{ray[0], ray[2]});
            field.heard(Sound.ROCK_HIT, x, y, z, 1, 0.6f);
            field.startles(x, y, z, 12 + 22 * hard);
            state = State.RETURNS;
            snapped = true;
            return;
        }
        x += ray[0] * go;
        y += ray[1] * go;
        z += ray[2] * go;
        double[] h = by.hand();
        double d = Math.sqrt((x - h[0]) * (x - h[0]) + (y - h[1]) * (y - h[1]) + (z - h[2]) * (z - h[2]));
        if (d > 5 + 10 * charge || v < 7) {
            state = State.RETURNS;
            snapped = true;
            by.pushed(ray[0] * 2.2 * charge, 0, ray[2] * 2.2 * charge); // the chain comes tight
            field.heard(Sound.CHISEL, h[0], h[1], h[2], 0.35f, 0.7f);
        }
    }

    private void returns(float dt) {
        double[] h = by.hand();
        double dx = h[0] - x;
        double dy = h[1] - 0.3 - y;
        double dz = h[2] - z;
        double d = Math.max(1e-3, Math.sqrt(dx * dx + dy * dy + dz * dz));
        double v = Math.min(24, 9 + d * 4);
        double q = Math.min(1, dt * 9);
        vx += (dx / d * v - vx) * q;
        vy += (dy / d * v - vy) * q;
        vz += (dz / d * v - vz) * q;
        x += vx * dt;
        y += vy * dt;
        z += vz * dt;
        if (d < 0.75) {
            rests();
        }
    }

    private final Affine[] at = {new Affine()};
    private static final Dots TRAIL = new Dots(0xcfd6f2, 0.7f);

    @Override
    public void show(Stage stage, double cx, double cy, double cz, double time) {
        double[] h = by.hand();
        Things.Thing moon = Relics.part(Relics.Part.MOON);
        Things.Thing link = Relics.part(Relics.Part.MOON_LINK);
        double dx = x - h[0];
        double dy = y - h[1];
        double dz = z - h[2];
        double d = Math.max(0.05, Math.sqrt(dx * dx + dy * dy + dz * dz));
        double every = Math.max(0.085, d / 46);
        double sag = away() ? 0.12 * d * (state == State.RETURNS ? 1.2 : 0.35) : 0;
        int many = (int) ((d - SIZE) / every);
        float yaw = (float) Math.atan2(dz, dx);
        float pitch = (float) -Math.atan2(dy, Math.hypot(dx, dz));
        for (int i = 0; i <= many; i++) {
            double k = i * every / d;
            float lx = (float) (h[0] + dx * k - cx);
            float ly = (float) (h[1] + dy * k - sag * 4 * k * (1 - k) - cy);
            float lz = (float) (h[2] + dz * k - cz);
            com.example.abyss.life.Shots.lie(at[0], link, lx, ly, lz, yaw, pitch, false);
            if (i % 2 == 1) {
                at[0].roll((float) Math.PI / 2);
            }
            stage.add(link.figure(), link.figure().colours(), 0, at, 1, lx, ly, lz, 0.2f);
        }
        float mx = (float) (x - cx);
        float my = (float) (y - cy);
        float mz = (float) (z - cz);
        com.example.abyss.life.Shots.lie(at[0], moon, mx, my, mz, yaw + (float) t * 0.7f, 0, false);
        stage.add(moon.figure(), moon.figure().colours(), 0, at, 1, mx, my, mz, 0.5f);
        if (state == State.CIRCLES && charge > 0.15f) {
            // A little light is left behind it in the air.
            TRAIL.begin(stage);
            double r = Math.hypot(x - by.x(), z - by.z());
            for (int i = 1; i < 14; i++) {
                double a = angle + i * 0.05 + 0.1;
                TRAIL.dot(by.x() + Math.cos(a) * r - cx, my + 0.03 * Math.sin(i * 5), by.z() + Math.sin(a) * r - cz, 0.03f * charge * (1 - i / 14f));
            }
            TRAIL.end();
        }
    }

    @Override
    public void lights(Lights to) {
        to.moving(x, y, z, 0.62f, 0.68f, 0.9f, 5 + 3 * charge, this);
    }
}
