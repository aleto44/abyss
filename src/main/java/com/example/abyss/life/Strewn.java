package com.example.abyss.life;

import com.example.abyss.world.World;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * What blows strew about: what came off somebody, which tumbles, comes to rest and lies there as the thing it is, and the few cubes that drip from what was cut.
 */
public final class Strewn {

    private static final float GRAVITY = 20;
    /** Seconds something lies there, and how many of them at once. */
    private static final double LIES = 600;
    private static final int PIECES = 24;
    private static final int DROPS = 260;
    private static final int[][] SPARKS = {{Sculpt.glow(0xfffaf0, 1)}, {Sculpt.glow(0xffa63c, 1)}, {Sculpt.glow(0xff6a1c, 1)}};
    private static final int[][] REDS = {{Flesh.RED}, {Flesh.RED2}, {Flesh.DARK}};

    /** Some pieces of a figure that hold together. */
    private static final class Piece {
        Figure figure;
        int[] colours;
        /** Its joints as they are about its middle, all but these hidden; and itself, turned. */
        Affine[] made;
        final Affine turn = new Affine();
        double x;
        double y;
        double z;
        float vx;
        float vy;
        float vz;
        /** About what it turns, and how fast. */
        float wx;
        float wy;
        float wz;
        /** The way it is long, as it was made. */
        float[] along;
        float thick;
        float open;
        /** Where its cut end is, and which way that faces. */
        float[] end;
        float[] out;
        float scale;
        float wide;
        float fresh;
        int[] cut;
        boolean rests;
        double since;
        float drips;

        /** A way as it was made, as it is now. */
        float[] turn(float[] v) {
            return new float[]{turn.ax * v[0] + turn.bx * v[1] + turn.cx * v[2], turn.ay * v[0] + turn.by * v[1] + turn.cy * v[2], turn.az * v[0] + turn.bz * v[1] + turn.cz * v[2]};
        }

        Affine placed(Affine m, float x, float y, float z) {
            Affine a = new Affine();
            a.ax = turn.ax * m.ax + turn.bx * m.ay + turn.cx * m.az;
            a.ay = turn.ay * m.ax + turn.by * m.ay + turn.cy * m.az;
            a.az = turn.az * m.ax + turn.bz * m.ay + turn.cz * m.az;
            a.bx = turn.ax * m.bx + turn.bx * m.by + turn.cx * m.bz;
            a.by = turn.ay * m.bx + turn.by * m.by + turn.cy * m.bz;
            a.bz = turn.az * m.bx + turn.bz * m.by + turn.cz * m.bz;
            a.cx = turn.ax * m.cx + turn.bx * m.cy + turn.cx * m.cz;
            a.cy = turn.ay * m.cx + turn.by * m.cy + turn.cy * m.cz;
            a.cz = turn.az * m.cx + turn.bz * m.cy + turn.cz * m.cz;
            a.x = x + turn.ax * m.x + turn.bx * m.y + turn.cx * m.z;
            a.y = y + turn.ay * m.x + turn.by * m.y + turn.cy * m.z;
            a.z = z + turn.az * m.x + turn.bz * m.y + turn.cz * m.z;
            return a;
        }

        /** Turns it about a way in the world, radians a second. */
        void spin(float ax, float ay, float az, float dt) {
            float w = (float) Math.sqrt(ax * ax + ay * ay + az * az);
            if (w < 1e-5f) {
                return;
            }
            float c = Pose.cos(w * dt);
            float s = Pose.sin(w * dt);
            float[] k = {ax / w, ay / w, az / w};
            float[][] cols = {{turn.ax, turn.ay, turn.az}, {turn.bx, turn.by, turn.bz}, {turn.cx, turn.cy, turn.cz}};
            for (float[] v : cols) {
                float dot = (k[0] * v[0] + k[1] * v[1] + k[2] * v[2]) * (1 - c);
                float x = v[0] * c + (k[1] * v[2] - k[2] * v[1]) * s + k[0] * dot;
                float y = v[1] * c + (k[2] * v[0] - k[0] * v[2]) * s + k[1] * dot;
                float z = v[2] * c + (k[0] * v[1] - k[1] * v[0]) * s + k[2] * dot;
                v[0] = x;
                v[1] = y;
                v[2] = z;
            }
            turn.ax = cols[0][0];
            turn.ay = cols[0][1];
            turn.az = cols[0][2];
            turn.bx = cols[1][0];
            turn.by = cols[1][1];
            turn.bz = cols[1][2];
            turn.cx = cols[2][0];
            turn.cy = cols[2][1];
            turn.cz = cols[2][2];
        }
    }

    private static final class Drop {
        double x;
        double y;
        double z;
        float vx;
        float vy;
        float vz;
        float left;
        float size;
        boolean lies;
        int[] colour;
    }

    private static Figure cube;

    private final List<Piece> pieces = new ArrayList<>();
    private final ArrayDeque<Drop> drops = new ArrayDeque<>();
    private final Random random = new Random(5);
    private final Affine[] one = {new Affine()};
    private double t;

    /** How many pieces lie about. */
    public int drops() {
        return drops.size();
    }

    public int pieces() {
        return pieces.size();
    }

    public void clear() {
        pieces.clear();
        drops.clear();
    }

    /**
     * Something came off.
     *
     * @param at     how the figure's joints stood, from a place in the world
     * @param joints which of them came off
     * @param cut    where in the world, from that place, it was cut
     * @param out    the way it faces there, away from what is left
     * @param wide   half how thick it is there, in the figure's units
     * @param fresh  how much it still bleeds, 0 to 1
     */
    public void falls(Figure f, int[] colours, Affine[] at, int[] joints, double ox, double oy, double oz, float[] cut, float[] out, float wide, float fresh, float vx, float vy, float vz) {
        Piece p = new Piece();
        p.figure = f;
        p.colours = colours;
        Affine first = at[joints[0]];
        p.scale = (float) Math.sqrt(first.bx * first.bx + first.by * first.by + first.bz * first.bz);
        // Its middle is a little way on from the cut.
        float half = 5 * p.scale;
        float mx = cut[0] + out[0] * half;
        float my = cut[1] + out[1] * half;
        float mz = cut[2] + out[2] * half;
        p.made = new Affine[f.joints()];
        for (int j = 0; j < p.made.length; j++) {
            p.made[j] = new Affine().hide();
        }
        for (int j : joints) {
            p.made[j].set(at[j]);
            p.made[j].x -= mx;
            p.made[j].y -= my;
            p.made[j].z -= mz;
        }
        p.x = ox + mx;
        p.y = oy + my;
        p.z = oz + mz;
        p.end = new float[]{-out[0] * half, -out[1] * half, -out[2] * half};
        p.along = out.clone();
        p.out = new float[]{-out[0], -out[1], -out[2]};
        p.wide = wide;
        p.fresh = fresh;
        p.cut = Flesh.colours(Flesh.end(), fresh);
        p.thick = Math.max(0.05f, wide * p.scale);
        p.vx = vx;
        p.vy = vy;
        p.vz = vz;
        // Over in the way it flies.
        float n = Math.max(0.1f, (float) Math.hypot(vx, vz));
        float fast = 5 + random.nextFloat() * 5;
        p.wx = vz / n * fast;
        p.wz = -vx / n * fast;
        p.wy = (random.nextFloat() - 0.5f) * 5;
        p.since = t;
        p.open = 1;
        if (pieces.size() >= PIECES) {
            pieces.removeFirst();
        }
        pieces.add(p);
    }

    /** A few cubes fly off a cut, mostly along with the blade. */
    public void drips(double x, double y, double z, float dx, float dy, float dz, int many, float fast) {
        for (int i = 0; i < many; i++) {
            Drop d = drops.size() >= DROPS ? drops.removeFirst() : new Drop();
            d.x = x + (random.nextDouble() - 0.5) * 0.08;
            d.y = y + (random.nextDouble() - 0.5) * 0.08;
            d.z = z + (random.nextDouble() - 0.5) * 0.08;
            float k = fast * (0.35f + 0.65f * random.nextFloat());
            d.vx = dx * k + (random.nextFloat() - 0.5f) * fast * 0.5f;
            d.vy = dy * k + random.nextFloat() * fast * 0.35f;
            d.vz = dz * k + (random.nextFloat() - 0.5f) * fast * 0.5f;
            d.left = 9 + random.nextFloat() * 8;
            d.size = 0.009f + random.nextFloat() * 0.012f;
            d.lies = false;
            d.colour = REDS[random.nextInt(REDS.length)];
            drops.add(d);
        }
    }

    /** Steel on steel, or on a shell: a few bright cubes that are gone at once. {@code dx, dy, dz}: the way the blade came from. */
    public void sparks(double x, double y, double z, float dx, float dy, float dz, int many) {
        drips(x, y, z, dx, dy, dz, many, 4.5f);
        int i = 0;
        for (var it = drops.descendingIterator(); it.hasNext() && i < many; i++) {
            Drop d = it.next();
            d.left = 0.2f + random.nextFloat() * 0.35f;
            d.size *= 1.5f;
            d.colour = SPARKS[random.nextInt(SPARKS.length)];
        }
    }

    // ------------------------------------------------------------------ time

    /** How fast time goes by for a limb that flies. */
    public Pace pace = Pace.EVEN;

    public void tick(World world, float dt) {
        t += dt;
        for (Drop d : drops) {
            d.left -= dt;
            if (d.lies) {
                continue;
            }
            d.vy -= GRAVITY * dt;
            d.x += d.vx * dt;
            d.y += d.vy * dt;
            d.z += d.vz * dt;
            if (solid(world, d.x, d.y, d.z)) {
                d.lies = true;
                d.y = Math.ceil(d.y * 4) / 4;
                if (solid(world, d.x, d.y + 0.05, d.z)) {
                    d.left = Math.min(d.left, 0.1f); // against a wall
                }
            }
        }
        drops.removeIf(d -> d.left <= 0);
        for (Piece p : pieces) {
            falls(world, p, dt * pace.at(p, p.x, p.y, p.z, 0));
        }
        pieces.removeIf(p -> t - p.since > LIES);
    }

    private void falls(World world, Piece p, float dt) {
        if (t - p.since < 1.6 * p.fresh && (p.drips -= dt) < 0) {
            p.drips = 0.12f + random.nextFloat() * 0.1f;
            float[] e = p.turn(p.end);
            float[] o = p.turn(p.out);
            drips(p.x + e[0], p.y + e[1], p.z + e[2], o[0], o[1], o[2], 1, 1);
        }
        if (p.rests) {
            if (((int) (t * 4) & 3) == 0 && !solid(world, p.x, p.y - p.thick - 0.06, p.z)) {
                p.rests = false; // what it lay on is gone
            }
            return;
        }
        p.vy -= GRAVITY * dt;
        double nx = p.x + p.vx * dt;
        double nz = p.z + p.vz * dt;
        if (solid(world, nx, p.y, nz)) {
            p.vx *= -0.3f;
            p.vz *= -0.3f;
        } else {
            p.x = nx;
            p.z = nz;
        }
        double ny = p.y + p.vy * dt;
        boolean down = p.vy < 0 && solid(world, p.x, ny - p.thick, p.z);
        if (!down) {
            p.y = ny;
            p.spin(p.wx, p.wy, p.wz, dt);
            return;
        }
        p.y = Math.max(p.y, Math.ceil((ny - p.thick) * 4) / 4 + p.thick);
        if (p.vy < -2.4f) {
            // Once more up, and over.
            p.vy *= -0.26f;
            p.vx *= 0.55f;
            p.vz *= 0.55f;
            p.wx *= 0.6f;
            p.wy *= 0.6f;
            p.wz *= 0.6f;
            return;
        }
        p.vy = 0;
        float k = (float) Math.exp(-9 * dt);
        p.vx *= k;
        p.vz *= k;
        // It lies down along what it is long.
        float[] a = p.turn(p.along);
        float level = (float) Math.hypot(a[0], a[2]);
        float off = (float) Math.atan2(a[1], level);
        if (level < 0.05f) {
            p.spin(1, 0, 0, 0.1f);
        } else {
            p.spin(-a[2] / level * -off * 14, 0, a[0] / level * -off * 14, dt);
        }
        if (Math.abs(off) < 0.03f && Math.abs(p.vx) + Math.abs(p.vz) < 0.05f) {
            p.rests = true;
        }
    }

    private static boolean solid(World world, double x, double y, double z) {
        int bx = (int) Math.floor(x);
        int by = (int) Math.floor(y);
        int bz = (int) Math.floor(z);
        int id = world.getCube(bx, by, bz, com.example.abyss.world.voxel.FineBlocks.sub((int) ((x - bx) * 4), (int) ((y - by) * 4), (int) ((z - bz) * 4)));
        return id == World.UNLOADED || VoxelType.isSolid(id);
    }

    // ------------------------------------------------------------------ being seen

    /** @param cx where it is seen from; {@code openness} tells how open the sky is somewhere */
    public void show(Stage stage, double cx, double cy, double cz, Openness openness) {
        for (Drop d : drops) {
            float x = (float) (d.x - cx);
            float y = (float) (d.y - cy);
            float z = (float) (d.z - cz);
            if (x * x + y * y + z * z > 30 * 30) {
                continue;
            }
            float s = d.size * Math.min(1, d.left);
            Affine a = one[0].stand(x, y, z, d.size * 1700, s);
            if (d.lies) {
                a.by *= 0.35f; // flat on the ground
            }
            stage.add(cube(), d.colour, 0, one, 1, x, y, z, 0.1f);
        }
        for (Piece p : pieces) {
            float x = (float) (p.x - cx);
            float y = (float) (p.y - cy);
            float z = (float) (p.z - cz);
            float d2 = x * x + y * y + z * z;
            if (d2 > 60 * 60) {
                continue;
            }
            if (!p.rests || random.nextInt(30) == 0) {
                p.open = openness.at(p.x, p.y + 0.2, p.z);
            }
            int lod = d2 < 10 * 10 ? 0 : d2 < 26 * 26 ? 1 : 2;
            Affine[] at = new Affine[p.made.length];
            for (int j = 0; j < at.length; j++) {
                at[j] = p.placed(p.made[j], x, y, z);
            }
            stage.add(p.figure, p.colours, lod, at, p.open, x, y, z, 1.2f);
            float[] e = p.turn(p.end);
            float[] o = p.turn(p.out);
            // Facing a quarter turn round, its x, y and z are the world's.
            one[0].stand(x + e[0], y + e[1], z + e[2], (float) Math.PI / 2, p.scale * p.wide / Flesh.WIDE).swing(0, 1, 0, o[0], o[1], o[2]);
            stage.add(Flesh.end(), p.cut, lod, one, p.open, x, y, z, 0.4f);
        }
    }

    /** How open the sky is at a place, 0 to 1. */
    public interface Openness {
        float at(double x, double y, double z);
    }

    private static synchronized Figure cube() {
        if (cube == null) {
            Sculpt q = new Sculpt();
            q.joint(0, 0, 0);
            q.put(Sculpt.box(-0.5f, -0.5f, -0.5f, 0.5f, 0.5f, 0.5f), 0xffffff);
            cube = q.finish(1);
        }
        return cube;
    }
}
