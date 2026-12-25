package com.example.abyss.life;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds a {@link Figure} out of rounded solids, the way the design workshop's drawings were made: each solid is put
 * on the joint it moves with, in one shared space (y up, z forward), over what is there, only where something is, or
 * only where nothing is. Colours are plain RGB; one with {@link #glow} shines.
 */
public final class Sculpt {

    /** Whether a point is inside: not above 0. */
    public interface Solid {
        float at(float x, float y, float z);
    }

    /** The colour at a point, or {@link #NONE}. */
    public interface Paint {
        int at(float x, float y, float z);
    }

    /** Whether a point counts. */
    public interface Where {
        boolean at(float x, float y, float z);
    }

    public static final int NONE = -1;

    /** A solid and the box it lies in. */
    public record Form(Solid solid, float x0, float y0, float z0, float x1, float y1, float z1) {

        /** The part of it where something holds. */
        public Form where(Where w) {
            return new Form((x, y, z) -> solid.at(x, y, z) <= 0 && w.at(x, y, z) ? -1 : 1, x0, y0, z0, x1, y1, z1);
        }

        /** Its skin, so thick each way. */
        public Form shell(float t) {
            return new Form((x, y, z) -> Math.abs(solid.at(x, y, z)) - t, x0 - t, y0 - t, z0 - t, x1 + t, y1 + t, z1 + t);
        }
    }

    enum Mode {OVER, PAINT, FILL, CUT}

    record Put(int joint, Form form, Paint paint, Mode mode) {
    }

    final List<Put> puts = new ArrayList<>();
    /** Per joint: where it turns. */
    final List<float[]> joints = new ArrayList<>();
    private int on;

    /** A new joint at a point; what is put from now on moves with it. */
    public int joint(float x, float y, float z) {
        joints.add(new float[]{x, y, z});
        on = joints.size() - 1;
        return on;
    }

    /** How many joints it has so far. */
    int joints() {
        return joints.size();
    }

    /** What is put from now on moves with this joint. */
    public Sculpt on(int joint) {
        on = joint;
        return this;
    }

    public Sculpt put(Form f, int colour) {
        return add(f, (x, y, z) -> colour, Mode.OVER);
    }

    public Sculpt put(Form f, Paint paint) {
        return add(f, paint, Mode.OVER);
    }

    /** Colours what is there. */
    public Sculpt paint(Form f, int colour) {
        return add(f, (x, y, z) -> colour, Mode.PAINT);
    }

    /** Fills only what is empty. */
    public Sculpt fill(Form f, int colour) {
        return add(f, (x, y, z) -> colour, Mode.FILL);
    }

    public Sculpt paint(Form f, Paint paint) {
        return add(f, paint, Mode.PAINT);
    }

    /** Takes away what is there. */
    public Sculpt cut(Form f) {
        return add(f, (x, y, z) -> NONE, Mode.CUT);
    }

    private Sculpt add(Form f, Paint p, Mode mode) {
        puts.add(new Put(on, f, p, mode));
        return this;
    }

    /** @param cube the finest cube's edge, in the sculpture's units */
    public Figure finish(float cube) {
        return new Figure(this, cube);
    }

    /** A colour that shines by itself, from 0 to 1. */
    public static int glow(int rgb, float how) {
        return rgb | Math.round(how * 127) << 24;
    }

    // ------------------------------------------------------------------ solids

    public static Form ball(float x, float y, float z, float r) {
        return egg(x, y, z, r, r, r);
    }

    public static Form egg(float cx, float cy, float cz, float rx, float ry, float rz) {
        float least = Math.min(rx, Math.min(ry, rz));
        return new Form((x, y, z) -> {
            float a = (x - cx) / rx;
            float b = (y - cy) / ry;
            float c = (z - cz) / rz;
            return ((float) Math.sqrt(a * a + b * b + c * c) - 1) * least;
        }, cx - rx, cy - ry, cz - rz, cx + rx, cy + ry, cz + rz);
    }

    /** A rod with round ends, from one point to another, its radius going from ra to rb. */
    public static Form rod(float ax, float ay, float az, float bx, float by, float bz, float ra, float rb) {
        float dx = bx - ax;
        float dy = by - ay;
        float dz = bz - az;
        float dd = Math.max(1e-6f, dx * dx + dy * dy + dz * dz);
        float r = Math.max(ra, rb);
        return new Form((x, y, z) -> {
            float px = x - ax;
            float py = y - ay;
            float pz = z - az;
            float t = Math.clamp((px * dx + py * dy + pz * dz) / dd, 0f, 1f);
            px -= dx * t;
            py -= dy * t;
            pz -= dz * t;
            return (float) Math.sqrt(px * px + py * py + pz * pz) - ra - (rb - ra) * t;
        }, Math.min(ax, bx) - r, Math.min(ay, by) - r, Math.min(az, bz) - r, Math.max(ax, bx) + r, Math.max(ay, by) + r, Math.max(az, bz) + r);
    }

    public static Form rod(float ax, float ay, float az, float bx, float by, float bz, float r) {
        return rod(ax, ay, az, bx, by, bz, r, r);
    }

    public static Form box(float x0, float y0, float z0, float x1, float y1, float z1) {
        return new Form((x, y, z) -> x >= x0 && y >= y0 && z >= z0 && x <= x1 && y <= y1 && z <= z1 ? -1 : 1, x0, y0, z0, x1, y1, z1);
    }

    /** An upright cylinder. */
    public static Form disc(float cx, float cz, float r, float y0, float y1) {
        return box(cx - r, y0, cz - r, cx + r, y1, cz + r).where((x, y, z) -> (x - cx) * (x - cx) + (z - cz) * (z - cz) <= r * r);
    }

    /** Whatever holds inside a box. */
    public static Form field(float x0, float y0, float z0, float x1, float y1, float z1, Where w) {
        return new Form((x, y, z) -> w.at(x, y, z) ? -1 : 1, x0, y0, z0, x1, y1, z1);
    }

    /** From 0 to 1, the same for the same cell. */
    public static float hash(int x, int y, int z) {
        int h = x * 374761393 + y * 668265263 + z * 1274126177;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) >>> 8) / (float) (1 << 24);
    }

    /** Smooth noise from 0 to 1. */
    public static float noise(float x, float y, float z) {
        int xi = (int) Math.floor(x);
        int yi = (int) Math.floor(y);
        int zi = (int) Math.floor(z);
        float u = ease(x - xi);
        float v = ease(y - yi);
        float w = ease(z - zi);
        float r = 0;
        for (int k = 0; k < 8; k++) {
            r += ((k & 1) == 0 ? 1 - u : u) * ((k & 2) == 0 ? 1 - v : v) * ((k & 4) == 0 ? 1 - w : w)
                    * hash(xi + (k & 1), yi + (k >> 1 & 1), zi + (k >> 2));
        }
        return r;
    }

    private static float ease(float t) {
        return t * t * (3 - 2 * t);
    }
}
