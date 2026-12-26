package com.example.abyss.art;

import com.example.abyss.entity.Body;
import com.example.abyss.item.Item;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Relics;
import com.example.abyss.life.Shots;
import com.example.abyss.life.Stage;
import com.example.abyss.life.Things;
import com.example.abyss.life.Water;
import com.example.abyss.life.Weapon;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.World;
import com.example.abyss.world.voxel.VoxelType;

import java.util.List;
import java.util.Set;

/**
 * A grapnel on its rope, from when somebody begins to swing it until it holds or is back in their hand. It goes round beside them on a short length, faster and faster, and
 * lets go on its way up; it bangs off faces, lies where it comes down, and is dragged along by whoever hauls on the rope, until its claws find an edge to go over. What it holds
 * in decides whether it holds: earth and leaves tear, wood never lets go, and on bare rock it may only seem to, which a pull shows.
 */
public final class Grapnel implements Going {

    /** Seconds until it goes round as fast as it can. */
    private static final float FULL = 1.3f;
    private static final double FALLS = 9.8;
    /** Half as wide as what of it bumps into things. */
    private static final double SIZE = 0.07;
    /** How much of the bare rock there is it only seems to hold in. */
    private static final double POOR = 0.3;
    /** Seconds of pulling after which a poor hold has let go, and a good one can be trusted. */
    private static final double SLIPS = 0.4;
    private static final double PROVES = 0.6;

    /** How fast rope comes in over both hands, and how much quicker while there is nothing at the other end of it but slack. */
    private static final double HAULS = 5.8;
    private static final double SLACK = 1.35;
    /** So much further along than it is long, and it is tight; and so much, and nobody hauls any more of it in. */
    private static final double TIGHT = 0.03, GIVES = 0.22;
    /** Seconds until rope nobody holds any more hangs there quietly, and until what they hauled in is on their arm again. */
    private static final double SETTLES = 1.5, GATHERS = 0.8;

    private enum State {TWIRLS, LETS, FLIES, LIES, HOLDS, SETTLES, GATHERS}

    /** Where it holds: the claws, the column of blocks its rope hangs down in, and how sure that is. */
    public record Hold(double x, double y, double z, double downX, double downZ, boolean firm) {
    }

    private final Field field;
    private final User by;
    private final Item item;
    /** How much rope there is on it. */
    private final double length;
    private State state = State.TWIRLS;
    private double x;
    private double y;
    private double z;
    private double vx;
    private double vy;
    private double vz;
    private double angle = -Math.PI / 2;
    private float charge;
    private double t;
    /** Seconds in the state it is in. */
    private double since;
    private double clanked = -1;
    private double scraped;
    private double stuck;
    private Rope rope;
    /** How much rope they have hauled in, that lies in coils at their feet, and where that is; and how much of it there was when they began to take it up. */
    private double piled;
    private double[] pile;
    private double had;
    private double strain;
    private boolean pulls;
    private boolean comes;
    private boolean threw;
    private boolean slipped;
    private boolean gone;
    private boolean lost;
    private double reels;
    private Hold hold;
    /** Which way its ring points, along the rope. */
    private float yaw;
    private float pitch = (float) -Math.PI / 2;

    /** Somebody takes hold of it a little way up the rope, and it begins to go round. */
    public Grapnel(Field field, User by, Item item, double length) {
        this.field = field;
        this.by = by;
        this.item = item;
        this.length = length;
        double[] h = by.hand();
        x = h[0];
        y = h[1] - 0.35;
        z = h[2];
        yaw = (float) by.yaw();
    }

    /** One that was shaken off what it held in: it comes down, and back to whoever shook it. */
    public static Grapnel loose(Field field, User by, Item item, double length, double x, double y, double z, double vx, double vz) {
        Grapnel g = new Grapnel(field, by, item, length);
        g.goes(State.LIES);
        g.x = x;
        g.y = y + 0.1;
        g.z = z;
        g.vx = vx;
        g.vy = 1.6;
        g.vz = vz;
        g.comes = true;
        g.strings();
        return g;
    }

    private void goes(State s) {
        state = s;
        since = 0;
    }

    // ------------------------------------------------------------------ what whoever has it says and asks

    /** They let go: it leaves the next time it is on its way up. */
    public void lets() {
        if (state == State.TWIRLS) {
            goes(State.LETS);
        }
    }

    /** The button is held: they haul on the rope. */
    public void pulls(boolean is) {
        pulls = is;
    }

    /** They let go of the rope: it lies where it is; one that hasn't left the hand is only not swung any more. */
    public void letGo() {
        lost = true;
    }

    /** It is somebody else's business from now on: it hangs there. What was in their hand falls, and comes to rest. */
    public void done() {
        had = piled;
        goes(State.SETTLES);
    }

    /** Whether nobody has to do with it any more: there is only still rope to be seen that comes to rest. */
    private boolean over() {
        return gone || state == State.SETTLES || state == State.GATHERS;
    }

    /** Whether its rope still falls into place there. */
    public boolean settles(double x, double z) {
        return state == State.SETTLES && since < SETTLES && !gone && Math.abs(hold.downX - x) + Math.abs(hold.downZ - z) < 0.01;
    }

    /** Whether it is back in the hand. */
    public boolean home() {
        return gone || state == State.GATHERS;
    }

    private void strings() {
        double[] h = by.hand();
        rope = new Rope(x, y, z, h[0], h[1], h[2]);
    }

    /** Whether it is still in the hand, and goes round. */
    public boolean twirls() {
        return state == State.TWIRLS || state == State.LETS;
    }

    /** How fast it goes round, 0 to 1. */
    public float charge() {
        return twirls() ? charge : 0;
    }

    /** Where it is on its way round, radians: 0 is straight ahead of them, and a quarter on from there is up. */
    public double angle() {
        return angle;
    }

    /** Whether it has left the hand since this was asked last. */
    public boolean threw() {
        boolean is = threw;
        threw = false;
        return is;
    }

    /** Whether a hold has given way since this was asked last. */
    public boolean slipped() {
        boolean is = slipped;
        slipped = false;
        return is;
    }

    public boolean flies() {
        return state == State.FLIES;
    }

    /** How fast rope comes in, in blocks a second. Below 0 for a rope that is pulled and gives nothing. */
    public double reels() {
        return reels;
    }

    /** Where it holds, once they have pulled at it for long enough to know, or have stopped pulling; else null. */
    public Hold holds() {
        return state == State.HOLDS && (proven() || !pulls && since > 0.35) ? hold : null;
    }

    /** Whether it took a good pull. */
    public boolean proven() {
        return hold != null && hold.firm && strain > PROVES;
    }

    /** Which way the rope goes from the hand, one long. */
    public double[] way() {
        return rope == null ? new double[]{0, 1, 0} : rope.way(false);
    }

    // ------------------------------------------------------------------ time

    @Override
    public boolean tick(float dt) {
        t += dt;
        since += dt;
        reels = 0;
        if (gone) {
            return false;
        }
        if (!over() && (lost || !by.there())) {
            ends();
            return false;
        }
        boolean on = switch (state) {
            case TWIRLS, LETS -> round(dt);
            case FLIES -> flying(dt);
            case LIES -> lying(dt);
            case HOLDS -> holding(dt);
            case SETTLES -> {
                piled = Math.max(0, had * (1 - since / 0.9));
                yield since < SETTLES;
            }
            case GATHERS -> {
                piled = Math.max(0, had * (1 - since / GATHERS));
                yield since < GATHERS;
            }
        };
        if (rope != null && on && state != State.GATHERS) {
            rope.tick(field.world(), dt, ring(), state == State.SETTLES ? null : by.hand());
        }
        if (state != State.SETTLES && state != State.GATHERS) {
            points(dt);
            takesUp(dt);
        }
        return on;
    }

    @Override
    public void moved() {
        if (!twirls() && !over()) {
            comes = true;
            double[] h = by.hand();
            x = h[0];
            y = h[1];
            z = h[2];
            strings();
            piled = 0;
            goes(State.LIES);
        }
    }

    @Override
    public void ends() {
        if (!twirls() && !over()) {
            field.drop(item, x, y, z, 0, 0.3, 0);
        }
    }

    @Override
    public List<Item> out() {
        return twirls() || over() ? List.of() : List.of(item);
    }

    // ------------------------------------------------------------------ round and round

    private boolean round(float dt) {
        boolean lets = state == State.LETS;
        if (!lets) {
            charge = Math.min(1, charge + dt / FULL);
        }
        double was = angle;
        angle += (6.5 + 7.5 * charge) * (lets ? 1.6 : 1) * dt;
        double a = Math.IEEEremainder(angle, 2 * Math.PI);
        double c = Math.cos(by.yaw());
        double s = Math.sin(by.yaw());
        double[] h = by.hand();
        // Beside the hand, not through the arm.
        double cx = h[0] - s * 0.14;
        double cz = h[2] + c * 0.14;
        double r = (0.36 + 0.36 * charge) * Math.min(1, 0.7 + t);
        float[] out = {(float) (Math.cos(a) * c), (float) Math.sin(a), (float) (Math.cos(a) * s)};
        double free = field.free(cx, h[1], cz, out, r + SIZE);
        if (free < r + SIZE - 0.02) {
            r = Math.max(0.1, free - SIZE);
            if (t - clanked > 0.35) {
                clanks(3); // there is no room for it here
                charge *= 0.7f;
            }
        }
        x = cx + out[0] * r;
        y = Math.max(h[1] + out[1] * r, by.y() + 0.12);
        z = cz + out[2] * r;
        if (Math.floor((angle + Math.PI / 2) / (2 * Math.PI)) > Math.floor((was + Math.PI / 2) / (2 * Math.PI))) {
            field.heard(Sound.SWISH, x, y, z, 0.25f + 0.4f * charge, 0.9f + 0.5f * charge);
        }
        if (lets && (a > -1.25 && a < 0.2 || since > 0.7)) {
            leaves();
        }
        return true;
    }

    private void leaves() {
        float[] f = by.looks();
        double v = 7.5 + 10.5 * charge;
        vx = f[0] * v;
        vy = f[1] * v + 0.8;
        vz = f[2] * v;
        threw = true;
        strings();
        goes(State.FLIES);
        field.heard(Sound.SWISH, x, y, z, 0.8f, 0.8f);
        field.heard(Sound.ROPE_RUNS, x, y, z, 0.7f, 1.25f);
    }

    // ------------------------------------------------------------------ in the air

    private boolean flying(float dt) {
        vy -= FALLS * dt;
        double v = Math.max(1e-3, Math.sqrt(vx * vx + vy * vy + vz * vz));
        float[] ray = {(float) (vx / v), (float) (vy / v), (float) (vz / v)};
        Field.Met on = field.touch(x, y, z, ray, v * dt, Set.of(by.self()));
        if (on != null) {
            field.lands(by, new Field.Blow(Weapon.LUMP, false, false, 0.8f, 1, true), on, x, y, z, ray, ray);
            vx *= -0.15;
            vz *= -0.15;
        }
        steps(dt, true);
        runs(dt);
        if (since > 8) {
            goes(State.LIES);
        }
        return true;
    }

    /** Moves it on as it flies or falls, a little at a time, and off whatever it meets. */
    private void steps(float dt, boolean bounces) {
        double far = Math.sqrt(vx * vx + vy * vy + vz * vz) * dt;
        int n = Math.max(1, (int) Math.ceil(far / 0.1));
        double q = dt / n;
        for (int i = 0; i < n; i++) {
            if (blocked(x + vx * q, y, z)) {
                hits(Math.abs(vx));
                vx *= -0.26;
                vz *= 0.8;
            } else {
                x += vx * q;
            }
            if (blocked(x, y, z + vz * q)) {
                hits(Math.abs(vz));
                vz *= -0.26;
                vx *= 0.8;
            } else {
                z += vz * q;
            }
            if (!blocked(x, y + vy * q, z)) {
                y += vy * q;
                continue;
            }
            hits(Math.abs(vy));
            boolean down = vy < 0;
            vy *= -0.24;
            vx *= 0.55;
            vz *= 0.55;
            if (down && (vy < 0.7 || !bounces)) {
                vx = vy = vz = 0;
                if (state != State.LIES) {
                    goes(State.LIES);
                }
                return;
            }
        }
    }

    /** Rope runs out of the hand after it as far as there is any, and then holds it: at the end of it, it goes no further out. */
    private void runs(double dt) {
        double tight = rope.tight();
        if (tight > 0.01 && rope.length() < length) {
            // It goes out a little quicker than the iron does, and so in a bow.
            double more = Math.min(length - rope.length(), tight + (state == State.FLIES ? 0.35 * dt * Math.hypot(vx, vz) : 0));
            rope.length(rope.length() + more);
            piled = Math.max(0, piled - more);
            return;
        }
        if (tight > TIGHT) {
            double[] w = rope.way(true);
            double out = -(vx * w[0] + vy * w[1] + vz * w[2]);
            if (out > 3) {
                double[] h = by.hand();
                field.heard(Sound.BOW_LOOSE, h[0], h[1], h[2], 0.4f, 0.6f);
            }
            draws(w, Math.min(2.5, (tight - TIGHT) * 8));
        }
    }

    /** The rope lets it go no further that way, and has it come at least so fast. */
    private void draws(double[] w, double speed) {
        double in = vx * w[0] + vy * w[1] + vz * w[2];
        if (in < speed) {
            vx += w[0] * (speed - in);
            vy += w[1] * (speed - in);
            vz += w[2] * (speed - in);
        }
    }

    private void hits(double hard) {
        if (hard > 1.2) {
            clanks(hard);
        }
    }

    private void clanks(double hard) {
        if (t - clanked < 0.08) {
            return;
        }
        clanked = t;
        float loud = (float) Math.min(1, 0.2 + hard * 0.07);
        field.heard(Sound.CLANK, x, y, z, loud, 1.25f);
        field.heard(Sound.CHISEL, x, y, z, 0.7f * loud, 0.75f);
        VoxelType of = near();
        if (of != null) {
            field.powers().dusts(x, y, z, of, 2 + (int) Math.min(5, hard / 3), 0.9f);
        }
    }

    /** What it is up against, or null. */
    private VoxelType near() {
        for (int k = 0; k < 6; k++) {
            double s = k % 2 == 0 ? -0.2 : 0.2;
            int id = cube(field.world(), x + (k / 2 == 1 ? s : 0), y + (k / 2 == 0 ? s : 0), z + (k / 2 == 2 ? s : 0));
            if (id != World.UNLOADED && VoxelType.isSolid(id)) {
                return VoxelType.byId(id);
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ dragged along

    private boolean lying(float dt) {
        double[] h = by.hand();
        double dy = h[1] - y;
        double away = Math.sqrt((h[0] - x) * (h[0] - x) + dy * dy + (h[2] - z) * (h[2] - z));
        boolean lies = blocked(x, y - 0.06, z);
        boolean hauled = pulls || comes && (lies || since > 1.2 || y < by.y() + 0.3);
        double tight = rope.tight();
        if (hauled && away < 0.62) {
            field.heard(Sound.CLANK, x, y, z, 0.3f, 1.3f);
            if (!by.gets(item)) {
                field.drop(item, x, y, z, 0, 0.5, 0);
            }
            had = piled;
            goes(State.GATHERS);
            return true;
        }
        if (hauled) {
            // One hand after the other: it comes in tugs, and what is slack before what is at the end of it.
            double tug = 0.35 + 0.65 * Math.abs(Math.sin(t * 4.6));
            reels = -1;
            if (tight < GIVES) {
                hauls(HAULS * tug * (tight < TIGHT ? SLACK : 1) * dt, dt);
            }
        } else if (tight > TIGHT && rope.length() < length) {
            runs(dt); // they walk off, and it runs out behind them
            tight = 0;
        }
        double[] w = rope.way(true);
        double level = Math.max(1e-3, Math.hypot(w[0], w[2]));
        if (!lies || tight > TIGHT && w[1] > 0.8 * level) {
            // Nothing is under it, or it is drawn up from what is: it weighs what it weighs, and the rope has it if it is tight.
            vy -= FALLS * dt;
            if (tight > TIGHT) {
                draws(w, Math.min(HAULS, (tight - TIGHT) * 14));
            }
            double slows = Math.exp(-dt * 0.7);
            vx *= slows;
            vz *= slows;
            boolean was = tight > TIGHT;
            steps(dt, was);
            jams(was && Math.abs(vx) + Math.abs(vy) + Math.abs(vz) < 0.4, w, dt);
            return true;
        }
        vx = vy = vz = 0;
        if (tight <= TIGHT) {
            return true;
        }
        double go = Math.min(tight - TIGHT * 0.5, HAULS * 1.3 * dt);
        double ux = w[0] / level;
        double uz = w[2] / level;
        double nx = x + ux * go;
        double nz = z + uz * go;
        boolean moved = true;
        if (!blocked(nx, y, nz)) {
            if (blocked(nx, y - 0.3, nz)) {
                x = nx;
                z = nz;
                for (int k = 0; k < 6 && !blocked(x, y - 0.05, z); k++) {
                    y -= 0.05; // down over a bump
                }
                scrapes(go);
            } else if (!pulls || !bites(ux, uz, dy)) {
                // Over the edge, and down.
                x = nx;
                z = nz;
                vx = ux * 0.9;
                vz = uz * 0.9;
            }
        } else if (!blocked(nx, y + 0.3, nz)) {
            y += 0.27;
            x = nx;
            z = nz;
            scrapes(go);
        } else if (!pulls || !catches(ux, uz, dy)) {
            moved = !blocked(x, y + go, z) && w[1] > 0.1;
            if (moved) {
                y += go; // up along it, claw after claw
                scrapes(go);
            }
        }
        jams(!moved, w, dt);
        return true;
    }

    /** So much rope comes in through their hands, and down before their feet. */
    private void hauls(double much, double dt) {
        double was = rope.length();
        rope.length(Math.max(0.4, was - much));
        double in = was - rope.length();
        reels = in / dt;
        if (in > 0 && pile == null) {
            piles();
        }
        piled += in;
    }

    /** It is drawn at and doesn't come, round a corner or under something: they send a wave up the rope, and it hops back from there. */
    private void jams(boolean is, double[] w, double dt) {
        stuck = is ? stuck + dt : Math.max(0, stuck - dt);
        if (stuck < 1.6) {
            return;
        }
        stuck = 0;
        double a = chance() * 2 * Math.PI + t;
        vx = -w[0] * 1.6 + Math.cos(a) * 1.1;
        vy = 2.4;
        vz = -w[2] * 1.6 + Math.sin(a) * 1.1;
        rope.length(Math.min(length, rope.length() + 1));
        piled = Math.max(0, piled - 1);
        y += 0.05;
        steps((float) dt, true);
        clanks(3);
    }

    /** They go away from what lies there: they take it up with them. */
    private void takesUp(double dt) {
        if (pile == null) {
            return;
        }
        if (Math.hypot(by.x() - pile[0], by.z() - pile[2]) > 1.1 || Math.abs(by.y() - pile[1]) > 1.3) {
            piled -= (6 + piled * 3) * dt;
        }
        if (piled <= 0) {
            piled = 0;
            pile = null;
        }
    }

    /** Where what they haul in goes: on the ground before their feet, or nowhere, if there is none. */
    private void piles() {
        double c = Math.cos(by.yaw());
        double s = Math.sin(by.yaw());
        double px = by.x() + c * 0.42 + s * 0.12;
        double pz = by.z() + s * 0.42 - c * 0.12;
        for (double py = by.y() + 0.6; py > by.y() - 1.2; py -= 0.05) {
            if (Body.overlapsSolid(field.world(), px - 0.05, py - 0.05, pz - 0.05, px + 0.05, py, pz + 0.05)) {
                pile = new double[]{px, py, pz};
                return;
            }
        }
    }

    private void scrapes(double go) {
        if ((scraped += go) < 0.42) {
            return;
        }
        scraped = 0;
        field.heard(Sound.TOWN_SCRAPE, x, y, z, 0.7f, 1.5f);
        VoxelType of = near();
        if (of != null) {
            field.powers().dusts(x, y - 0.03, z, of, 2, 0.5f);
        }
    }

    /** It is at an edge, and the rope goes down over it: whether the claws hold there. */
    private boolean bites(double ux, double uz, double dy) {
        if (comes || dy > -1) {
            return false; // nothing draws them in
        }
        VoxelType of = null;
        for (double back = 0; back < 0.5 && of == null; back += 0.1) {
            int id = cube(field.world(), x - ux * back, y - SIZE - 0.08, z - uz * back);
            of = id != World.UNLOADED && VoxelType.isSolid(id) ? VoxelType.byId(id) : null;
        }
        double[] down = down(ux, uz, y);
        if (of == null || down == null) {
            return false;
        }
        if (!bears(of)) {
            // It only rakes a piece off.
            field.powers().dusts(x, y, z, of, 10, 1.1f);
            field.powers().rubble(x, y - 0.1, z, of, 3, 0.12);
            field.heard(Sound.DIG_EARTH, x, y, z, 0.7f, 1.3f);
            return false;
        }
        holds(new Hold(x, y, z, down[0], down[1], wood(of) || chance() > POOR), of);
        return true;
    }

    /** Something stands between it and them, no higher than it can hang over: nothing holds better. */
    private boolean catches(double ux, double uz, double dy) {
        if (comes) {
            return false;
        }
        double top = y;
        while (top < y + 1.3 && blocked(x + ux * 0.25, top, z + uz * 0.25)) {
            top += 0.05;
        }
        if (top >= y + 1.3 || dy > top - y - 1) {
            return false;
        }
        double[] down = down(ux, uz, top);
        int id = cube(field.world(), x + ux * 0.25, top - SIZE - 0.08, z + uz * 0.25);
        if (down == null || id == World.UNLOADED || !VoxelType.isSolid(id) || !bears(VoxelType.byId(id))) {
            return false;
        }
        holds(new Hold(x, top, z, down[0], down[1], true), VoxelType.byId(id));
        return true;
    }

    private void holds(Hold h, VoxelType of) {
        hold = h;
        x = h.x;
        y = h.y;
        z = h.z;
        strain = 0;
        goes(State.HOLDS);
        field.heard(wood(of) ? Sound.HIT_WOOD : Sound.PEG_DRIVEN, x, y, z, h.firm ? 0.9f : 0.5f, h.firm ? 0.8f : 1.35f); // a poor one rings thin
        field.powers().dusts(x, y, z, of, h.firm ? 4 : 8, 0.7f);
    }

    /** The middle of the nearest column of blocks a rope can hang down in from an edge, first the way it is pulled; or null. */
    private double[] down(double ux, double uz, double top) {
        double way = Math.atan2(uz, ux);
        int by = (int) Math.floor(top - SIZE - 0.05);
        for (double run = 0.15; run <= 2; run += 0.2) {
            for (int k = 0; k < 7; k++) {
                double a = way + (k % 2 == 0 ? k / 2 : -(k + 1) / 2) * Math.PI / 8;
                int bx = (int) Math.floor(x + Math.cos(a) * run);
                int bz = (int) Math.floor(z + Math.sin(a) * run);
                if (passes(bx, by, bz) && passes(bx, by - 1, bz) && passes(bx, by - 2, bz)) {
                    return new double[]{bx + 0.5, bz + 0.5};
                }
            }
        }
        return null;
    }

    /** How good a place is, 0 to 1: always the same there, whoever tries it. */
    private double chance() {
        long h = (long) Math.floor(x * 2) * 0x9E3779B97F4A7C15L ^ (long) Math.floor(y * 2) * 0xC2B2AE3D27D4EB4FL ^ (long) Math.floor(z * 2) * 0x165667B19E3779F9L;
        h = (h ^ h >>> 31) * 0xBF58476D1CE4E5B9L;
        return ((h ^ h >>> 29) >>> 11) * 0x1p-53;
    }

    private boolean holding(float dt) {
        double tight = rope.tight();
        if (!pulls) {
            runs(dt);
            vx = vy = vz = 0;
            return true;
        }
        reels = -1;
        if (tight < 0.1) {
            hauls(HAULS * (tight < TIGHT ? 1 : 0.3) * dt, dt);
            if (tight < TIGHT) {
                return true; // first there has to be weight on it
            }
        }
        strain += dt;
        if ((scraped += dt) > 0.3) {
            scraped = 0;
            field.heard(Sound.BOW_DRAW, by.x(), by.y() + 1.2, by.z(), 0.5f, hold.firm ? 0.7f : 0.95f);
        }
        if (!hold.firm && strain > SLIPS) {
            slipped = true;
            slips(field, hold.x, hold.y, hold.z);
            double ux = hold.downX - x;
            double uz = hold.downZ - z;
            double n = Math.max(0.1, Math.hypot(ux, uz));
            x += ux / n * 0.25;
            z += uz / n * 0.25;
            vx = ux / n * 1.8;
            vy = 0.9;
            vz = uz / n * 1.8;
            if (blocked(x, y, z)) {
                y += 0.1;
            }
            hold = null;
            goes(State.LIES);
        }
        return true;
    }

    /** What is heard and seen where one gives way. */
    public static void slips(Field field, double x, double y, double z) {
        field.heard(Sound.CHISEL, x, y, z, 1, 0.6f);
        field.heard(Sound.DIG_RUBBLE, x, y, z, 0.6f, 1.2f);
        int id = cube(field.world(), x, y - 0.2, z);
        VoxelType of = id != World.UNLOADED && VoxelType.isSolid(id) ? VoxelType.byId(id) : VoxelType.STONE;
        field.powers().dusts(x, y, z, of, 9, 1.1f);
        field.powers().rubble(x, y, z, of, 3, 0.12);
    }

    // ------------------------------------------------------------------ what there is

    /** Whether something is hard enough for iron to hold in. */
    public static boolean bears(VoxelType t) {
        return switch (t) {
            case DIRT, GRASS, SAND, LEAVES, VINE, MOSS, SILK, FUNGUS, CAP, THATCH, CANVAS, CLOTH, GLASS, CROP, CORE -> false;
            default -> true;
        };
    }

    private static boolean wood(VoxelType t) {
        return switch (t) {
            case WOOD, BARK, DEADWOOD, ROTWOOD, TIMBER, PLANK, STEM -> true;
            default -> false;
        };
    }

    private static int cube(World world, double x, double y, double z) {
        int qx = (int) Math.floor(x * 4);
        int qy = (int) Math.floor(y * 4);
        int qz = (int) Math.floor(z * 4);
        return world.getCube(qx >> 2, qy >> 2, qz >> 2, com.example.abyss.world.voxel.FineBlocks.sub(qx & 3, qy & 3, qz & 3));
    }

    private boolean blocked(double x, double y, double z) {
        return Body.overlapsSolid(field.world(), x - SIZE, y - SIZE, z - SIZE, x + SIZE, y + SIZE, z + SIZE);
    }

    private boolean passes(int x, int y, int z) {
        int id = field.world().getBlock(x, y, z);
        return id != World.UNLOADED && id != VoxelType.FINE.ordinal() && !VoxelType.isSolid(id);
    }

    // ------------------------------------------------------------------ how it looks

    /** Where the rope is tied to it. */
    private double[] ring() {
        double cp = Math.cos(pitch);
        return new double[]{x + Math.cos(yaw) * cp * 0.24, y + 0.07 - Math.sin(pitch) * 0.24, z + Math.sin(yaw) * cp * 0.24};
    }

    /** Its ring comes round to where the rope goes. */
    private void points(float dt) {
        double[] h = by.hand();
        double dx = h[0] - x;
        double dy = h[1] - y;
        double dz = h[2] - z;
        if (!twirls()) {
            double[] w = rope.way(true);
            dx = w[0];
            dy = w[1];
            dz = w[2];
        }
        double level = Math.hypot(dx, dz);
        boolean flat = state == State.LIES && blocked(x, y - 0.06, z);
        float down = flat ? 0.12f : state == State.HOLDS ? 0.3f : (float) -Math.atan2(dy, level);
        float round = level < 0.05 || flat && rope.tight() < 0 ? yaw : (float) Math.atan2(dz, dx);
        float k = twirls() ? 1 : 1 - (float) Math.exp(-dt * 11);
        yaw += (float) Math.IEEEremainder(round - yaw, 2 * Math.PI) * k;
        pitch += (down - pitch) * k;
    }

    private static final Affine[] ONE = {new Affine()};

    /** Shows the iron of one, from the camera, its ring pointing that way. */
    public static void iron(Stage stage, float x, float y, float z, float yaw, float pitch, float open) {
        Things.Thing th = Relics.part(Relics.Part.GRAPNEL_IRON);
        Shots.lie(ONE[0], th, x, y, z, yaw, pitch, false);
        stage.add(th.figure(), th.figure().colours(), 0, ONE, open, x, y, z, 0.6f);
    }

    @Override
    public void show(Stage stage, double cx, double cy, double cz, double time) {
        double jolts = state == State.HOLDS && pulls && reels < 0 ? 0.012 * Math.sin(time * 41) * (hold.firm ? 1 : 2.4) : 0;
        double[] h = by.hand();
        if (state == State.GATHERS) {
            coils(stage, h, cx, cy, cz);
            return;
        }
        if (state != State.SETTLES) {
            iron(stage, (float) (x + jolts - cx), (float) (y + (twirls() ? 0 : 0.07) - cy), (float) (z - cz), yaw, pitch, 1);
        }
        if (rope == null) {
            double[] r = ring();
            Water.through(stage, new float[]{(float) (h[0] - cx), (float) (h[1] - cy), (float) (h[2] - cz), (float) (r[0] - cx), (float) (r[1] - cy), (float) (r[2] - cz)}, 2, false, 1);
            return;
        }
        rope.show(stage, field.world(), cx, cy, cz);
        coils(stage, h, cx, cy, cz);
    }

    /** What they have hauled in: down out of their hands, and in loops on the ground, each dropped a little beside the last. */
    private void coils(Stage stage, double[] h, double cx, double cy, double cz) {
        if (piled < 0.3) {
            return;
        }
        double tall = pile == null ? Math.min(piled, 2.6) : Math.max(0.1, h[1] - pile[1]);
        double lies = pile == null ? 0 : Math.max(0, piled - tall);
        double tx = pile == null ? h[0] : pile[0];
        double tz = pile == null ? h[2] : pile[2];
        double ty = pile == null ? h[1] - tall : pile[1];
        if (lies > 0) {
            loops(stage, tx, ty, tz, lies, 0, cx, cy, cz);
            double[] top = loop(lies, 0);
            tx += top[0];
            ty += top[1];
            tz += top[2];
        }
        if (state == State.SETTLES) {
            return; // they have let go of it
        }
        // From the hand it goes a little way out and then straight down, and swings with each pull.
        float[] at = new float[27];
        double swings = reels > 0 ? 0.05 * Math.sin(t * 9.2) : 0;
        for (int i = 0; i <= 8; i++) {
            double k = i / 8.0;
            double e = Math.pow(k, 0.45);
            double bulge = Math.sin(k * Math.PI) * (0.03 + swings);
            at[3 * i] = (float) (h[0] + (tx - h[0]) * e + bulge * Math.cos(by.yaw()) - cx);
            at[3 * i + 1] = (float) (h[1] + (ty - h[1]) * k - cy);
            at[3 * i + 2] = (float) (h[2] + (tz - h[2]) * e + bulge * Math.sin(by.yaw()) - cz);
        }
        Water.through(stage, at, 9, false, 1);
    }

    /** Where rope that is dropped on one place lies, so many blocks from its end. */
    private static double[] loop(double s, int salt) {
        double turn = s / 1.75;
        int k = (int) Math.floor(turn);
        double f = turn - k;
        f = f * f * (3 - 2 * f);
        double r = wild(k, salt) * (1 - f) + wild(k + 1, salt) * f;
        double ax = wild(k, salt + 1) * (1 - f) + wild(k + 1, salt + 1) * f;
        double az = wild(k, salt + 2) * (1 - f) + wild(k + 1, salt + 2) * f;
        double a = turn * 2 * Math.PI + salt;
        double wide = 0.2 + 0.13 * r;
        return new double[]{Math.cos(a) * wide + (ax - 0.5) * 0.24, 0.03 + 0.018 * turn + 0.02 * wild(k, salt + 3) * Math.sin(f * Math.PI), Math.sin(a) * wide * 0.9 + (az - 0.5) * 0.24};
    }

    private static double wild(int k, int salt) {
        double v = Math.sin(k * 127.1 + salt * 311.7) * 43758.5453;
        return v - Math.floor(v);
    }

    /** So much rope in loops on the ground there. */
    public static void loops(Stage stage, double x, double y, double z, double much, int salt, double cx, double cy, double cz) {
        if ((x - cx) * (x - cx) + (y - cy) * (y - cy) + (z - cz) * (z - cz) > 40 * 40) {
            return;
        }
        int many = Math.max(2, (int) (much / Water.SHORT * 2));
        float[] at = new float[3 * many];
        for (int i = 0; i < many; i++) {
            double[] l = loop(much * i / (many - 1), salt);
            at[3 * i] = (float) (x + l[0] - cx);
            at[3 * i + 1] = (float) (y + l[1] - cy);
            at[3 * i + 2] = (float) (z + l[2] - cz);
        }
        Water.through(stage, at, many, true, 1);
    }
}
