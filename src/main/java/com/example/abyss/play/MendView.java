package com.example.abyss.play;

import com.badlogic.gdx.math.Vector3;
import com.example.abyss.item.Injuries;
import com.example.abyss.item.Injuries.Part;
import com.example.abyss.life.Marks;
import com.example.abyss.life.Puppet;
import com.example.abyss.life.Sculpt;
import com.example.abyss.life.Stage;

/**
 * Threads that mend: tiny cubes, pale and a few of them gold, that wind in on a part of the player's body and sink into it. A good many under
 * {@link Mender}'s hand, a few where Mending Thread sews. Where each is follows from the time.
 */
final class MendView {

    private static final int HANDS = 26;
    private static final int THREAD = 7;
    /** How many cubes the thread before their own eyes is, and how often it goes round a forearm. */
    private static final int ROUND = 150;
    private static final float TURNS = 6;
    /** Where the middle of each part is: to the left, up and ahead of the feet, in units; and how thick it is. */
    private static final float[][] AT = {{0, 52, 1, 6}, {0, 37, 2, 7.5f}, {8.9f, 30, 1, 3}, {-8.9f, 30, 1, 3}, {3.5f, 12, 1, 3.6f}, {-3.5f, 12, 1, 3.6f}};

    private final Play play;
    private final float[] pale = new float[4 * (ROUND + HANDS + 6 * THREAD + (TURN + RAGS * RAG) * SWATHES)];
    private final float[] gold = new float[4 * (ROUND + HANDS + 6 * THREAD)];
    /** Where thread goes that they see themselves, from their eyes: from one point to another; set for each frame. */
    float[] path;
    private int pales;
    private int golds;

    MendView(Play play) {
        this.play = play;
    }

    /**
     * @param x     where their feet are, from the camera
     * @param yaw   which way their body is turned, radians
     * @param third whether they are seen from outside; else their eyes are at (ex, ey, ez) from the camera, and thread goes along {@link #path}
     */
    void show(Stage stage, Marks marks, float x, float y, float z, float yaw, boolean third, float ex, float ey, float ez, double time, float open) {
        pales = golds = 0;
        float c = (float) Math.cos(yaw);
        float s = (float) Math.sin(yaw);
        Injuries hurt = play.own.injuries;
        for (Part p : Part.values()) {
            float left = hurt.thread(p);
            if (left > 0) {
                float[] a = AT[p.ordinal()];
                float u = Puppet.UNIT;
                wind(p.ordinal(), THREAD, x + (c * a[2] + s * a[0]) * u, y + a[1] * u, z + (s * a[2] - c * a[0]) * u, a[3] * u, 0.4f + 0.6f * left, time);
            }
        }
        float silk = play.prey == null ? 0 : play.prey.swathed();
        if (silk > 0.01f) {
            swathes(x, y, z, yaw, silk, third, time);
        }
        Mender m = play.mender;
        if (m.lies > 0 && m.part != null) {
            if (third) {
                float[] a = AT[m.part.ordinal()];
                float u = Puppet.UNIT;
                float ahead = m.part.leg() ? a[2] + 3 : a[2];
                wind(9, HANDS, x + (c * ahead + s * a[0]) * u, y + a[1] * u, z + (s * ahead - c * a[0]) * u, a[3] * u, m.lies, time);
            }
        }
        if (!third && path != null && m.at() != null) {
            if (m.at().arm()) {
                round(ex, ey, ez, m.wound(), m.lies > 0, time);
            } else {
                runs(ex, ey, ez, m.there(), time);
            }
        }
        path = null;
        if (pales > 0) {
            marks.thread(stage, pale, pales, false, open);
        }
        if (golds > 0) {
            marks.thread(stage, gold, golds, true, open);
        }
    }

    /** How many cubes one turn of silk round a body is, and how many turns there are when nothing of them is free. */
    private static final int TURN = 44;
    private static final int SWATHES = 17;

    /** How many loose ends a turn that has torn leaves, and how many cubes long one is. */
    private static final int RAGS = 3;
    private static final int RAG = 11;

    /**
     * Silk round and round somebody, each turn a little askew. As they work loose one turn after the other frays, stands off from them and tears; what is left of that hangs
     * from them and swings. Before their own eyes it stays below their chin.
     */
    private void swathes(float x, float y, float z, float yaw, float silk, boolean third, double time) {
        com.example.abyss.play.Prey p = play.prey;
        float laid = p.laid();
        float turned = laid > 0 ? (float) p.along() : yaw;
        float over = laid * laid * (3 - 2 * laid) * 0.95f;
        frame(x, y + p.slung() * over, z, turned, over, 0.5f * p.sway() * laid);
        float u = Puppet.UNIT;
        float holds = silk * SWATHES;
        int all = (int) Math.ceil(Math.max(p.most(), silk) * SWATHES);
        float works = Math.abs(p.sway());
        for (int turn = 0; turn < all; turn++) {
            // They are laid on here and there, not from one end to the other.
            float level = (turn * 7 % SWATHES + 0.5f) / SWATHES;
            float left = holds - turn; // what of it holds: below 0 it has torn, and up to 1 it is the one that gives
            float slips = third || laid > 0 ? 1.4f * p.sway() * (Sculpt.hash(turn, 6, 1) - 0.5f) : 0;
            float loose = 1 + 0.06f * works + (left < 1 ? 0.16f * (1 - Math.max(0, left)) : 0);
            boolean winds = p.most() <= silk + 0.001f; // more goes on: the last turn isn't all the way round yet
            float size = 1.15f + 0.4f * Sculpt.hash(turn, 1, 2);
            if (left > 0) {
                for (int i = 0; i < TURN; i++) {
                    if (winds ? i >= left * TURN : left < 1 && Sculpt.hash(turn, i, 9) > 0.45f + 0.55f * left) {
                        continue;
                    }
                    on(turn, level, 6.2832f * i / TURN, loose, slips);
                    if (third || laid > 0 && up < 43 || up < 47) {
                        cube(false, spot[0], spot[1], spot[2], size * (winds ? 1 : 0.55f + 0.45f * Math.min(1, left)));
                    }
                }
                continue;
            }
            for (int k = 0; k < RAGS; k++) {
                float a = 6.2832f * Sculpt.hash(turn, k, 12);
                int length = 4 + (int) ((RAG - 4) * Sculpt.hash(turn, k, 13));
                on(turn, level, a, 1.05f, 0);
                if (!third && up > 43) {
                    continue;
                }
                // It hangs straight down whichever way they lie, and swings with every twist.
                float swings = 0.25f * (float) Math.sin(time * (2 + turn % 3 * 0.4) + turn * 1.7 + k) + 0.7f * p.sway();
                float sx = spot[0];
                float sy = spot[1];
                float sz = spot[2];
                float dx = -(float) Math.sin(turned) * swings;
                float dz = (float) Math.cos(turned) * swings;
                float n = (float) Math.sqrt(1 + swings * swings);
                for (int i = 0; i < length; i++) {
                    float along = i * 1.15f * u / n;
                    float bend = (float) i / length;
                    cube(false, sx + dx * along * bend * 1.6f, sy - along, sz + dz * along * bend * 1.6f, size * (0.95f - 0.5f * bend));
                }
            }
        }
    }

    /** How somebody is held who has gone over backwards by a part of the way: set for a frame. */
    private final float[] feet = new float[3];
    private float sin;
    private float cos;
    private float back;
    private float upright;
    private float about;
    private float hips;
    private final float[] spot = new float[3];
    private float up;

    private void frame(float x, float y, float z, float yaw, float fallen, float writhes) {
        feet[0] = x;
        feet[1] = y;
        feet[2] = z;
        cos = (float) Math.cos(yaw);
        sin = (float) Math.sin(yaw);
        back = (float) Math.sin(fallen * 1.5f);
        upright = (float) Math.cos(fallen * 1.5f);
        about = writhes;
        hips = 28 - 24 * fallen;
    }

    /** Where a place on a turn round them is, from the camera: into {@link #spot}; and how far up it is of somebody who stands, into {@link #up}. */
    private void on(int turn, float level, float a, float loose, float slips) {
        up = 7 + level * 44 + 3.4f * (float) Math.sin(a + turn * 2.1f) * (Sculpt.hash(turn, 3, 5) - 0.2f) + slips;
        float wide = (up < 24 ? 7.6f : up < 46 ? 11.4f : 9) * loose;
        float deep = (up < 24 ? 5 : 6.4f) * loose;
        float s = wide * (float) Math.cos(a);
        float f = deep * (float) Math.sin(a) + 0.6f;
        float side = s * (float) Math.cos(about) + f * (float) Math.sin(about);
        float front = f * (float) Math.cos(about) - s * (float) Math.sin(about);
        float high = hips + (up - 28) * upright + front * back;
        float ahead = front * upright - (up - 28) * back;
        float u = Puppet.UNIT;
        spot[0] = feet[0] + (cos * ahead + sin * side) * u;
        spot[1] = feet[1] + high * u;
        spot[2] = feet[2] + (sin * ahead - cos * side) * u;
    }

    /** Thread round a forearm that lies before them: turn beside turn, as many as are wound by now. Under Mending Hands it creeps on and thins out again. */
    private void round(float ex, float ey, float ez, float wound, boolean creeps, double time) {
        float dx = path[3] - path[0];
        float dy = path[4] - path[1];
        float dz = path[5] - path[2];
        float n = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        // Two ways across the arm: level, and up.
        float ax = dz / (float) Math.hypot(dx, dz);
        float az = -dx / (float) Math.hypot(dx, dz);
        float bx = -dy / n * az;
        float by = (dx * -az + dz * ax) / n * -1;
        float bz = dy / n * ax;
        for (int i = 0; i < ROUND * wound; i++) {
            float f = i / (float) ROUND;
            float a = 6.2832f * (TURNS * f + (creeps ? (float) (time * 0.35 % 1) : 0));
            float q = 0.083f - 0.012f * f;
            float c = q * (float) Math.cos(a);
            float s = q * (float) Math.sin(a);
            float size = 0.36f;
            if (creeps) {
                float g = (float) ((f * 2 - time * 0.4) % 1);
                g = g < 0 ? g + 1 : g;
                size *= 0.35f + 0.9f * (float) Math.sin(Math.PI * g);
            }
            cube((int) (TURNS * f + 0.25f) % 3 == 1, ex + path[0] + dx * f + ax * c + bx * s, ey + path[1] + dy * f + by * s, ez + path[2] + dz * f + az * c + bz * s, size);
        }
    }

    /** Thread that runs from their hand to a part they don't see: three strands, wavering, each cube on its way there. */
    private void runs(float ex, float ey, float ez, float much, double time) {
        for (int k = 0; k < 3; k++) {
            for (int i = 0; i < 34; i++) {
                float f = (float) ((i / 34.0 + time * 0.22) % 1);
                float w = 0.045f * (float) Math.sin(Math.PI * Math.min(1, f * 1.6f));
                float a = f * 7 + k * 2.1f + (float) time * 0.7f;
                cube(k == 1, ex + path[0] + (path[3] - path[0]) * f + w * (float) Math.cos(a), ey + path[1] + (path[4] - path[1]) * f, ez + path[2] + (path[5] - path[2]) * f + w * (float) Math.sin(a), 0.36f * much);
            }
        }
    }

    private void cube(boolean mend, float x, float y, float z, float size) {
        float[] to = mend ? gold : pale;
        int o = 4 * (mend ? golds++ : pales++);
        to[o] = x;
        to[o + 1] = y;
        to[o + 2] = z;
        to[o + 3] = size;
    }

    /** Strands about a place: each a row of cubes that winds round it and closer. */
    private void wind(int salt, int n, float x, float y, float z, float thick, float much, double time) {
        for (int i = 0; i < n; i++) {
            int strand = i % 4;
            double turn = time / 2.4 + strand * 0.27 - i / 4 * 0.035;
            int nr = (int) Math.floor(turn);
            float f = (float) (turn - nr);
            float way = Sculpt.hash(strand, nr, salt) < 0.5f ? -1 : 1;
            float a = 6.2832f * Sculpt.hash(strand, nr, salt + 1) + way * f * 6.5f;
            float q = thick + 0.17f * (1 - f) * (1 - f);
            float up = (Sculpt.hash(strand, nr, salt + 2) - 0.5f) * thick * 2.4f + (f - 0.5f) * 0.12f * way;
            float size = 0.8f * much * (float) Math.sin(Math.PI * Math.pow(f, 0.7));
            boolean mend = strand == 1;
            float[] to = mend ? gold : pale;
            int o = 4 * (mend ? golds++ : pales++);
            to[o] = x + q * (float) Math.cos(a);
            to[o + 1] = y + up;
            to[o + 2] = z + q * (float) Math.sin(a);
            to[o + 3] = size;
        }
    }
}
