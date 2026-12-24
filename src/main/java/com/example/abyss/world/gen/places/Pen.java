package com.example.abyss.world.gen.places;

import com.example.abyss.world.voxel.VoxelType;

/**
 * Draws on a {@link Canvas} in a frame of its own, in blocks: x to the right along the front of whatever is being built, y up, z from the
 * front (0) back. The frame can face any way and lean, so nothing has to stand square to the world.
 * <p>
 * It draws over what is open ({@link Canvas#soft}) and leaves the rest, so a post stops at the rock and a wall lets a trunk through. {@link #own}
 * also draws over what was drawn before, {@link #through} over everything.
 */
final class Pen {

    private enum Over {OPEN, OWN, ALL}

    private static final double EDGE = 1e-6;
    /** How far down water runs that was let out, at most, in blocks. */
    private static final int FALL = 12;
    /** Thinner than this both ways, in blocks, something is a rod: a post, a rail, a leg. */
    private static final double ROD = 0.34;

    final Canvas on;
    /** What its grain and its holes go by. */
    final long grain;
    private final double ox;
    private final double oy;
    private final double oz;
    /** Its axes in the world, three each: x, y, z. */
    private final double[] axes;
    private final Over over;
    /** Whether it stands square to the world, so that a box of whole cubes comes out as just those. */
    private final boolean square;

    private Pen(Canvas on, long grain, double ox, double oy, double oz, double[] axes, Over over) {
        this.on = on;
        this.grain = grain;
        this.ox = ox;
        this.oy = oy;
        this.oz = oz;
        this.axes = axes;
        this.over = over;
        boolean straight = true;
        for (double a : axes) {
            straight &= Math.abs(a - Math.rint(a)) < EDGE;
        }
        square = straight;
    }

    /** @param facing which way the front looks, in radians: 0 for +x, a quarter turn for +z */
    static Pen at(Canvas on, long grain, double x, double y, double z, double facing) {
        double c = Math.cos(facing);
        double s = Math.sin(facing);
        return new Pen(on, grain, x, y, z, new double[]{s, 0, -c, 0, 1, 0, -c, 0, -s}, Over.OPEN);
    }

    // ------------------------------------------------------------------ frames

    /** The same frame with its origin at a spot of this one. */
    Pen at(double x, double y, double z) {
        double[] w = world(x, y, z);
        return new Pen(on, grain, w[0], w[1], w[2], axes, over);
    }

    /** Turned about its upright: the front goes round towards where its right was. */
    Pen turned(double angle) {
        double c = Math.cos(angle);
        double s = Math.sin(angle);
        // The new back is where the old one goes, the new right likewise.
        return with(c, 0, s, 0, 1, 0, -s, 0, c);
    }

    /** With its back to the right (1) or to the left (-1), as what stands against a wall there. */
    Pen backed(int side) {
        return turned(-side * Math.PI / 2);
    }

    /** With its front to the right (1) or to the left (-1), as what is on the outside of a wall there. */
    Pen looking(int side) {
        return turned(side * Math.PI / 2);
    }

    /** Leaning: {@code right} tips it over to the right, {@code back} backwards, in radians. */
    Pen leaning(double right, double back) {
        double c = Math.cos(right);
        double s = Math.sin(right);
        Pen p = with(c, -s, 0, s, c, 0, 0, 0, 1);
        c = Math.cos(back);
        s = Math.sin(back);
        return p.with(1, 0, 0, 0, c, s, 0, -s, c);
    }

    /** The other way round, left for right. */
    Pen mirrored() {
        return with(-1, 0, 0, 0, 1, 0, 0, 0, 1);
    }

    /** New axes, given in this frame's: three numbers for each. */
    private Pen with(double... m) {
        double[] out = new double[9];
        for (int a = 0; a < 3; a++) {
            for (int k = 0; k < 3; k++) {
                out[a * 3 + k] = m[a * 3] * axes[k] + m[a * 3 + 1] * axes[3 + k] + m[a * 3 + 2] * axes[6 + k];
            }
        }
        return new Pen(on, grain, ox, oy, oz, out, over);
    }

    /** One that also draws over what was drawn before, but not over the ground. */
    Pen own() {
        return new Pen(on, grain, ox, oy, oz, axes, Over.OWN);
    }

    /** One that draws over everything. */
    Pen through() {
        return new Pen(on, grain, ox, oy, oz, axes, Over.ALL);
    }

    /** One whose grain is another's. */
    Pen grained(int other) {
        return new Pen(on, Dice.mix(grain + other), ox, oy, oz, axes, over);
    }

    /** Where a spot of it is in the world: x, y and z. */
    double[] world(double x, double y, double z) {
        return new double[]{ox + x * axes[0] + y * axes[3] + z * axes[6], oy + x * axes[1] + y * axes[4] + z * axes[7],
                oz + x * axes[2] + y * axes[5] + z * axes[8]};
    }

    /** Which way in the world something looks that looks {@code angle} from the front, round towards the right. */
    double facing(double angle) {
        double x = Math.sin(angle) * axes[0] - Math.cos(angle) * axes[6];
        double z = Math.sin(angle) * axes[2] - Math.cos(angle) * axes[8];
        return Math.atan2(z, x);
    }

    // ------------------------------------------------------------------ drawing

    /** Every cube whose middle is in a box, from the first corner up to but not including the second, painted. A rod is as thick as a cube, whichever way it runs. */
    void fill(double x0, double y0, double z0, double x1, double y1, double z1, Paint paint) {
        double wide = x1 - x0;
        double high = y1 - y0;
        double deep = z1 - z0;
        if (!square && (wide < ROD ? 1 : 0) + (high < ROD ? 1 : 0) + (deep < ROD ? 1 : 0) >= 2) {
            rod((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2, wide, high, deep, paint);
            return;
        }
        each(x0, y0, z0, x1, y1, z1, (cx, cy, cz, x, y, z) -> {
            VoxelType type = paint.at(x, y, z);
            if (type != null) {
                put(cx, cy, cz, type);
            }
        });
    }

    void fill(double x0, double y0, double z0, double x1, double y1, double z1, VoxelType type) {
        fill(x0, y0, z0, x1, y1, z1, Paint.of(type));
    }

    /** Along the middle of it: askew, the middles of the cubes could all lie beside something so thin, or it would come out in bits. */
    private void rod(double x, double y, double z, double wide, double high, double deep, Paint paint) {
        double far = Math.max(wide, Math.max(high, deep));
        int n = Math.max(1, (int) Math.round(far * 8));
        for (int k = 0; k < n; k++) {
            double t = ((k + 0.5) / n - 0.5) * far;
            double px = far == wide ? x + t : x;
            double py = far == wide || far != high ? y : y + t;
            double pz = far == wide || far == high ? z : z + t;
            VoxelType type = paint.at(px, py, pz);
            if (type != null) {
                dot(px, py, pz, type);
            }
        }
    }

    /**
     * Every whole block of the world whose middle is in a box, painted, over whatever is there. For a pool's edge, or what water comes up against where that is
     * seen: water isn't drawn in a block that has air in it as well, so there it has to end where whole blocks do.
     */
    void blocks(double x0, double y0, double z0, double x1, double y1, double z1, Paint paint) {
        double[] lo = {Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE};
        double[] hi = {-Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
        for (int k = 0; k < 8; k++) {
            double[] w = world((k & 1) == 0 ? x0 : x1, (k & 2) == 0 ? y0 : y1, (k & 4) == 0 ? z0 : z1);
            for (int a = 0; a < 3; a++) {
                lo[a] = Math.min(lo[a], w[a]);
                hi[a] = Math.max(hi[a], w[a]);
            }
        }
        for (int by = (int) Math.floor(lo[1]); by <= hi[1]; by++) {
            for (int bz = (int) Math.floor(lo[2]); bz <= hi[2]; bz++) {
                for (int bx = (int) Math.floor(lo[0]); bx <= hi[0]; bx++) {
                    double wx = bx + 0.5 - ox;
                    double wy = by + 0.5 - oy;
                    double wz = bz + 0.5 - oz;
                    double x = wx * axes[0] + wy * axes[1] + wz * axes[2];
                    double y = wx * axes[3] + wy * axes[4] + wz * axes[5];
                    double z = wx * axes[6] + wy * axes[7] + wz * axes[8];
                    VoxelType type = x >= x0 && x < x1 && y >= y0 && y < y1 && z >= z0 && z < z1 ? paint.at(x, y, z) : null;
                    for (int k = 0; k < 64 && type != null; k++) {
                        on.set(4 * bx + (k & 3), 4 * by + (k >> 4), 4 * bz + (k >> 2 & 3), type);
                    }
                }
            }
        }
    }

    /** Stops up where the water in a box would run out: a cube of it with open air beside or under it becomes what holds it. */
    void seal(double x0, double y0, double z0, double x1, double y1, double z1, Paint paint) {
        each(x0, y0, z0, x1, y1, z1, (cx, cy, cz, x, y, z) -> {
            if (VoxelType.isWater(on.at(cx, cy, cz)) && (on.at(cx + 1, cy, cz) == Canvas.AIR || on.at(cx - 1, cy, cz) == Canvas.AIR
                    || on.at(cx, cy, cz + 1) == Canvas.AIR || on.at(cx, cy, cz - 1) == Canvas.AIR || on.at(cx, cy - 1, cz) == Canvas.AIR)) {
                on.set(cx, cy, cz, paint.at(x, y, z));
            }
        });
    }

    /** Lets the water in a box run out: beside a block of it with open air there it falls, down to the first ground or water. */
    void spill(double x0, double y0, double z0, double x1, double y1, double z1) {
        blocks(x0, y0, z0, x1, y1, z1, (x, y, z) -> {
            double[] at = world(x, y, z);
            int cx = 4 * (int) Math.floor(at[0]);
            int cy = 4 * (int) Math.floor(at[1]);
            int cz = 4 * (int) Math.floor(at[2]);
            for (int side = 0; side < 4 && on.at(cx, cy, cz) == VoxelType.WATER.id(); side++) {
                int nx = cx + (side == 0 ? 4 : side == 1 ? -4 : 0);
                int nz = cz + (side == 2 ? 4 : side == 3 ? -4 : 0);
                for (int ny = cy; ny > cy - 4 * FALL && empty(nx, ny, nz); ny -= 4) {
                    for (int k = 0; k < 64; k++) {
                        on.set(nx + (k & 3), ny + (k >> 4), nz + (k >> 2 & 3), VoxelType.FALLING_WATER);
                    }
                }
            }
            return null;
        });
    }

    /** Whether there is nothing but air in a block, given its first cube. */
    private boolean empty(int cx, int cy, int cz) {
        for (int k = 0; k < 64; k++) {
            if (on.at(cx + (k & 3), cy + (k >> 4), cz + (k >> 2 & 3)) != Canvas.AIR) {
                return false;
            }
        }
        return true;
    }

    /** Says of a box that it is indoors. */
    void room(double x0, double y0, double z0, double x1, double y1, double z1) {
        each(x0, y0, z0, x1, y1, z1, (cx, cy, cz, x, y, z) -> on.room(cx, cy, cz));
    }

    /** Says of a box that somebody has to get through it: nothing grows or drifts in there. */
    void way(double x0, double y0, double z0, double x1, double y1, double z1) {
        each(x0, y0, z0, x1, y1, z1, (cx, cy, cz, x, y, z) -> on.way(cx, cy, cz));
    }

    /** Cuts back whatever grows in a box: leaves, vines, mushrooms. */
    void mow(double x0, double y0, double z0, double x1, double y1, double z1) {
        mow(x0, y0, z0, x1, y1, z1, (x, y, z) -> true);
    }

    /** The same for only some of that box. */
    void mow(double x0, double y0, double z0, double x1, double y1, double z1, Paint.Shape where) {
        each(x0, y0, z0, x1, y1, z1, (cx, cy, cz, x, y, z) -> {
            if (where.has(x, y, z) && VoxelType.isSolid(on.was(cx, cy, cz)) && on.at(cx, cy, cz) == on.was(cx, cy, cz) && on.open(cx, cy, cz)) {
                on.set(cx, cy, cz, VoxelType.AIR);
            }
        });
    }

    /** Takes away what was built in a box, where a shape says so, and leaves the ground. */
    void wipe(double x0, double y0, double z0, double x1, double y1, double z1, Paint.Shape shape) {
        each(x0, y0, z0, x1, y1, z1, (cx, cy, cz, x, y, z) -> {
            if (shape.has(x, y, z)) {
                on.clear(cx, cy, cz);
            }
        });
    }

    private void put(int cx, int cy, int cz, VoxelType type) {
        if (over == Over.ALL || on.open(cx, cy, cz) || over == Over.OWN && !on.bare(cx, cy, cz)) {
            on.set(cx, cy, cz, type);
        }
    }

    private interface Each {
        void cube(int cx, int cy, int cz, double x, double y, double z);
    }

    private void each(double x0, double y0, double z0, double x1, double y1, double z1, Each each) {
        double[] lo = {Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE};
        double[] hi = {-Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
        for (int k = 0; k < 8; k++) {
            double[] w = world((k & 1) == 0 ? x0 : x1, (k & 2) == 0 ? y0 : y1, (k & 4) == 0 ? z0 : z1);
            for (int a = 0; a < 3; a++) {
                lo[a] = Math.min(lo[a], w[a]);
                hi[a] = Math.max(hi[a], w[a]);
            }
        }
        int ax = Math.max(on.x0, Canvas.cube(lo[0] - 0.01));
        int ay = Math.max(on.y0, Canvas.cube(lo[1] - 0.01));
        int az = Math.max(on.z0, Canvas.cube(lo[2] - 0.01));
        int bx = Math.min(on.x1 - 1, Canvas.cube(hi[0] + 0.01));
        int by = Math.min(on.y1 - 1, Canvas.cube(hi[1] + 0.01));
        int bz = Math.min(on.z1 - 1, Canvas.cube(hi[2] + 0.01));
        for (int cy = ay; cy <= by; cy++) {
            double wy = (cy + 0.5) / 4 - oy;
            for (int cz = az; cz <= bz; cz++) {
                double wz = (cz + 0.5) / 4 - oz;
                for (int cx = ax; cx <= bx; cx++) {
                    double wx = (cx + 0.5) / 4 - ox;
                    double x = wx * axes[0] + wy * axes[1] + wz * axes[2];
                    double y = wx * axes[3] + wy * axes[4] + wz * axes[5];
                    double z = wx * axes[6] + wy * axes[7] + wz * axes[8];
                    if (x >= x0 - EDGE && x < x1 - EDGE && y >= y0 - EDGE && y < y1 - EDGE && z >= z0 - EDGE && z < z1 - EDGE) {
                        each.cube(cx, cy, cz, x, y, z);
                    }
                }
            }
        }
    }

    /** A round beam from one spot to another. */
    void beam(double x0, double y0, double z0, double x1, double y1, double z1, double radius, Paint paint) {
        beam(x0, y0, z0, radius, x1, y1, z1, radius, paint);
    }

    void beam(double x0, double y0, double z0, double x1, double y1, double z1, double radius, VoxelType type) {
        beam(x0, y0, z0, radius, x1, y1, z1, radius, Paint.of(type));
    }

    /** One that is thicker at one end. */
    void beam(double x0, double y0, double z0, double r0, double x1, double y1, double z1, double r1, Paint paint) {
        double r = Math.max(r0, r1);
        if (r < 0.2) {
            // Thinner than a cube: it would come out in bits.
            line(x0, y0, z0, x1, y1, z1, 0, paint);
            return;
        }
        double dx = x1 - x0;
        double dy = y1 - y0;
        double dz = z1 - z0;
        double l2 = Math.max(1e-6, dx * dx + dy * dy + dz * dz);
        fill(Math.min(x0, x1) - r, Math.min(y0, y1) - r, Math.min(z0, z1) - r, Math.max(x0, x1) + r, Math.max(y0, y1) + r, Math.max(z0, z1) + r,
                paint.in((x, y, z) -> {
                    double t = Math.clamp(((x - x0) * dx + (y - y0) * dy + (z - z0) * dz) / l2, 0.0, 1.0);
                    double ax = x - x0 - t * dx;
                    double ay = y - y0 - t * dy;
                    double az = z - z0 - t * dz;
                    double at = r0 + (r1 - r0) * t;
                    return ax * ax + ay * ay + az * az <= at * at;
                }));
    }

    /** One cube at a spot. */
    void dot(double x, double y, double z, VoxelType type) {
        double[] w = world(x, y, z);
        put(Canvas.cube(w[0]), Canvas.cube(w[1]), Canvas.cube(w[2]), type);
    }

    /** One cube of what was built there in another colour: nothing where it is open. */
    void mark(double x, double y, double z, VoxelType type) {
        double[] w = world(x, y, z);
        int cx = Canvas.cube(w[0]);
        int cy = Canvas.cube(w[1]);
        int cz = Canvas.cube(w[2]);
        if (!on.open(cx, cy, cz) && !on.bare(cx, cy, cz)) {
            on.set(cx, cy, cz, type);
        }
    }

    /** A line of single cubes, hanging through by {@code sag} in its middle: a rope, a pole, a chain. */
    void line(double x0, double y0, double z0, double x1, double y1, double z1, double sag, VoxelType type) {
        line(x0, y0, z0, x1, y1, z1, sag, Paint.of(type));
    }

    /** The paint is asked with how far along it is, in blocks, as x. */
    void line(double x0, double y0, double z0, double x1, double y1, double z1, double sag, Paint paint) {
        double long1 = Math.sqrt((x1 - x0) * (x1 - x0) + (y1 - y0) * (y1 - y0) + (z1 - z0) * (z1 - z0)) + 2 * sag;
        int n = Math.max(1, (int) Math.ceil(long1 * 8));
        for (int i = 0; i <= n; i++) {
            double t = i / (double) n;
            VoxelType type = paint.at(t * long1, 0, 0);
            if (type != null) {
                dot(x0 + (x1 - x0) * t, y0 + (y1 - y0) * t - sag * 4 * t * (1 - t), z0 + (z1 - z0) * t, type);
            }
        }
    }

    /**
     * A sheet of cloth or a skin of boards over four corners (a, b, c, d in turn round its edge), as thick as a cube, hanging through by
     * {@code sag} in its middle. The paint is asked with how far it is across (a to b) and down (a to d), in blocks.
     */
    void sheet(double[] a, double[] b, double[] c, double[] d, double sag, Paint paint) {
        double across = Math.max(apart(a, b), apart(d, c));
        double down = Math.max(apart(a, d), apart(b, c));
        int nu = Math.max(1, (int) Math.ceil(across * 7));
        int nv = Math.max(1, (int) Math.ceil(down * 7));
        for (int j = 0; j <= nv; j++) {
            double v = j / (double) nv;
            for (int i = 0; i <= nu; i++) {
                double u = i / (double) nu;
                VoxelType type = paint.at(u * across, v * down, 0);
                if (type == null) {
                    continue;
                }
                double[] p = new double[3];
                for (int k = 0; k < 3; k++) {
                    p[k] = (a[k] * (1 - u) + b[k] * u) * (1 - v) + (d[k] * (1 - u) + c[k] * u) * v;
                }
                dot(p[0], p[1] - sag * 16 * u * (1 - u) * v * (1 - v), p[2], type);
            }
        }
    }

    private static double apart(double[] a, double[] b) {
        return Math.sqrt((a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1]) + (a[2] - b[2]) * (a[2] - b[2]));
    }

    // ------------------------------------------------------------------ the ground

    /** How high the ground is at a spot, from this frame's own floor there, within some blocks up and down; NaN for none. */
    double ground(double x, double z, double up, double down) {
        double[] w = world(x, 0, z);
        return on.floor(w[0], w[2], w[1], up, down) - w[1];
    }

    double ground(double x, double z) {
        return ground(x, z, 3, 6);
    }

    /**
     * Something loose heaped on the ground (which need not be level) round a spot: stones, earth, silt. The paint is asked with how far it is from
     * the middle along the world's x and z, and how deep under its top (y).
     *
     * @param high at its middle, in blocks
     */
    void heap(double x, double z, double radius, double high, Paint paint) {
        double[] w = world(x, 0, z);
        int r = (int) Math.ceil(radius * 4);
        int mx = Canvas.cube(w[0]);
        int mz = Canvas.cube(w[2]);
        for (int dz = -r; dz <= r; dz++) {
            for (int dx = -r; dx <= r; dx++) {
                double px = (mx + dx + 0.5) / 4;
                double pz = (mz + dz + 0.5) / 4;
                double d = Math.hypot(px - w[0], pz - w[2]) / radius;
                if (d >= 1) {
                    continue;
                }
                double lumps = 0.45 + 1.1 * Dice.patch(grain, px * 1.3, 0, pz * 1.3);
                double top = high * (1 - d * d) * lumps;
                double from = on.floor(px, pz, w[1] + 0.1, high + 1, 4);
                if (Double.isNaN(from) || top < 0.12) {
                    continue;
                }
                int n = (int) Math.round(top * 4);
                int cy = Canvas.cube(from + 0.01);
                for (int k = 0; k < n; k++) {
                    VoxelType type = paint.at(px - w[0], (n - 1 - k) / 4.0, pz - w[2]);
                    if (type != null) {
                        put(mx + dx, cy + k, mz + dz, type);
                    }
                }
            }
        }
    }

    /** From 0 up to 1 for the cube a spot is in, always the same: specks. */
    double speck(double x, double y, double z) {
        return Dice.speck(grain, (int) Math.floor(x * 4), (int) Math.floor(y * 4), (int) Math.floor(z * 4));
    }

    /** From 0 to 1 in patches about {@code wide} blocks across: where the damp got in. */
    double patch(double x, double y, double z, double wide) {
        return Dice.patch(grain, x / wide, y / wide, z / wide);
    }
}
