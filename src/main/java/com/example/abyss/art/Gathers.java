package com.example.abyss.art;

import com.example.abyss.life.Brace;
import com.example.abyss.life.Sculpt;
import com.example.abyss.life.Stage;
import com.example.abyss.light.Lights;
import com.example.abyss.world.voxel.VoxelType;

/**
 * What is to be seen of The Last Word before it speaks and after: light comes in from all round into the palm, dust and grit lift off the ground and go the same way, and
 * once it is full all of that hangs still. It drives whoever holds it back over the ground, and smokes for a while.
 */
public final class Gathers implements Going {

    private static final int RAYS = 260;
    private static final int GRIT = 70;
    private static final Dots LIGHT = new Dots(0xbfe4ff, 1);
    private static final Dots WHITE = new Dots(0xffffff, 1);
    private static final Dots DUST = new Dots(0x8f8271, 0.05f);
    private static final Dots SMOKE = new Dots(0xa9adb3, 0.05f);

    private final Field field;
    private final User by;
    private final Brace brace;
    /** How far on what comes in is: it is quicker the more there is, and stands still at the end. */
    private double flows;
    private double t;
    private double ploughed;
    private float ground;

    public Gathers(Field field, User by, Brace brace) {
        this.field = field;
        this.by = by;
        this.brace = brace;
    }

    @Override
    public boolean tick(float dt) {
        t += dt;
        flows += dt * (brace.charge >= 1 ? 0.04 : 0.45 + 1.1 * brace.charge);
        double[] h = {by.x(), by.y() + 1, by.z()};
        ground = (float) (h[1] - field.free(h[0], h[1], h[2], new float[]{0, -1, 0}, 4));
        if (brace.speaks()) {
            float c = (float) (Math.cos(brace.pitch) * Math.cos(brace.yaw));
            float s = (float) (Math.cos(brace.pitch) * Math.sin(brace.yaw));
            boolean stands = by.y() - ground < 0.25;
            double k = (stands ? 26 : 9) * (1 - brace.since / Brace.SPEAKS) * dt;
            by.pushed(-c * k, stands ? 0 : -Math.sin(brace.pitch) * k * 1.5, -s * k);
            if (stands && (ploughed -= dt) < 0) {
                ploughed = 0.045;
                VoxelType of = under();
                for (int side = -1; side <= 1; side += 2) { // both feet plough up what they stand on
                    field.powers().dusts(by.x() - s * 0.2 * side + c * 0.15 * side, ground + 0.08, by.z() + c * 0.2 * side + s * 0.15 * side, of, 2, 1.6f);
                }
            }
        }
        return brace.how > 0 || brace.since >= 0;
    }

    private VoxelType under() {
        int id = field.world().getBlock((int) Math.floor(by.x()), (int) Math.floor(ground - 0.1), (int) Math.floor(by.z()));
        return id > 0 && VoxelType.isSolid(id) && id != VoxelType.FINE.id() ? VoxelType.byId(id) : VoxelType.STONE;
    }

    /** The middle of the palm: a little way out of the hand. */
    private double[] palm() {
        double[] h = by.hand();
        float[] f = by.looks();
        return new double[]{h[0] + f[0] * 0.12, h[1] + f[1] * 0.12, h[2] + f[2] * 0.12};
    }

    @Override
    public void show(Stage stage, double cx, double cy, double cz, double time) {
        double[] p = palm();
        double k = brace.charge;
        if (k > 0.01) {
            LIGHT.begin(stage);
            WHITE.begin(stage);
            for (int i = 0; i < RAYS * Math.min(1, 0.25 + k); i++) {
                double u = flows * (0.7 + 0.6 * Sculpt.hash(i, 1, 71)) + Sculpt.hash(i, 2, 71);
                int n = (int) Math.floor(u) % 211;
                u -= Math.floor(u);
                double go = u * u * u; // slow at first, and then it is snatched away
                double far = (1.6 + 3.4 * Sculpt.hash(i, n, 72)) * (1 - go);
                double a = Sculpt.hash(i, n, 73) * 6.283 + 2.2 * go;
                double up = Sculpt.hash(i, n, 74) * 2 - 1;
                double flat = Math.sqrt(1 - up * up);
                double fade = Math.min(1, u * 5) * Math.min(1, k * 4);
                double x = Math.cos(a) * flat * far;
                double y = Math.abs(up) * far * 0.9 - 0.35 * far * (up < 0 ? 1 : 0);
                double z = Math.sin(a) * flat * far;
                double long_ = 0.02 + 0.09 * go * 6;
                // Right before somebody's eyes it would be a wall.
                fade *= Math.clamp((Math.sqrt((p[0] + x - cx) * (p[0] + x - cx) + (p[1] + y - cy) * (p[1] + y - cy) + (p[2] + z - cz) * (p[2] + z - cz)) - 0.35) / 1.6, 0.0, 1.0);
                for (int q = 0; q < (go > 0.04 ? 5 : 2); q++) { // drawn out as they are pulled in
                    double on = 1 + q * long_;
                    LIGHT.dot(p[0] + x * on - cx, p[1] + y * on - cy, p[2] + z * on - cz, (float) ((0.014 + 0.018 * k) * fade * (1 - q * 0.16)));
                }
            }
            // What is in the palm already: a knot of it, that boils.
            double r = 0.05 + 0.2 * k + (k >= 1 ? 0.03 * Math.sin(time * 38) : 0);
            for (int i = 0; i < 60 * k; i++) {
                double a = Sculpt.hash(i, 3, 71) * 6.283 + time * (3 + 9 * Sculpt.hash(i, 4, 71));
                double b = Sculpt.hash(i, 5, 71) * 6.283 + time * (2 + 7 * Sculpt.hash(i, 6, 71));
                double q = r * Math.cbrt(Sculpt.hash(i, 7, 71));
                (i % 3 == 0 ? LIGHT : WHITE).dot(p[0] + Math.cos(a) * Math.cos(b) * q - cx, p[1] + Math.sin(b) * q - cy, p[2] + Math.sin(a) * Math.cos(b) * q - cz, (float) (0.035 + 0.045 * k));
            }
            LIGHT.end();
            WHITE.end();
            grit(stage, p, k, cx, cy, cz);
        }
        if (brace.since > Brace.SPEAKS) {
            double[] h = by.hand();
            double left = 1 - (brace.since - Brace.SPEAKS) / (Brace.OVER - Brace.SPEAKS);
            SMOKE.begin(stage);
            for (int i = 0; i < 46 * left; i++) {
                double u = (time * 0.8 + Sculpt.hash(i, 8, 71)) % 1;
                double a = Sculpt.hash(i, 9, 71) * 6.283 + time;
                SMOKE.dot(h[0] + Math.cos(a) * (0.06 + 0.16 * u) - cx, h[1] + u * 1.1 - cy, h[2] + Math.sin(a) * (0.06 + 0.16 * u) - cz, (float) (0.075 * (1 - u) * Math.min(1, u * 6)));
            }
            SMOKE.end();
        }
    }

    /** Grit lifts off the ground about their feet, turns round them, and goes where the light goes. */
    private void grit(Stage stage, double[] p, double k, double cx, double cy, double cz) {
        DUST.begin(stage);
        for (int i = 0; i < GRIT * k; i++) {
            double u = flows * 0.55 * (0.7 + 0.6 * Sculpt.hash(i, 1, 75)) + Sculpt.hash(i, 2, 75);
            int n = (int) Math.floor(u) % 211;
            u -= Math.floor(u);
            double a = Sculpt.hash(i, n, 76) * 6.283 + 2.6 * u;
            double r = 0.5 + 1.9 * Sculpt.hash(i, n, 77);
            double go = u < 0.6 ? 0 : (u - 0.6) / 0.4;
            go *= go;
            double x = by.x() + Math.cos(a) * r;
            double y = ground + 0.05 + 1.1 * u * (0.4 + Sculpt.hash(i, n, 78));
            double z = by.z() + Math.sin(a) * r;
            DUST.dot(x + (p[0] - x) * go - cx, y + (p[1] - y) * go - cy, z + (p[2] - z) * go - cz, (float) ((0.03 + 0.05 * Sculpt.hash(i, n, 79)) * Math.min(1, u * 6) * (1 - 0.7 * go)));
        }
        DUST.end();
    }

    @Override
    public void lights(Lights to) {
        if (brace.charge > 0.02) {
            double[] p = palm();
            float k = brace.charge * (brace.charge >= 1 ? 0.93f + 0.07f * (float) Math.sin(t * 38) : 1);
            to.moving(p[0], p[1], p[2], 0.72f * k, 0.88f * k, k, 5 + 11 * k, this);
        }
    }
}
