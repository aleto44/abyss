package com.example.abyss.mob;

import com.example.abyss.item.Loose;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Figure;
import com.example.abyss.life.Sculpt;
import com.example.abyss.life.Stage;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.World;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.gen.throat.ThroatGenerator;
import com.example.abyss.world.gen.throat.Weave;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.VoxelType;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The nets across the Throat, strand by strand ({@link Weave}), as whatever touches them feels them. A strand is there or it isn't: cut anywhere it parts from knot
 * to knot, and what is left of it hangs down. Spokes are dry and can be walked on; the spiral between them drags at whatever brushes it, and holds whatever falls into it or leans on it until it is cut. Whoever spun a
 * net knows of every tug at it. Nobody mends a net they have left, and so one after the other goes.
 */
final class Nets {

    static final int[] SILK = {0xe9efe9, 0xc9cfc6};
    /** The cubes of a strand stand out so much further than it is thick: what is nearer to its middle than that touches it. */
    private static final double TOUCHES = 0.14;
    /** Whoever comes down on a strand faster than this, in blocks a second, is caught at once. */
    private static final double LANDS = 5;
    /** For how long somebody has to pull with all they have until one fresh strand gives, in seconds. */
    private static final float TEARS = 6;
    /** From here on a net is old: its silk is dusty and brittle, and gives after so many seconds of pulling at it. */
    private static final float OLD = 0.4f;
    private static final float GIVES = 1.3f;
    /** For how many seconds an open flame has to be at a strand. */
    private static final float BURNS = 0.45f;

    /** Something that shook a net: where and when, and how hard. */
    record Tug(double x, double y, double z, double at, float how, Object by) {
    }

    /** What has hold of somebody: how many strands touch them, and how fast they stick to them, 0 to 1, where they are caught. */
    static final class Grip {
        int strands;
        float glue;
        boolean caught;
        /** How hard they have pulled at the strand that will give first, since they last touched any, and since the last tug. */
        float pulls;
        float works;
        float off;
        float tugs;
        float burns;
        boolean told;
        boolean gives;
    }

    /** A net as it is now: which strands are gone, as far as anybody has looked. */
    private static final class Now {
        final Weave weave;
        final BitSet gone = new BitSet();
        boolean known;
        int look;
        double parts = -1;

        Now(Weave w) {
            weave = w;
        }
    }

    /** What is left of a strand: it hangs from one knot, so long, and fell at some time. */
    private record Rag(float x, float y, float z, float dx, float dz, float length, double fell) {
    }

    private final Pit pit;
    private final List<Weave> all;
    private final Map<Weave, Now> nows = new IdentityHashMap<>();
    private final Map<Object, Grip> grips = new IdentityHashMap<>();
    private final List<Tug> tugs = new ArrayList<>();
    private final Map<Object, Double> fell = new IdentityHashMap<>();
    private final List<Rag> rags = new ArrayList<>();
    private final List<int[]> touched = new ArrayList<>();
    private World watched;
    private boolean own;

    Nets(Pit pit, long seed) {
        this.pit = pit;
        all = new ThroatGenerator(seed).nets();
    }

    /** Is told from now on when a block of a world changes. */
    void watch(World world) {
        if (world == null || watched == world) {
            return;
        }
        watched = world;
        world.watch(new World.Watcher() {
            @Override
            public void loaded(Chunk chunk) {
            }

            @Override
            public void changed(int x, int y, int z) {
                if (!own && y < ThroatGenerator.TOP && y > ThroatGenerator.BOTTOM && at(y) != null) {
                    touched.add(new int[]{x, y, z});
                }
            }
        });
    }

    /** The net at a height, or null for none near. */
    Weave at(double y) {
        for (Weave w : all) {
            if (y < w.highest() + 2 && y > w.lowest() - 2) {
                return w;
            }
        }
        return null;
    }

    /** The net whoever lives there spun. */
    Weave of(Home h) {
        Weave best = null;
        for (Weave w : all) {
            if (w.kept && (best == null || Math.abs(w.rim - h.y()) < Math.abs(best.rim - h.y()))) {
                best = w;
            }
        }
        return best;
    }

    private Now now(Weave w) {
        return nows.computeIfAbsent(w, Now::new);
    }

    // ------------------------------------------------------------------ which strands there are

    /** Whether there is silk at a place, to within a cube: 1 for some, 0 for none, -1 for rock or nothing known. */
    private int silk(double x, double y, double z) {
        boolean rock = false;
        for (int i = 0; i < 8; i++) {
            double px = x + (i & 1) * 0.25 - 0.125;
            double py = y + (i >> 1 & 1) * 0.25 - 0.125;
            double pz = z + (i >> 2) * 0.25 - 0.125;
            int bx = (int) Math.floor(px);
            int by = (int) Math.floor(py);
            int bz = (int) Math.floor(pz);
            int id = pit.world.getBlock(bx, by, bz);
            if (id == World.UNLOADED) {
                return -1;
            }
            if (id == VoxelType.FINE.ordinal()) {
                id = pit.world.getCube(bx, by, bz, FineBlocks.sub((int) ((px - bx) * 4), (int) ((py - by) * 4), (int) ((pz - bz) * 4)));
            }
            if (id == VoxelType.SILK.ordinal()) {
                return 1;
            }
            rock |= VoxelType.isSolid(id);
        }
        return rock ? -1 : 0;
    }

    /** How a strand is: 1 whole, 0 gone, -1 cut somewhere; whole as well if it is in the rock, and as it was made where nothing is loaded. */
    private int looks(Weave w, Weave.Strand s, double step) {
        int there = 0;
        int not = 0;
        double l = s.length();
        int n = Math.max(3, (int) Math.ceil(l / step));
        for (int i = 0; i < n; i++) {
            double u = (i + 0.5) / n;
            if (u * l < 0.4 || (1 - u) * l < 0.4) {
                continue; // the knots are others' as well
            }
            int k = silk(s.ax() + (s.bx() - s.ax()) * u, s.ay() + (s.by() - s.ay()) * u, s.az() + (s.bz() - s.az()) * u);
            there += k > 0 ? 1 : 0;
            not += k == 0 ? 1 : 0;
        }
        return there + not == 0 ? w.made(s) ? 1 : 0 : not == 0 ? 1 : there == 0 ? 0 : -1;
    }

    /** Whether a strand is there. */
    boolean there(Weave w, Weave.Strand s) {
        Now n = now(w);
        if (!n.known) {
            n.known = true;
            for (Weave.Strand o : w.all()) {
                n.gone.set(o.id(), !w.made(o));
            }
        }
        return !n.gone.get(s.id());
    }

    /** Looks over some of a net's strands again; all in all it knows of each every few seconds. */
    private void looksOver(Now n) {
        there(n.weave, n.weave.all()[0]);
        Weave.Strand[] a = n.weave.all();
        for (int i = 0; i < 24; i++) {
            Weave.Strand s = a[n.look++ % a.length];
            int k = looks(n.weave, s, 1.2);
            if (k < 0) {
                severs(n.weave, s);
            } else {
                n.gone.set(s.id(), k == 0);
            }
        }
    }

    /** Whether a strand of any kind is within half a step of a place. */
    boolean strand(double x, double y, double z) {
        return strand(x, y, z, 0.6, false) != null;
    }

    /** The nearest strand to a place that is there, up to so far off; or null. */
    private Weave.Strand strand(double x, double y, double z, double reach, boolean sticky) {
        Weave w = at(y);
        Weave.Strand best = null;
        double least = reach;
        for (Weave.Strand s : w == null ? List.<Weave.Strand>of() : w.about(x, z)) {
            double d = sticky && s.dry() ? reach : s.far(x, y, z);
            if (d < least && there(w, s)) {
                least = d;
                best = s;
            }
        }
        return best;
    }

    /** The nearest place on a strand that is there, for a foot; or null for none within reach. */
    double[] foothold(Weave w, double x, double y, double z, double reach) {
        Weave.Strand best = null;
        double least = reach;
        for (double ox = -Math.floor(reach / 2) * 2; ox <= reach; ox += 2) {
            for (double oz = -Math.floor(reach / 2) * 2; oz <= reach; oz += 2) {
                for (Weave.Strand s : w.about(x + ox, z + oz)) {
                    if (s != best) {
                        double d = s.far(x, y, z);
                        if (d < least && there(w, s)) {
                            least = d;
                            best = s;
                        }
                    }
                }
            }
        }
        if (best == null) {
            return null;
        }
        double u = best.along(x, y, z);
        return new double[]{best.ax() + (best.bx() - best.ax()) * u, best.ay() + (best.by() - best.ay()) * u + best.thick() * 0.6, best.az() + (best.bz() - best.az()) * u};
    }

    // ------------------------------------------------------------------ spinning, and coming apart

    /** Every block a strand passes through. */
    private static Set<Long> blocks(Weave.Strand s) {
        Set<Long> out = new HashSet<>();
        double l = s.length();
        for (double d = 0; ; d = Math.min(l, d + 0.2)) {
            double u = l < 1e-6 ? 0 : d / l;
            for (int i = 0; i < 8; i++) {
                double t = s.thick() + 0.1;
                out.add(key((int) Math.floor(s.ax() + (s.bx() - s.ax()) * u + ((i & 1) == 0 ? t : -t)), (int) Math.floor(s.ay() + (s.by() - s.ay()) * u + ((i & 2) == 0 ? t : -t)),
                        (int) Math.floor(s.az() + (s.bz() - s.az()) * u + ((i & 4) == 0 ? t : -t))));
            }
            if (d >= l) {
                return out;
            }
        }
    }

    private static long key(int x, int y, int z) {
        return (long) (x + 512) << 40 | (long) (z + 512) << 20 | (y + 100_000);
    }

    /** Puts a strand where it belongs, or takes it away; what else there is in those blocks stays. */
    private void changes(Weave w, Weave.Strand s, boolean put) {
        List<Weave.Strand> others = new ArrayList<>();
        if (!put) {
            for (Weave.Strand o : w.at(s, false)) {
                if (there(w, o)) {
                    others.add(o);
                }
            }
            for (Weave.Strand o : w.at(s, true)) {
                if (there(w, o)) {
                    others.add(o);
                }
            }
        }
        own = true;
        for (long k : blocks(s)) {
            int bx = (int) (k >> 40) - 512;
            int bz = (int) (k >> 20 & 0xFFFFF) - 512;
            int by = (int) (k & 0xFFFFF) - 100_000;
            int id = pit.world.getBlock(bx, by, bz);
            if (id != VoxelType.AIR.ordinal() && id != VoxelType.FINE.ordinal()) {
                continue;
            }
            byte[] cubes = new byte[FineBlocks.CUBES];
            boolean changed = false;
            boolean any = false;
            for (int cy = 0; cy < 4; cy++) {
                for (int cz = 0; cz < 4; cz++) {
                    for (int cx = 0; cx < 4; cx++) {
                        int sub = FineBlocks.sub(cx, cy, cz);
                        int c = Math.max(0, pit.world.getCube(bx, by, bz, sub));
                        double px = bx + (cx + 0.5) * 0.25;
                        double py = by + (cy + 0.5) * 0.25;
                        double pz = bz + (cz + 0.5) * 0.25;
                        if (put && c == VoxelType.AIR.ordinal() && s.far(px, py, pz) < s.thick()) {
                            c = VoxelType.SILK.ordinal();
                            changed = true;
                        } else if (!put && c == VoxelType.SILK.ordinal() && s.far(px, py, pz) < s.thick() + 0.03) {
                            boolean stays = false;
                            for (Weave.Strand o : others) {
                                stays |= o.far(px, py, pz) < o.thick();
                            }
                            if (!stays) {
                                c = VoxelType.AIR.ordinal();
                                changed = true;
                            }
                        }
                        any |= c != VoxelType.AIR.ordinal();
                        cubes[sub] = (byte) c;
                    }
                }
            }
            if (changed) {
                pit.keeper.weave(bx, by, bz, any ? cubes : null);
            }
        }
        own = false;
    }

    /** A new strand is fast at both ends. */
    void lays(Weave w, Weave.Strand s) {
        if (there(w, s)) {
            return;
        }
        changes(w, s, true);
        now(w).gone.clear(s.id());
        rags.removeIf(r -> s.far(r.x, r.y, r.z) < 0.3);
    }

    /** A strand parts: all of it goes, what it held up alone goes with it, and the ends swing down. */
    void severs(Weave w, Weave.Strand s) {
        severs(w, s, 3);
    }

    private void severs(Weave w, Weave.Strand s, int deep) {
        if (now(w).gone.get(s.id())) {
            changes(w, s, false);
            return;
        }
        there(w, s);
        now(w).gone.set(s.id());
        changes(w, s, false);
        float l = s.length();
        float dx = (s.bx() - s.ax()) / Math.max(0.1f, l);
        float dz = (s.bz() - s.az()) / Math.max(0.1f, l);
        float share = 0.35f + 0.3f * pit.random.nextFloat();
        rags.add(new Rag(s.ax(), s.ay(), s.az(), dx, dz, l * share, pit.age));
        rags.add(new Rag(s.bx(), s.by(), s.bz(), -dx, -dz, l * (1 - share), pit.age));
        double mx = (s.ax() + s.bx()) / 2;
        double my = (s.ay() + s.by()) / 2;
        double mz = (s.az() + s.bz()) / 2;
        pit.bits.burst(mx, my, mz, SILK, 5, 1.3f, pit.random);
        for (int end = 0; end < 2 && deep > 0; end++) {
            List<Weave.Strand> knot = w.at(s, end == 1);
            boolean held = false;
            for (Weave.Strand o : knot) {
                held |= o.spoke() && there(w, o);
            }
            if (!held) {
                for (Weave.Strand o : knot) {
                    if (there(w, o)) {
                        severs(w, o, deep - 1);
                    }
                }
            }
        }
    }

    /** An edge goes along a line: every strand on it is cut. How many. */
    int slashes(double x, double y, double z, double dx, double dy, double dz, double far) {
        int n = 0;
        for (double d = 0.15; d < far; d += 0.15) {
            double px = x + dx * d;
            double py = y + dy * d;
            double pz = z + dz * d;
            Weave w = at(py);
            if (w == null) {
                continue;
            }
            for (Weave.Strand s : w.about(px, pz)) {
                if (s.far(px, py, pz) < s.thick() + 0.1 && there(w, s)) {
                    severs(w, s);
                    pit.keeper.sound(Sound.NET_TWANG, px, py, pz, 0.8f, 1.25f + 0.2f * pit.random.nextFloat());
                    tug(px, py, pz, 0.9f, null);
                    n++;
                }
            }
        }
        return n;
    }

    /** What it spoils the net with is cut out of it: every strand within so far. */
    void clears(double x, double y, double z, double far) {
        Weave w = at(y);
        for (Weave.Strand s : w == null ? List.<Weave.Strand>of() : List.copyOf(w.about(x, z))) {
            if (!s.dry() && s.far(x, y, z) < far && there(w, s)) {
                severs(w, s);
            }
        }
    }

    /** What is most in need of being mended, for one who sits at a place: the next piece of a spiral that isn't done yet, or else the nearest gap. Null for none. */
    Weave.Strand wants(Weave w, double x, double z, Set<Integer> not) {
        Now n = now(w);
        Weave.Strand best = null;
        double least = Double.MAX_VALUE;
        there(w, w.all()[0]);
        for (int i = n.gone.nextSetBit(0); i >= 0; i = n.gone.nextSetBit(i + 1)) {
            Weave.Strand s = w.all()[i];
            if (not.contains(i) || s.spoke() && s.length() > 20) {
                continue; // out to the wall it goes only when it begins a net
            }
            // First what it stands on, and what is missing of the spiral turn by turn.
            double at = Math.hypot((s.ax() + s.bx()) / 2 - x, (s.az() + s.bz()) / 2 - z) + (s.spoke() ? -14 : s.dry() ? -6 : w.spun < 1 ? 400 * w.order(s) : 0);
            if (at < least && !Double.isNaN(at)) {
                least = at;
                best = s;
            }
        }
        return best;
    }

    /** How much of a net is there, 0 to 1. */
    float whole(Weave w) {
        there(w, w.all()[0]);
        return 1 - now(w).gone.cardinality() / (float) w.all().length;
    }

    /** Wind and time: now and then a strand parts by itself, more often in one that nobody mends. */
    private void wears(Now n) {
        if (n.parts < 0 || n.parts > pit.age + 200) {
            n.parts = pit.age + 20 + 50 * pit.random.nextDouble();
        }
        if (pit.age < n.parts) {
            return;
        }
        n.parts = pit.age + (n.weave.kept ? 60 : 45) + 60 * pit.random.nextDouble();
        if (whole(n.weave) < (n.weave.kept ? 0.3f : 0.12f)) {
            return;
        }
        for (int i = 0; i < 12; i++) {
            Weave.Strand s = n.weave.all()[pit.random.nextInt(n.weave.all().length)];
            if (there(n.weave, s) && !s.dry()) {
                severs(n.weave, s);
                pit.keeper.sound(Sound.NET_TWANG, s.ax(), s.ay(), s.az(), 0.35f, 0.8f);
                return;
            }
        }
    }

    // ------------------------------------------------------------------ those that fly there

    /** The net next to a height, or null for none so near. */
    private Weave next(double y, double near) {
        Weave best = null;
        for (Weave w : all) {
            double d = Math.abs(w.rim - w.sag / 2 - y);
            if (d < near && (best == null || d < Math.abs(best.rim - best.sag / 2 - y))) {
                best = w;
            }
        }
        return best;
    }

    /** How high a net is at a place; past its frame as high as that. */
    private static double level(Weave w, double x, double z) {
        double r = Math.hypot(x - w.x, z - w.z);
        return r <= Weave.FRAME ? w.high(x, z) : w.rim;
    }

    /** Whether a place is so near to a net that nobody with wings has any business there. */
    boolean beside(double x, double y, double z, double near) {
        Weave w = next(y, 40);
        return w != null && Math.hypot(x - w.x, z - w.z) < Weave.FRAME + near && Math.abs(y - level(w, x, z)) < near;
    }

    /** Whether a net is between two places, or right before the second. */
    boolean between(double ax, double ay, double az, double bx, double by, double bz, double near) {
        Weave w = next((ay + by) / 2, 60 + Math.abs(ay - by));
        if (w == null) {
            return false;
        }
        double from = Math.signum(ay - level(w, ax, az));
        int n = 2 + (int) (Deep.far(bx - ax, by - ay, bz - az) / 3);
        for (int i = 1; i <= n; i++) {
            double x = ax + (bx - ax) * i / n;
            double z = az + (bz - az) * i / n;
            if (Math.hypot(x - w.x, z - w.z) < Weave.FRAME + 2 && (ay + (by - ay) * i / n - level(w, x, z)) * from < near) {
                return true;
            }
        }
        return false;
    }

    /**
     * Where somebody with wings steers for who wants to get to a place and knows what a net is: over it or under it with room to spare, and to its other side only out by the wall,
     * between two of the lines that hold it. The place to make for goes into {@code out}; false if there is no net near.
     */
    boolean round(Deep m, double tx, double ty, double tz, double speed, double[] out) {
        Weave w = next(m.y, 46);
        if (w == null) {
            return false;
        }
        double here = level(w, m.x, m.z);
        double r = Math.hypot(m.x - w.x, m.z - w.z);
        double side = m.y >= here ? 1 : -1;
        double margin = 2.6 + m.room() + speed * 0.14;
        double there = level(w, tx, tz);
        boolean under = Math.hypot(tx - w.x, tz - w.z) < Weave.FRAME + 2;
        if ((ty - there) * side < 0 && !(under && Math.abs(ty - there) < margin + 4)) {
            double a = w.between(Math.atan2(m.z - w.z, m.x - w.x));
            tx = w.x + Math.cos(a) * (Weave.FRAME + 8);
            tz = w.z + Math.sin(a) * (Weave.FRAME + 8);
            ty = r < Weave.FRAME + 3 ? w.rim + side * (margin + 1) : w.rim - side * (margin + 6);
        } else if (under) {
            ty = side > 0 ? Math.max(ty, there + margin) : Math.min(ty, there - margin);
        }
        double dx = tx - m.x;
        double dy = ty - m.y;
        double dz = tz - m.z;
        double d = Math.max(0.02, Deep.far(dx, dy, dz));
        double flat = Math.hypot(dx, dz);
        double hx = flat > 0.5 ? dx / flat : Math.cos(m.yaw);
        double hz = flat > 0.5 ? dz / flat : Math.sin(m.yaw);
        double up = dy / d;
        double least = -1;
        double ahead = Math.min(flat + 2, 5 + speed * 1.6);
        for (double s = 1; s <= ahead; s += 2) {
            double px = m.x + hx * s;
            double pz = m.z + hz * s;
            if (Math.hypot(px - w.x, pz - w.z) < Weave.FRAME + 1) {
                least = Math.max(least, (level(w, px, pz) + side * margin - m.y) * side / Math.hypot(s, 2));
            }
        }
        if (up * side < least) {
            up = side * Math.min(least, 0.94);
        }
        double level = Math.sqrt(1 - up * up);
        d = Math.max(d, Math.min(4, Math.abs(up) * 8));
        out[0] = m.x + hx * level * d;
        out[1] = m.y + up * d;
        out[2] = m.z + hz * level * d;
        return true;
    }

    /** Whoever comes into it with their wings spread: what is fresh holds them, what is old tears, and one feather in it is a fright. */
    private void catches(Deep m) {
        boolean struck = m.struck;
        m.struck = false;
        Weave w = next(m.y, 20);
        if (w == null || Math.hypot(m.x - w.x, m.z - w.z) > Weave.FRAME + 2 || Math.abs(m.y - level(w, m.x, m.z)) > 3.2) {
            return;
        }
        double half = m.span() / 2;
        double lx = Math.sin(m.yaw) * half;
        double lz = -Math.cos(m.yaw) * half;
        double ly = -Math.sin(m.bank) * half;
        List<Weave.Strand> by = new ArrayList<>(4);
        boolean body = false;
        int n = Math.max(4, (int) (m.span() / 0.35));
        // All the way it came since the last look: at a stoop that is more than a strand is thick.
        double fast = Deep.far(m.vx, m.vy, m.vz);
        int steps = Math.clamp((int) Math.ceil(fast / 60 / 0.15), 1, 5);
        boolean spokes = Math.hypot(m.x - w.x, m.z - w.z) < Weave.FRAME - 2;
        boolean across = spokes && struck; // there is no rock out there
        int whole = n + 1 + n / 2; // from wing to wing, and from its beak to its tail
        for (int back = 0; back < steps; back++) {
            double ago = back / 60.0 / steps;
            for (int i = 0; i < whole; i++) {
                boolean wing = i <= n;
                double k = wing ? 2.0 * i / n - 1 : (4.0 * (i - n) / n - 1) * 0.45;
                double px = m.x + (wing ? lx : Math.cos(m.yaw) * half) * k - m.vx * ago;
                double py = m.y + (wing ? ly : 0) * k - m.vy * ago;
                double pz = m.z + (wing ? lz : Math.sin(m.yaw) * half) * k - m.vz * ago;
                for (Weave.Strand s : w.about(px, pz)) {
                    if (s.dry()) {
                        across |= spokes && Math.abs(k) < 0.7 && s.far(px, py, pz) < s.thick() + TOUCHES && there(w, s);
                    } else if (!by.contains(s) && s.far(px, py, pz) < s.thick() + TOUCHES + 0.08 && there(w, s)) {
                        by.add(s);
                        body |= Math.abs(k) < 0.7;
                    }
                }
            }
        }
        // A spoke is dry, but nobody that wide gets past one: it lies across it, and the rings beside it have it.
        body |= across;
        if (by.isEmpty() && !across || m.brushed > 0 && !body && by.size() < 2 && fast < 7) {
            return; // nothing, or the same feather once more as it backs off
        }
        pit.keeper.sound(Sound.NET_TWANG, m.x, m.y, m.z, 1, w.worn > OLD || m.weight() >= 4 ? 1.1f : 0.8f);
        tug(m.x, m.y, m.z, 1, m);
        if (w.worn > OLD || m.weight() >= 4) {
            for (Weave.Strand s : by) {
                severs(w, s);
            }
            m.vx *= 0.5f;
            m.vy *= 0.5f;
            m.vz *= 0.5f;
        } else if (body || by.size() > 1 || fast > 14 || m.brushed > 0 || m.dead || m.falls) {
            // All it touches from now on holds it as well.
            for (Weave.Strand s : w.about(m.x, m.z)) {
                if (!s.dry() && !by.contains(s) && s.far(m.x, m.y, m.z) < 1.6 && there(w, s)) {
                    by.add(s);
                }
            }
            m.snare = new Snare(m, w, by);
            return;
        } else {
            m.vx *= 0.4f;
            m.vz *= 0.4f;
            m.vy = (float) (Math.signum(m.y - level(w, m.x, m.z)) * 4);
        }
        m.careless = 0;
        m.brushed = 2;
    }

    // ------------------------------------------------------------------ who is in it

    void tick(float dt) {
        for (Weave w : all) {
            boolean near = false;
            for (Quarry q : pit.quarries) {
                near |= Math.abs(q.y() - w.rim) < 80 && Math.hypot(q.x(), q.z()) < 90;
            }
            if (near) {
                Now n = now(w);
                looksOver(n);
                wears(n);
            }
        }
        for (int[] b : touched) {
            Weave w = at(b[1]);
            for (Weave.Strand s : w == null ? List.<Weave.Strand>of() : List.copyOf(w.about(b[0] + 0.5, b[2] + 0.5))) {
                if (s.far(b[0] + 0.5, b[1] + 0.5, b[2] + 0.5) < 0.9 && there(w, s) && looks(w, s, 0.3) != 1) {
                    severs(w, s);
                    tug(b[0] + 0.5, b[1] + 0.5, b[2] + 0.5, 0.9f, null);
                    pit.keeper.sound(Sound.NET_TWANG, b[0], b[1], b[2], 0.8f, 1.3f);
                }
            }
        }
        touched.clear();
        for (Quarry q : pit.quarries) {
            holds(q, dt);
        }
        // A stone shakes it as well.
        for (Loose l : pit.keeper.lying()) {
            if (l.y < ThroatGenerator.TOP && l.y > ThroatGenerator.BOTTOM && !fell.containsKey(l) && strand(l.x, l.y, l.z, 0.55, false) != null) {
                fell.put(l, pit.age);
                tug(l.x, l.y, l.z, 1, l);
                pit.keeper.sound(Sound.NET_TWANG, l.x, l.y, l.z, 0.8f, 1.1f);
            }
        }
        for (Mob m : pit.mobs()) {
            if (m instanceof Deep d && d.snare == null && d.span() > 0 && !d.gone() && d.y < ThroatGenerator.TOP && d.y > ThroatGenerator.BOTTOM && (!d.rests() || d.dead)) {
                catches(d);
            }
            // Whatever has fallen into it, or was blown there.
            if (!(m instanceof Spinner) && m.y < ThroatGenerator.TOP && m.y > ThroatGenerator.BOTTOM && (m.falls || m.dead) && !(m instanceof Deep d && d.snare != null) && !fell.containsKey(m) && strand(m.x, m.y, m.z, 0.7, false) != null) {
                fell.put(m, pit.age);
                tug(m.x, m.y, m.z, 1, m);
            }
        }
        tugs.removeIf(s -> pit.age - s.at > 6 || s.at > pit.age);
        fell.values().removeIf(when -> pit.age - when > 90 || when > pit.age);
        rags.removeIf(r -> pit.age - r.fell > 240 || r.fell > pit.age);
        went.keySet().removeIf(o -> !pit.quarries.contains((Quarry) o));
        grips.keySet().removeIf(o -> !(o instanceof Quarry q) || !pit.quarries.contains(q));
    }

    /** A strand that touches somebody, and how much of a hold that gives it: 2 for one right across them, less for one that only brushes them or that they stand on. */
    private record Touch(Weave.Strand strand, double hold) {
    }

    /** How far the middle of a strand is from somebody's body, 0 for one that goes through it, and how high up that is; into {@code out}. */
    static void gap(Weave.Strand s, double x, double y, double z, double high, double[] out) {
        out[0] = 99;
        double l = s.length();
        double mid = s.along(x, y + high / 2, z) * l;
        for (double d = Math.max(0, mid - 1.6); ; d += 0.1) {
            double u = l < 1e-6 ? 0 : Math.min(l, d) / l;
            double px = s.ax() + (s.bx() - s.ax()) * u;
            double py = s.ay() + (s.by() - s.ay()) * u;
            double pz = s.az() + (s.bz() - s.az()) * u;
            double dy = py < y ? y - py : Math.max(0, py - y - high);
            double g = Deep.far(Math.max(0, Math.abs(px - x) - BODY), dy, Math.max(0, Math.abs(pz - z) - BODY));
            if (g < out[0]) {
                out[0] = g;
                out[1] = py - y;
            }
            if (d >= Math.min(l, mid + 1.6)) {
                return;
            }
        }
    }

    boolean sticks(double x, double y, double z) {
        Weave w = at(y + 0.6);
        double[] g = new double[2];
        for (Weave.Strand s : w == null ? List.<Weave.Strand>of() : w.about(x, z)) {
            gap(s, x, y, z, 1.8, g);
            if (!s.dry() && g[0] < 0.05 && g[1] > 0.2 && there(w, s)) {
                return true;
            }
        }
        return false;
    }

    /** Half as wide as somebody is. */
    private static final double BODY = 0.3;

    /** The strands of the spiral that touch somebody. Nothing sticks that is only near. */
    private List<Touch> on(Weave w, Quarry q) {
        List<Touch> out = new ArrayList<>(4);
        double[] g = new double[2];
        for (Weave.Strand s : w.about(q.x(), q.z())) {
            if (s.dry()) {
                continue;
            }
            gap(s, q.x(), q.y(), q.z(), q.height(), g);
            // Whoever is wound in is fast to the net, however thin what holds them has got.
            if (g[0] < s.thick() + TOUCHES + (q.swathed() > 0.3f ? 0.6 : 0) && there(w, s)) {
                out.add(new Touch(s, g[1] <= 0 ? 0.35 : g[0] < 0.05 ? 2 : 1));
            }
        }
        return out;
    }

    /** Where somebody was a tick ago, and how fast they went then, in blocks a second. */
    private final Map<Object, double[]> went = new IdentityHashMap<>();

    /** How fast somebody came here, before anything stopped them. */
    private double came(Quarry q, float dt) {
        double[] was = went.computeIfAbsent(q, k -> new double[]{q.x(), q.y(), q.z(), 0});
        double v = Deep.far(q.x() - was[0], q.y() - was[1], q.z() - was[2]) / Math.max(1e-3, dt);
        v = v > 90 ? 0 : v; // put there, not come there
        double came = Math.max(v, was[3]);
        was[0] = q.x();
        was[1] = q.y();
        was[2] = q.z();
        was[3] = v;
        return came;
    }

    private void holds(Quarry q, float dt) {
        double came = came(q, dt);
        Grip g = grips.get(q);
        Weave w = q.there() ? at(q.y() + 0.6) : null;
        List<Touch> by = w == null ? List.of() : on(w, q);
        if (by.isEmpty()) {
            if (g != null) {
                g.strands = 0;
                g.caught = false;
                g.off += dt;
                g.glue = Math.max(0, g.glue - dt * 0.45f); // threads of it still hang on them, and pull
                if (g.off > 3) {
                    grips.remove(q);
                }
            }
            if (w != null && strand(q.x(), q.y() - 0.1, q.z(), 0.7, false) != null && q.speed() > 0.5 && pit.random.nextFloat() < dt * 1.2f) {
                tug(q.x(), q.y(), q.z(), 0.5f, q); // steps on a dry one are felt as well
            }
            return;
        }
        boolean old = w.worn > OLD;
        if (g == null) {
            grips.put(q, g = new Grip());
        }
        boolean touches = g.strands == 0;
        double hold = 0;
        for (Touch t : by) {
            hold += t.hold;
        }
        g.off = 0;
        g.strands = by.size();
        boolean pulls = q.speed() > 0.1 || q.struggles() > 0.1f;
        if (touches && came > LANDS && old && came > 9) {
            for (Touch t : by) { // dusty and brittle: it only takes the speed out of a fall
                severs(w, t.strand);
            }
            tug(q.x(), q.y(), q.z(), 1, q);
            pit.keeper.sound(Sound.NET_TWANG, q.x(), q.y(), q.z(), 1, 1.1f);
            q.hauled(0, -3, 0, 1);
            q.notes("Old silk. It tears under you.");
            g.strands = 0;
            return;
        }
        if (touches) {
            pit.keeper.sound(Sound.NET_TWANG, q.x(), q.y(), q.z(), came > LANDS ? 1 : 0.35f, old ? 1.1f : came > LANDS ? 0.8f : 1.35f);
        }
        // A strand that is brushed only drags. Whoever falls into it, or goes on leaning on it, sticks.
        g.glue = came > LANDS && touches || q.swathed() > 0.3f ? 1 : Math.min(1, g.glue + dt * (float) hold * (old ? 0.5f : 1) * (pulls ? 0.42f : 0.24f));
        if (g.glue >= 1 && !g.caught) {
            g.caught = true;
            tug(q.x(), q.y(), q.z(), 1, q);
            pit.keeper.sound(Sound.NET_TWANG, q.x(), q.y(), q.z(), 1, old ? 1.1f : 0.8f);
            q.notes("It gives, and then it doesn't let go.");
        } else if (!g.caught && touches && !g.told) {
            q.notes("It clings to your sleeve. Don't lean on it.");
            g.told = true;
        }
        if (g.caught && q.way() == Quarry.Way.AIR) {
            pullsUp(q, by.getFirst().strand);
        }
        g.pulls += pulls ? dt : 0;
        if (old && g.pulls > GIVES) {
            g.pulls = 0;
            tears(w, q, by);
        } else if (!old && g.caught && g.pulls > 2.5f && !g.gives && q.swathed() < 0.3f) {
            g.gives = true;
            q.notes("The thin ones have you. Cut them, or twist, one way and then the other, until they give.");
        }
        // One who is wound in has that to get off first.
        if (g.caught && !old && q.swathed() < 0.35f) {
            g.works += dt * q.struggles();
            if (g.works > TEARS) {
                g.works = 0;
                tears(w, q, by);
            }
        }
        if (q.flame()) {
            double cp = Math.cos(q.pitch());
            double fx = q.x() + Math.cos(q.yaw()) * cp * 0.9;
            double fy = q.y() + q.height() * 0.8 + Math.sin(q.pitch()) * 1.1;
            double fz = q.z() + Math.sin(q.yaw()) * cp * 0.9;
            Weave.Strand s = strand(fx, fy, fz, 0.7, false);
            g.burns = s == null ? 0 : g.burns + dt;
            if (g.burns > BURNS) {
                g.burns = 0;
                severs(w, s);
                pit.bits.burst(fx, fy, fz, new int[]{0xffb35a, 0xff7a3a, 0x3a2a20}, 6, 1.4f, pit.random);
            }
        }
        g.tugs -= dt * (pulls ? 1 : 0.12f);
        if (g.tugs <= 0) {
            g.tugs = 0.9f;
            // Something that only brushes it is the wind, for all whoever sits there can tell.
            tug(q.x(), q.y(), q.z(), g.caught ? pulls ? 0.8f : 0.4f : 0.15f + 0.4f * g.glue, q);
            pit.keeper.sound(Sound.NET_TWANG, q.x(), q.y(), q.z(), g.caught ? pulls ? 0.6f : 0.25f : 0.2f, g.caught ? 1.1f : 1.4f);
        }
    }

    /** The strand that has the best hold of somebody gives. */
    private void tears(Weave w, Quarry q, List<Touch> by) {
        Touch most = by.getFirst();
        for (Touch t : by) {
            most = t.hold > most.hold ? t : most;
        }
        severs(w, most.strand);
        pit.keeper.sound(Sound.NET_TWANG, q.x(), q.y(), q.z(), 0.8f, 1.2f);
    }

    /** Who hangs in it doesn't fall any further, and is drawn up to the strand that has hold of them. */
    private void pullsUp(Quarry q, Weave.Strand s) {
        double u = s.along(q.x(), q.y() + 0.8, q.z());
        double tx = s.ax() + (s.bx() - s.ax()) * u;
        double ty = s.ay() + (s.by() - s.ay()) * u - 0.5; // it has them round the knees
        double tz = s.az() + (s.bz() - s.az()) * u;
        q.hauled((float) (tx - q.x()) * 2, (float) Math.clamp((ty - q.y()) * 4 + 0.7, -1.5, 3), (float) (tz - q.z()) * 2, 3);
    }

    void tug(double x, double y, double z, float how, Object by) {
        tugs.add(new Tug(x, y, z, pit.age, how, by));
    }

    /** The latest and hardest tug at a net, for whoever sits on it; null while it hangs still. */
    Tug felt(Weave net) {
        Tug best = null;
        for (Tug g : tugs) {
            if (g.y < net.highest() + 2 && g.y > net.lowest() - 2 && (best == null || g.how - 0.15 * (pit.age - g.at) > best.how - 0.15 * (pit.age - best.at))) {
                best = g;
            }
        }
        return best;
    }

    /** What has hold of somebody, or null. */
    Grip grip(Quarry q) {
        Grip g = grips.get(q);
        return g == null || g.off > 0 ? null : g;
    }

    /** How fast somebody gets on who is there, of how fast they would. */
    float pace(double x, double y, double z) {
        for (Map.Entry<Object, Grip> e : grips.entrySet()) {
            Quarry q = (Quarry) e.getKey();
            Grip g = e.getValue();
            if ((g.strands > 0 || g.glue > 0) && Math.abs(q.x() - x) + Math.abs(q.y() - y) + Math.abs(q.z() - z) < 0.6) {
                return g.caught ? g.strands > 2 ? 0.05f : g.strands > 1 ? 0.08f : 0.12f : g.strands > 0 ? 0.7f - 0.5f * g.glue : 1 - 0.45f * g.glue;
            }
        }
        return 1;
    }

    // ------------------------------------------------------------------ what hangs from it

    private static final int LINKS = 5;
    private static final Figure RAG = rag();
    private final Affine[] links = new Affine[LINKS];

    private static Figure rag() {
        Sculpt q = new Sculpt();
        for (int i = 0; i < LINKS; i++) {
            q.joint(0, -i * 6, 0);
            q.put(Sculpt.rod(0, -i * 6, 0, 0, -i * 6 - 6, 0, i == LINKS - 1 ? 0.45f : 0.6f), i % 2 == 0 ? 0xe9efe9 : 0xd9dfd6);
        }
        return q.finish(0.9f);
    }

    /** The loose ends that hang and sway from it, near enough to be made out. */
    void show(Stage stage, double cx, double cy, double cz) {
        Weave near = null;
        for (Weave w : all) {
            near = Math.abs(w.rim - cy) < 60 ? w : near;
        }
        if (near == null) {
            return;
        }
        for (Quarry q : pit.quarries) {
            if (q.laid() > 0.3f && grip(q) != null && Deep.far(q.x() - cx, q.y() - cy, q.z() - cz) < 60) {
                slings(stage, near, q, cx, cy, cz);
            }
        }
        for (Rag r : rags) {
            hangs(stage, r.x, r.y, r.z, r.dx, r.dz, Math.min(6, r.length), pit.age - r.fell, cx, cy, cz);
        }
        if (near.worn > 0.1f) {
            for (Weave.Strand s : near.all()) {
                if (s.id() % 3 == 0 && Math.abs(s.ax() - cx) < 45 && Math.abs(s.az() - cz) < 45 && !near.made(s) && !(near.spun < 1 && near.order(s) >= near.spun) && !there(near, s)) {
                    boolean held = false;
                    for (Weave.Strand o : near.at(s, false)) {
                        held |= there(near, o);
                    }
                    if (held) {
                        hangs(stage, s.ax(), s.ay(), s.az(), 1, 0, 1.2f + s.id() % 7 * 0.45f, 99, cx, cy, cz);
                    }
                }
            }
        }
    }

    /** What whoever lies bound in it hangs by: from all along them over to the strands on either side. One after the other parts as they work loose. */
    private void slings(Stage stage, Weave w, Quarry q, double cx, double cy, double cz) {
        double lx = Math.cos(q.along());
        double lz = Math.sin(q.along());
        for (int i = 0; i < SLINGS; i++) {
            float parts = (i * 5 % SLINGS + 0.5f) / SLINGS;
            if (q.swathed() < 0.15f + 0.8f * parts) {
                continue;
            }
            double side = i % 2 == 0 ? 1 : -1;
            double at = -0.36 + 1.16 * (i / 2) / (SLINGS / 2 - 1.0);
            double ax = q.x() + lx * at - lz * side * 0.22;
            double ay = q.y() + Quarry.LIES + 0.1;
            double az = q.z() + lz * at + lx * side * 0.22;
            double out = 1.5 + 0.7 * Sculpt.hash(i, 3, 8);
            double[] to = foothold(w, ax - lz * side * out + lx * (Sculpt.hash(i, 5, 2) - 0.5), ay, az + lx * side * out + lz * (Sculpt.hash(i, 5, 2) - 0.5), 1.9);
            if (to != null && Deep.far(to[0] - ax, to[1] - ay, to[2] - az) < 3.4) {
                double[] a = {ax - cx, ay - cy, az - cz};
                double[] b = {to[0] - cx, to[1] - cy, to[2] - cz};
                double[] by = {(a[0] + b[0]) / 2, (a[1] + b[1]) / 2 - 0.1, (a[2] + b[2]) / 2};
                cord(stage, a, by, b, 0.04f, 6);
            }
        }
    }

    private static final int SLINGS = 12;

    private void hangs(Stage stage, float x, float y, float z, float dx, float dz, float length, double since, double cx, double cy, double cz) {
        float px = (float) (x - cx);
        float py = (float) (y - cy);
        float pz = (float) (z - cz);
        float d2 = px * px + py * py + pz * pz;
        if (d2 > 50 * 50) {
            return;
        }
        // It comes down like anything on a line, and then goes with the wind.
        double down = 1 - Math.exp(-1.6 * since) * Math.cos(3.1 * since);
        float scale = length / (LINKS * 6);
        double t = pit.age * 0.9 + x * 0.7 + z * 0.4;
        Affine a = null;
        for (int i = 0; i < LINKS; i++) {
            Affine at = links[i] == null ? links[i] = new Affine() : links[i];
            if (a == null) {
                at.stand(px, py, pz, (float) Math.atan2(dz, dx), scale).pitch((float) (-(1 - down) * Math.PI / 2 + 0.22 * Math.sin(t)));
            } else {
                at.set(a).move(0, -6, 0).pitch((float) (0.16 * Math.sin(t - i * 0.7) + (1 - down) * 0.12)).roll((float) (0.12 * Math.sin(t * 0.8 - i * 0.9)));
            }
            a = at;
        }
        stage.add(RAG, RAG.colours(), Stage.lod((float) Math.sqrt(d2)), links, 1, px, py, pz, length);
    }

    private static final int[] FRESH = {0xf2f6f0};

    /** A thread that isn't pulled straight: from one place to another by way of a third it is drawn towards, all of them from the camera. */
    static void cord(Stage stage, double[] a, double[] by, double[] b, float thick, int pieces) {
        double x = a[0];
        double y = a[1];
        double z = a[2];
        for (int i = 1; i <= pieces; i++) {
            double u = i / (double) pieces;
            double k = (1 - u) * (1 - u);
            double l = 2 * u * (1 - u);
            double m = u * u;
            double nx = a[0] * k + by[0] * l + b[0] * m;
            double ny = a[1] * k + by[1] * l + b[1] * m;
            double nz = a[2] * k + by[2] * l + b[2] * m;
            thread(stage, x, y, z, nx, ny, nz, thick);
            x = nx;
            y = ny;
            z = nz;
        }
    }

    /** A thread that is drawn from one place to another, both from the camera. */
    static void thread(Stage stage, double ax, double ay, double az, double bx, double by, double bz, float thick) {
        double l = Math.max(0.01, Deep.far(bx - ax, by - ay, bz - az));
        float mx = (float) (ax + bx) / 2;
        float my = (float) (ay + by) / 2;
        float mz = (float) (az + bz) / 2;
        Affine a = Hold.basis(new Affine(), mx, my, mz, bx - ax, by - ay, bz - az, 0.1, 1, 0.05, thick);
        float k = (float) l / thick;
        a.cx *= k;
        a.cy *= k;
        a.cz *= k;
        stage.add(Bits.cube(), FRESH, 0, new Affine[]{a}, 1, mx, my, mz, (float) l);
    }
}
