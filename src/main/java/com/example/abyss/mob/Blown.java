package com.example.abyss.mob;

import com.example.abyss.life.Affine;
import com.example.abyss.life.Figure;
import com.example.abyss.life.Sculpt;
import com.example.abyss.life.Stage;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.gen.throat.ThroatGenerator;
import com.example.abyss.world.voxel.VoxelType;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Small birds that were put up in the Throat when they had better have held on: each by itself, and no flock any more. As long as it is still they flutter about over
 * where they sat; once the breath has them they go where it goes, as fast as it does, and it throws them about on the way. Whichever of them it throws against rock is
 * dead, and goes on with the wind like a leaf until that lets it fall. The others are blown along to where the wind dies down, find their wings again and fly off.
 */
final class Blown {

    /** The most of them at once: one of the Throat's flocks, all of it. */
    static final int MOST = 6500;
    /** From this wind on, blocks a second, their wings are of no use to them; and as fast as that they have to hit something for it to kill them. */
    static final double TAKES = 11;
    static final double KILLS = 11;
    private static final float GRAVITY = 22;
    /** So many ticks go by between two looks at what blows where one is. */
    private static final int LOOKS = 5;
    /** Seconds the dead lie where they came down. */
    private static final float LIES = 150;

    static final class Bird {
        double x;
        double y;
        double z;
        float vx;
        float vy;
        float vz;
        final float[] wind = new float[4];
        /** Seconds until it is off, which way it sat, and out from what. */
        float waits;
        float yaw;
        float nx;
        float ny;
        float nz;
        float size;
        /** Its own number, 0 to 1, and its own time. */
        float own;
        float t;
        /** How far it has gone head over heels, and how far it is at that rather than at flying, 0 to 1. */
        float over;
        float tumbles;
        boolean taken;
        boolean dead;
        boolean lies;
        /** Seconds since it died, or since the wind let go of it. */
        float since;
    }

    final List<Bird> all = new ArrayList<>();
    private final Random random = new Random(77);
    private final Affine[] at = {new Affine(), new Affine(), new Affine()};
    private static Figure figure;
    private float thuds;
    private int ticks;
    /** The world's age at the last tick. */
    private double age;

    /** One that sat there, {@code n} out from what, is off in so many seconds. */
    void add(double x, double y, double z, float yaw, float nx, float ny, float nz, float size, float waits) {
        if (all.size() >= MOST) {
            return;
        }
        Bird b = new Bird();
        b.x = x + nx * 0.15;
        b.y = y + ny * 0.15;
        b.z = z + nz * 0.15;
        b.yaw = yaw;
        b.nx = nx;
        b.ny = ny;
        b.nz = nz;
        b.size = size;
        b.waits = waits;
        b.own = random.nextFloat();
        b.t = b.own * 40;
        all.add(b);
    }

    void tick(Pit pit, float dt, double age) {
        this.age = age;
        thuds -= dt;
        ticks++;
        for (int i = all.size() - 1; i >= 0; i--) {
            Bird b = all.get(i);
            b.t += dt;
            if (b.waits > 0) {
                b.waits -= dt;
                if (b.waits <= 0) {
                    // Off, out from the rock and up, each its own way.
                    b.vx = b.nx * 6 + (random.nextFloat() - 0.5f) * 5;
                    b.vy = b.ny * 3 + 2 + random.nextFloat() * 3;
                    b.vz = b.nz * 6 + (random.nextFloat() - 0.5f) * 5;
                }
                continue;
            }
            if ((i + ticks) % LOOKS == 0) {
                pit.keeper.wind(b.x, b.y, b.z, b.wind);
            }
            if (goes(pit, b, dt)) {
                all.set(i, all.getLast());
                all.removeLast();
            }
        }
    }

    /** One of them, a tick on. Whether it is of no matter any more. */
    private boolean goes(Pit pit, Bird b, float dt) {
        if (b.lies) {
            b.since += dt;
            if (ticks % 16 == 0 && !pit.blocked(b.x, b.y - 0.2, b.z)) {
                b.lies = false;
            }
            return b.since > LIES;
        }
        double blows = Deep.far(b.wind[0], b.wind[1], b.wind[2]);
        boolean strong = blows > TAKES;
        b.tumbles += ((b.dead || strong ? 1 : 0) - b.tumbles) * Math.min(1, dt * (strong ? 6 : 1.6f));
        b.over += dt * b.tumbles * (4 + 9 * b.own + 0.12f * (float) blows) * (b.lies ? 0 : 1);
        if (b.dead) {
            b.since += dt;
            float k = Math.min(1, dt * 1.5f);
            b.vx += (b.wind[0] * 0.9f - b.vx) * k;
            b.vy += (b.wind[1] * 0.9f - b.vy) * k - GRAVITY * dt;
            b.vz += (b.wind[2] * 0.9f - b.vz) * k;
        } else if (strong) {
            b.taken = true;
            b.since = 0;
            // With it, and to and fro across it: no two of them are thrown alike.
            float k = Math.min(1, dt * 4.5f);
            float wild = (float) Math.min(16, blows * 0.36);
            double a = b.t * (1.7 + b.own) + b.own * 60;
            // Out of the lee of the wall, into the middle where it blows hardest; there is no more of that once they are there.
            double r = Math.max(1, Math.hypot(b.x, b.z));
            double wall = ThroatGenerator.wallAt((int) b.y, (float) Math.atan2(b.z, b.x));
            double in = Math.clamp((r / wall - 0.55) * 2.6, 0, 1) * (6 + 14 * b.own);
            float ix = (float) (-b.x / r * in);
            float iz = (float) (-b.z / r * in);
            b.vx += (b.wind[0] + ix + wild * (float) (Math.sin(a) + 0.5 * Math.sin(a * 2.3 + 1)) - b.vx) * k;
            b.vy += (b.wind[1] * (0.82f + 0.3f * b.own) + 0.4f * wild * (float) Math.sin(a * 1.4 + 2) - b.vy) * k;
            b.vz += (b.wind[2] + iz + wild * (float) (Math.cos(a * 0.9 + 3) + 0.5 * Math.sin(a * 2.1 + 5)) - b.vz) * k;
        } else {
            // Its own master: round and about over where it sat, or, once the wind has had it, away.
            b.since += dt;
            double a = b.t * (0.7 + 0.5 * b.own) + b.own * 60;
            double away = b.taken && b.since > 5 ? 0.6 : 0.2;
            double r = Math.max(1, Math.hypot(b.x, b.z));
            double in = b.taken ? -0.25 : 0.25 * b.nx * Math.sin(b.t * 0.4);
            float k = Math.min(1, dt * 2.2f);
            b.vx += (float) (10 * (Math.cos(a) + in * b.x / r) - b.vx) * k;
            b.vy += (float) (6 * (away * (b.wind[1] < -1 ? -1 : 1) + 0.6 * Math.sin(b.t * 0.9 + b.own * 20)) - b.vy) * k;
            b.vz += (float) (10 * (Math.sin(a) + in * b.z / r) - b.vz) * k;
        }
        moves(pit, b, dt);
        if (b.y < Pit.GENTLE && VoxelType.isWater(pit.world.getBlock((int) Math.floor(b.x), (int) Math.floor(b.y), (int) Math.floor(b.z)))) {
            return true;
        }
        double least = 1e9;
        for (Quarry q : pit.quarries) {
            least = Math.min(least, Deep.far(q.x() - b.x, q.y() - b.y, q.z() - b.z));
        }
        // Where nobody could make it out any more.
        return least > 260 || !b.dead && b.since > 40 && least > 70 || b.since > 160;
    }

    private void moves(Pit pit, Bird b, float dt) {
        double nx = b.x + b.vx * dt;
        double ny = b.y + b.vy * dt;
        double nz = b.z + b.vz * dt;
        if (!pit.blocked(nx, ny, nz)) {
            b.x = nx;
            b.y = ny;
            b.z = nz;
            return;
        }
        // Along whatever it can still go along; what it can't is what it hits with.
        float hard = 0;
        if (pit.blocked(nx, b.y, b.z)) {
            hard = Math.max(hard, Math.abs(b.vx));
            b.vx *= -0.25f;
        } else {
            b.x = nx;
        }
        if (pit.blocked(b.x, b.y, nz)) {
            hard = Math.max(hard, Math.abs(b.vz));
            b.vz *= -0.25f;
        } else {
            b.z = nz;
        }
        if (pit.blocked(b.x, ny, b.z)) {
            hard = Math.max(hard, Math.abs(b.vy));
            if (b.dead && b.vy < 0 && b.vy > -26 && b.wind[1] < 6) {
                b.lies = true;
                b.vx = b.vy = b.vz = 0;
                b.since = 0;
                b.y = Math.floor(b.y - 0.01) + 0.06 + (pit.blocked(b.x, Math.floor(b.y - 0.01) + 0.06, b.z) ? 1 : 0);
                return;
            }
            b.vy *= -0.2f;
        } else {
            b.y = ny;
        }
        if (hard > KILLS && !b.dead) {
            b.dead = true;
            b.since = 0;
            pit.bits.burst(b.x, b.y, b.z, new int[]{0x57575c, 0x3a3a40, 0xefe3c8}, 5, 2.2f, random);
            if (thuds <= 0) {
                thuds = 0.07f;
                pit.keeper.sound(Sound.THUD, b.x, b.y, b.z, Math.min(0.5f, hard * 0.015f), 1.7f + 0.5f * random.nextFloat());
            }
        }
    }

    /** With wings, unlike those that only sit: the body, and each wing about its shoulder. */
    private static Figure figure() {
        if (figure == null) {
            Sculpt q = new Sculpt();
            q.joint(0, 0, 0);
            q.put(Sculpt.rod(0, 0, 2.2f, 0, 0, -2.6f, 1.4f, 0.7f), 0x3a3a40).put(Sculpt.ball(0, 0.3f, 3, 1), 0x3a3a40).put(Sculpt.ball(0, -0.7f, 1.6f, 0.9f), 0xefe3c8);
            for (int s = 1; s >= -1; s -= 2) {
                q.joint(s * 0.9f, 0.4f, 0.8f);
                q.put(Sculpt.rod(s * 0.9f, 0.4f, 0.9f, s * 4, 0.5f, 0.9f, 0.9f, 0.7f), 0x3a3a40).put(Sculpt.rod(s * 4, 0.5f, 0.8f, s * 7.4f, 0.4f, -1.4f, 0.7f, 0.4f), 0x565458);
            }
            figure = q.finish(1);
        }
        return figure;
    }

    /** The middle of those that are on their way and alive, or null. */
    double[] middle() {
        double[] sum = new double[3];
        int n = 0;
        for (Bird b : all) {
            if (b.waits <= 0 && !b.dead) {
                sum[0] += b.x;
                sum[1] += b.y;
                sum[2] += b.z;
                n++;
            }
        }
        return n == 0 ? null : new double[]{sum[0] / n, sum[1] / n, sum[2] / n};
    }

    void show(Stage stage, double cx, double cy, double cz, double now) {
        // Between two ticks they have flown on.
        float on = (float) Math.clamp(now - age, 0, 1 / 30.0);
        for (Bird b : all) {
            boolean flies = b.waits <= 0 && !b.lies;
            float px = (float) (b.x - cx) + (flies ? b.vx * on : 0);
            float py = (float) (b.y - cy) + (flies ? b.vy * on : 0);
            float pz = (float) (b.z - cz) + (flies ? b.vz * on : 0);
            float d2 = px * px + py * py + pz * pz;
            if (d2 > 240 * 240) {
                continue;
            }
            // As big as those that sit are drawn, and like them somewhat bigger from far off, where a bird would be less than a dot.
            float far = (float) Math.sqrt(d2);
            float size = b.size / 20 * (1 + 0.5f * Math.clamp((far - 40) / 100, 0, 1));
            Affine a = at[0];
            float beat = 0.9f * (float) Math.sin(b.t * 34 + b.own * 9);
            float fold = 0;
            if (b.waits > 0) {
                fold = 1.45f;
                beat = 0;
                if (b.ny > 0.5f) {
                    a.stand(px, py + 0.08f, pz, b.yaw, 1).pitch(-0.5f).scale(size);
                } else {
                    Hold.basis(a, px, py, pz, 0, 1, 0, b.nx, b.ny, b.nz, size).pitch(-0.2f); // flat to the wall, head up
                }
            } else {
                float yaw = (float) Math.atan2(b.vz, b.vx);
                float level = (float) Math.hypot(b.vx, b.vz);
                float climb = (float) Math.atan2(b.vy, Math.max(3, level)) * (1 - b.tumbles);
                a.stand(px, py, pz, b.lies ? b.own * 6.28f : yaw, 1);
                if (b.lies) {
                    a.roll(b.own < 0.5f ? 2.8f : 0.5f);
                    fold = 0.5f + b.own * 0.6f;
                    beat = 0.5f * b.own;
                } else {
                    a.pitch(-climb + b.over).roll(b.over * 0.7f);
                    // One wing up and the other wherever it is.
                    beat = beat * (1 - b.tumbles) + b.tumbles * (b.dead ? 0.7f : 0.8f * (float) Math.sin(b.t * 23));
                    fold = b.tumbles * (b.dead ? 0.8f : 0.25f);
                }
                a.scale(size);
            }
            for (int k = 0; k < 2; k++) {
                int s = k == 0 ? 1 : -1;
                at[k + 1].set(a).move(s * 0.9f, 0.4f, 0.8f).turn(s * fold).roll(s * (beat + (b.tumbles > 0.5f ? s * 0.5f : 0)));
            }
            stage.add(figure(), figure().colours(), Stage.lod((float) Math.sqrt(d2)), at, 1, px, py, pz, Math.max(0.45f, far * 0.012f)); // whoever reaches too little for how far off they are isn't drawn
        }
    }
}
