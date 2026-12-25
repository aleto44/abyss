package com.example.abyss.mob;

import com.example.abyss.item.Creature;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Cut;
import com.example.abyss.sound.Sound;
import java.util.List;

/**
 * A podfall: what hangs there among pods and turns a little as one goes by. When something passes under it, it opens along five seams and lets go. It has that one
 * try; then it hangs on its thread at the bottom of its fall and has to haul itself up again, and until it is there it is an animal like any other, and a slow one.
 */
final class Podfall extends Deep {

    enum Does {HANGS, OPENS, FALLS, HOLDS, HAULS}

    private static final Anatomy BODY = CanopyBodies.podfall();
    static final Attack CLOSES = new Attack("seams", Cut.Way.POINT, true, CanopyBodies.SEGMENT, 0.9f, true, 2, Attack.Stopped.TURNED, true, "One of the pods had been turning after you.");

    Does does = Does.HANGS;
    /** Where it holds on, how deep it hangs under that and how deep it can. */
    private double ax;
    private double ay;
    private double az;
    private float deep;
    private float wasDeep;
    private float most;
    private float left;
    private float opens;
    private float wasOpens;
    private float speed;
    private boolean bit;
    private Mob in;

    Podfall(Pit pit, Home home, int slot) {
        super(pit, home, slot, BODY, 1 / 17f);
        wings = true;
    }

    private static final float STEM = 28;

    @Override
    boolean place() {
        double[] best = null;
        double most = -1;
        for (int i = 0; i < 140; i++) {
            double r = pit.pictured() ? random.nextDouble() * 1.5 : 2 + random.nextDouble() * (13 + i * 0.05);
            double a = random.nextDouble() * 6.28;
            double px = home.x() + Math.cos(a) * r;
            double pz = home.z() + Math.sin(a) * r;
            double py = home.y() - 1.5 - random.nextDouble() * (5 + i * 0.05) + (pit.pictured() ? 3 : 0);
            if (pit.missing(px, py, pz) || pit.blocked(px, py, pz)) {
                continue;
            }
            double up = pit.cast(px, py, pz, 0, 1, 0, 12);
            if (up >= 12 || !fits(px, py + up - 2.6, pz)) {
                continue;
            }
            double down = pit.cast(px, py, pz, 0, -1, 0, 20);
            double good = down >= 20 ? 0.5 : up + down < 5.5 ? 0 : 20 - Math.abs(up + down - 9);
            if (good > most) {
                most = good;
                best = new double[]{px, py + up, pz};
            }
        }
        if (best == null) {
            if (!pit.pictured()) {
                return false;
            }
            best = new double[]{home.x(), home.y() + 5.4, home.z()};
        }
        ax = best[0];
        ay = best[1];
        az = best[2];
        double d = pit.cast(ax, ay - 0.3, az, 0, -1, 0, 17);
        this.most = (float) Math.min(15, d - 45 * scale);
        yaw = home.along();
        sets();
        wasX = x;
        wasY = y;
        wasZ = z;
        return true;
    }

    private void sets() {
        x = ax;
        y = ay - deep - 70 * scale;
        z = az;
    }

    @Override
    void boom(double fx, double fy, double fz, double d) {
        // It holds on to what it has and stays shut: for a good while nothing goes by beneath that it would open for.
        if (does == Does.HANGS || does == Does.OPENS) {
            does = Does.HANGS;
            left = 45 + random.nextFloat() * 40;
        }
    }

    @Override
    void minds() {
        // It knows one thing: what goes by beneath it.
    }

    @Override
    void lives(float dt) {
        wasDeep = deep;
        wasOpens = opens;
        left -= dt;
        float open = 0;
        boolean shut = pit.night && pit.day < 0.3 && !pit.pictured();
        double turn = 0;
        switch (does) {
            case HANGS -> {
                food = Math.max(0, food - dt / 900);
                if (shut || left > 0) {
                    break;
                }
                Quarry q = under(9);
                if (q != null) {
                    double to = Math.atan2(q.z() - z, q.x() - x);
                    double by = Math.IEEEremainder(to - yaw, 2 * Math.PI);
                    turn = Math.clamp(by, -0.55, 0.55);
                    q.meets(creature(), false);
                    double d = Math.hypot(q.x() - x, q.z() - z);
                    if (d < 0.75 + q.speed() * 0.22 && y - 45 * scale > q.y() + 1) {
                        lets();
                    }
                } else {
                    for (Mob m : pit.near(this, 12)) {
                        double d = Math.hypot(m.x - x, m.z - z);
                        if (!m.dead && food < 0.7f && m.y < y - 2 && m.y > y - most - 2 && d < 1.2 && m.weight() < 5 && !(m instanceof Podfall)) {
                            in = m;
                            lets();
                            break;
                        }
                    }
                }
            }
            case OPENS -> {
                open = 1;
                if (left <= 0) {
                    does = Does.FALLS;
                    speed = 3;
                    bit = false;
                }
            }
            case FALLS -> {
                open = bit ? 0 : 1;
                speed += 22 * dt;
                deep = Math.min(most, deep + speed * dt);
                sets();
                catches();
                if (deep >= most || bit) {
                    does = Does.HOLDS;
                    left = bit ? 2.6f : 1.4f;
                    pit.sound(Sound.POD_SHUTS, this, 1, 1);
                    pit.bits.burst(x, y - 45 * scale, z, Bits.LEAF, 14, 2.4f, random);
                }
            }
            case HOLDS -> {
                open = in != null || bit ? 0.12f + 0.1f * (float) Math.sin(t * 9) : 0.5f;
                if (in != null && in.dead && eats(in, dt)) {
                    in = null;
                }
                if (left <= 0) {
                    does = Does.HAULS;
                    in = null;
                }
            }
            case HAULS -> {
                deep = Math.max(0, deep - 0.75f * lame() * dt);
                sets();
                if (random.nextFloat() < dt * 0.8f) {
                    pit.sound(Sound.CREAK, this, 0.35f, 1.4f);
                }
                if (deep <= 0) {
                    does = Does.HANGS;
                    left = 25 + random.nextFloat() * 30; // it had its try
                    yaw = home.along();
                }
            }
        }
        // Slowly after who goes by, as nothing that grows does.
        yaw += turn * dt * 1.1;
        opens += (open - opens) * Math.min(1, dt * (open > opens ? 13 : 16));
    }

    /** Whoever is lower than it, and near. */
    private Quarry under(double within) {
        for (Quarry q : pit.quarries) {
            if (q.there() && !q.hidden() && q.y() < y - 1 && q.y() > y - most - 4 && Math.hypot(q.x() - x, q.z() - z) < within) {
                return q;
            }
        }
        return null;
    }

    private void lets() {
        does = Does.OPENS;
        left = 0.42f;
        pit.sound(Sound.POD_OPENS, this, 1, 1);
        shows(26);
    }

    private void catches() {
        double low = y - 45 * scale;
        for (Quarry q : pit.quarries) {
            if (!bit && q.there() && Math.hypot(q.x() - x, q.z() - z) < 1.15 && low < q.y() + q.height() && low > q.y() - 1.6) {
                bit = true;
                pit.hit(this, q, CLOSES);
                q.hauled(0, 0, 0, 0.8f);
                food = Math.min(1, food + 0.4f);
            }
        }
        for (Mob m : pit.near(this, 5)) {
            if (!bit && !m.dead && Math.hypot(m.x - x, m.z - z) < 1.1 + m.wide() && low < m.y + m.tall() && low > m.y - 1.5) {
                bit = true;
                in = m;
                if (bites(m, 60)) {
                    m.x = x;
                    m.z = z;
                }
            }
        }
    }

    /** Hurt, it lets go of its thread for good only when it is dead. */
    @Override
    void struck(Quarry by, float harm) {
        super.struck(by, harm);
        if (does == Does.HOLDS) {
            left = 0;
        } else if (does == Does.HANGS) {
            left = 6; // it shuts tight
        }
    }

    @Override
    void pushed(double dx, double dz, float how) {
    }

    @Override
    boolean hunts() {
        return !dead && (does == Does.OPENS || does == Does.FALLS);
    }

    @Override
    double room() {
        return 0.8;
    }

    @Override
    Creature creature() {
        return Creature.PODFALL;
    }

    @Override
    float sight() {
        return 12;
    }

    @Override
    float ears() {
        return 0;
    }

    @Override
    float tough() {
        return 70;
    }

    @Override
    float weight() {
        return 2.4f;
    }

    @Override
    float wide() {
        return 0.8f;
    }

    @Override
    float tall() {
        return 0.6f;
    }

    @Override
    float reach() {
        return 5.4f;
    }

    @Override
    boolean solid() {
        return false;
    }

    @Override
    Sound voice() {
        return Sound.POD_OPENS;
    }

    @Override
    int[] crumbs() {
        return new int[]{Inks.POD, Inks.MOSS_A, Inks.PODIN};
    }

    @Override
    String doing() {
        return pit.night && does == Does.HANGS ? "SHUT" : does.name();
    }

    @Override
    Rig pose(double cx, double cy, double cz, float alpha) {
        float d = wasDeep + (deep - wasDeep) * alpha;
        float o = wasOpens + (opens - wasOpens) * alpha;
        // The pods beside it stay where they grow, and point down.
        for (int i = 0; i < 2; i++) {
            double a = home.along() + (i == 0 ? 0 : Math.PI) + 0.5 * i;
            double off = (i == 0 ? 28 : 30) * scale;
            rig.at[CanopyBodies.REAL + i].stand((float) (ax + Math.cos(a) * off - cx), (float) (ay - cy), (float) (az + Math.sin(a) * off - cz), (float) home.along(), scale);
        }
        Affine b = dead ? fallen(rig.at[0].stand((float) (mix(wasX, x, alpha) - cx), (float) (mix(wasY, y, alpha) - cy), (float) (mix(wasZ, z, alpha) - cz), (float) yaw, scale), 13).move(0, 40, 0)
                : rig.at[0].stand((float) (ax - cx), (float) (ay - d - STEM * scale - cy), (float) (az - cz), (float) turned(wasYaw, yaw, alpha), scale);
        if (!dead) {
            float sway = 0.03f * (float) Math.sin(t * 0.7);
            b.pitch(sway).roll(0.025f * (float) Math.sin(t * 0.53 + 1));
        }
        for (int i = 0; i < CanopyBodies.SEGMENTS; i++) {
            double a = i / 5.0 * 2 * Math.PI;
            // Each swings out from its top: about the line across it.
            float w = (dead ? 0.5f : o * 1.15f);
            rig.joint(CanopyBodies.SEGMENT + i).roll(w * (float) Math.cos(a)).pitch(-w * (float) Math.sin(a));
        }
        for (int i = 0; i < CanopyBodies.POD_LEGS; i++) {
            Affine l = rig.joint(CanopyBodies.POD_LEG + i);
            if (does == Does.HAULS && !dead) {
                l.pitch(0.25f * (float) Math.sin(t * 5 + i * 1.6));
            } else if (d > 0.3f || dead) {
                l.pitch(0.4f * (float) Math.cos(i * 1.57)).roll(0.4f * (float) Math.sin(i * 1.57));
            }
        }
        return rig;
    }

    @Override
    void follows(float dt) {
        if (!dead && deep > 0.4f && pit.age % 0.1 < dt) {
            pit.bits.draw(ax, ay, az, x, y + 20 * scale, z, 0.12f, Inks.MOSS_B);
        }
    }

    @Override
    public List<Attack> attacks() {
        return List.of(CLOSES);
    }
}
