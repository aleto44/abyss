package com.example.abyss.life;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

import static com.example.abyss.life.Sculpt.box;
import static com.example.abyss.life.Sculpt.disc;
import static com.example.abyss.life.Sculpt.rod;

/**
 * What blows have done to a body, whoever's it is: cuts, holes and bruises where they were made, dents in what is worn and cracks in what has grown, arrows that are
 * still in it, limbs that hang the wrong way, pieces that are gone, and the flat stumps where they were. It is drawn over the figure, which itself stays as it is; so any figure can be cut anywhere.
 */
public final class Flesh {

    static final int RED = 0x8f1d22, RED2 = 0x6e1318, DARK = 0x4a0c12, BONE = 0xe6dac2;
    /** As many cuts as show on somebody. */
    private static final int MOST = 14;

    /** How large the cubes of a cut are: half as large as those of a body, or it would be a slab. */
    private static final float FINE = Look.CUBE / 2;

    private static final Figure GASH = gash();
    private static final Figure HOLE = hole();
    // These are grey, and take the colour of what they are in.
    private static final Figure DENT = dent();
    private static final Figure SCRATCH = scratch();
    private static final Figure SPLIT = split();
    private static final Figure PUNCHED = punched();
    private static final Figure CRACK = crack();
    private static final Figure OPEN = open();
    private static final Figure TEAR = tear();
    private static final Figure BRUISE = bruise();
    private static final Figure STUMP = stump();
    /** Something was bitten out there. It isn't put on the figure like the others: the figure itself is without it ({@link Bitten}). */
    private static final Figure BITE = scratch();
    private static final Figure PEG = peg(14.6f);
    private static final Figure LONG_PEG = peg(26.6f);
    /** Half how wide a stump is as it was made. */
    static final float WIDE = 2.75f;
    private static final Affine[] ONE = {new Affine()};

    /** On which piece and where, as the figure was made; along what it runs, and which way out is; and how large. */
    private record Mark(Figure figure, int joint, float x, float y, float z, float[] along, float[] out, float size, int[] colours) {
        /** Whether it is in what somebody wears, and not in themselves. */
        boolean worn() {
            return figure == DENT || figure == SCRATCH || figure == SPLIT || figure == PUNCHED || figure == TEAR;
        }

        boolean near(Touch.Spot s, float within) {
            float dx = x - s.x();
            float dy = y - s.y();
            float dz = z - s.z();
            return joint == s.joint() && dx * dx + dy * dy + dz * dz < within * within;
        }
    }

    /** Something that flew there and is still in it: which way it went in, on that piece. */
    private static final class Stuck {
        final com.example.abyss.item.Item item;
        final int joint;
        final float x;
        final float y;
        final float z;
        final float[] way;
        /** Seconds until it works loose by its own weight, in whoever still moves. Something light stays. */
        float left;

        Stuck(com.example.abyss.item.Item item, int joint, float x, float y, float z, float[] way) {
            this.item = item;
            this.joint = joint;
            this.x = x;
            this.y = y;
            this.z = z;
            this.way = way;
            left = item.kind() == com.example.abyss.item.Kind.ARROW || item.kind() == com.example.abyss.item.Kind.KNIFE ? Float.POSITIVE_INFINITY : 3.5f;
        }
    }

    private final List<com.example.abyss.item.Item> loose = new ArrayList<>();

    private final List<Stuck> stuck = new ArrayList<>();
    /** Limbs that are broken, by their lower piece: which way that hangs, in radians. */
    private final java.util.Map<Integer, Float> bent = new java.util.TreeMap<>();

    private final List<Mark> marks = new ArrayList<>();
    private final BitSet gone = new BitSet();
    /** How bad each part is, by whatever number its owner gives it: 0 for fine, 1 hurt, 2 useless, 3 gone. */
    private final int[] levels = new int[16];
    /** Whether there is any cut to be seen. */
    public boolean marked() {
        return !marks.isEmpty();
    }

    /** Whether there is a mark of that sort on a piece: for checks. */
    boolean shows(Hide.Trace what, int joint) {
        return marks.stream().anyMatch(m -> m.joint == joint && m.figure == figure(what));
    }

    public boolean shows(Hide.Trace what) {
        return marks.stream().anyMatch(m -> m.figure == figure(what));
    }

    /** Whether a shell is broken open there, or a plate has come apart: what hits it there again goes in. */
    public boolean open(Touch.Spot s) {
        return marks.stream().anyMatch(m -> m.figure == OPEN && m.near(s, 5) || m.figure == SPLIT && m.near(s, 3.2f));
    }

    /** Whether it has a crack there already, and gives way with the next blow. */
    private boolean cracked(Touch.Spot s) {
        return marks.stream().anyMatch(m -> m.figure == CRACK && m.near(s, 8));
    }

    /** A limb broke: from now on its lower piece hangs that way. */
    public void breaks(int lower, float way) {
        if (!gone.get(lower)) {
            bent.putIfAbsent(lower, way);
        }
    }

    public boolean broken(int lower) {
        return bent.containsKey(lower);
    }

    /** Bends what is broken on a figure that was just posed: {@code goes} says which pieces hang on another, itself first. */
    public void bends(Affine[] at, java.util.function.IntFunction<int[]> goes) {
        for (java.util.Map.Entry<Integer, Float> e : bent.entrySet()) {
            Affine a = at[e.getKey()];
            float way = e.getValue();
            Affine was = new Affine().set(a);
            a.roll(way).pitch(-Math.abs(way) * 0.4f);
            float scale = (float) Math.sqrt(was.bx * was.bx + was.by * was.by + was.bz * was.bz);
            if (scale < 1e-6f) {
                continue;
            }
            for (int j : goes.apply(e.getKey())) {
                if (j != e.getKey()) {
                    at[j].along(was, a, scale);
                }
            }
        }
    }

    /** Something that flew there stays in it. */
    public void sticks(com.example.abyss.item.Item i, Touch.Spot s, Affine at, float wx, float wy, float wz) {
        if (stuck.size() >= 8) {
            loose.add(stuck.removeFirst().item);
        }
        stuck.add(new Stuck(i, s.joint(), s.x(), s.y(), s.z(), turned(at, wx, wy, wz)));
    }

    public int stuck() {
        return stuck.size();
    }

    /** Pulls out what is in it. */
    public List<com.example.abyss.item.Item> pulls() {
        List<com.example.abyss.item.Item> out = new ArrayList<>(loose);
        stuck.forEach(s -> out.add(s.item));
        stuck.clear();
        loose.clear();
        return out;
    }

    /** What fell out of it since: what is heavy works loose in whoever still moves, and what was in something that came off falls with it. */
    public List<com.example.abyss.item.Item> sheds(float dt, boolean moves) {
        if (stuck.isEmpty() && loose.isEmpty()) {
            return List.of();
        }
        stuck.removeIf(s -> {
            s.left -= moves ? dt : 0;
            return (s.left <= 0 || gone.get(s.joint)) && loose.add(s.item);
        });
        if (loose.isEmpty()) {
            return List.of();
        }
        List<com.example.abyss.item.Item> out = List.copyOf(loose);
        loose.clear();
        return out;
    }

    /** Whether they stand on a wooden leg where one is gone, because life goes on. */
    public boolean pegs;
    private final List<Mark> legs = new ArrayList<>();

    public int level(int part) {
        return levels[part];
    }

    public void level(int part, int to) {
        levels[part] = Math.max(levels[part], to);
    }

    public boolean gone(int joint) {
        return gone.get(joint);
    }

    /** Nothing is wrong with them any more. */
    public void heal() {
        marks.clear();
        gone.clear();
        legs.clear();
        stuck.clear();
        bent.clear();
        java.util.Arrays.fill(levels, 0);
        pegs = false;
    }

    /**
     * Their body is whole again, but what they wear keeps its marks for good.
     *
     * @return whether there are any
     */
    public boolean mends() {
        List<Mark> worn = marks.stream().filter(Mark::worn).toList();
        if (worn.size() < marks.size() || !gone.isEmpty() || !bent.isEmpty() || !stuck.isEmpty() || pegs) {
            heal();
            marks.addAll(worn);
        }
        java.util.Arrays.fill(levels, 0);
        return !marks.isEmpty();
    }

    /**
     * Leaves what a blow leaves where it met them. {@code at}: how that piece stands; {@code fresh}: 1 for the living, 0 for the long dead;
     * {@code tint}: what colour it is there, for a dent or a crack; {@code lies}: how wide it is there and which way is out, for what cracks ({@link Touch#lies}), or null.
     *
     * @return what it left: a shell that was cracked there already breaks open
     */
    public Hide.Trace mark(Cut c, Affine at, float fresh, int tint, float[] lies) {
        Hide.Trace what = c.answer.trace();
        Touch.Spot s = c.spot;
        if (what == Hide.Trace.CRACK && (cracked(s) || c.heavy && c.way == Cut.Way.AXE)) {
            what = Hide.Trace.OPEN;
            marks.removeIf(m -> m.figure == CRACK && m.near(s, 8));
        }
        Figure f = figure(what);
        if (f == null) {
            return what;
        }
        float[] out = turned(at, -c.lx, -c.ly, -c.lz);
        float[] along = turned(at, c.mx, c.my, c.mz);
        float size = c.heavy ? 1.25f : c.force <= 0.7f ? 0.7f : 1;
        if ((f == CRACK || f == OPEN) && lies != null) {
            size = Math.max(0.3f, Math.min(size, lies[0] / (f == CRACK ? 5.5f : 4.4f))); // it ends where the shell does
            if (lies[0] < 8) {
                out = new float[]{lies[1], lies[2], lies[3]}; // and goes round it, however it was hit
            }
        }
        boolean own = f == GASH || f == HOLE || f == BRUISE;
        Mark now = new Mark(f, s.joint(), s.x(), s.y(), s.z(), along, out, size, own ? colours(f, fresh) : tinted(f, tint));
        List<Mark> same = marks.stream().filter(m -> m.along != null && m.figure != BITE && m.worn() == now.worn()).toList();
        if (same.size() >= MOST) {
            if (now.worn()) {
                return what; // what they wear is battered all over, and none of that goes away
            }
            marks.remove(same.getFirst()); // the oldest, but never the end of what is gone
        }
        marks.add(now);
        return what;
    }

    private final List<Bitten.Bite> bites = new ArrayList<>();
    private Figure whole;
    private Figure bitten;
    private int[] own;
    private int[] raw;

    /**
     * Teeth close there, and what was between them is gone.
     *
     * @param blocks how far round the spot, in the world
     */
    public void bites(Cut c, Affine at, float blocks) {
        Touch.Spot s = c.spot;
        float r = blocks / Math.max(1e-4f, Wield.scale(at));
        c.bitten = true;
        c.chunk = blocks;
        float[] from = turned(at, -c.lx, -c.ly, -c.lz);
        // In it rather than on it: a mouth closes round something.
        float in = r * 0.25f;
        marks.add(new Mark(BITE, s.joint(), s.x() - from[0] * in, s.y() - from[1] * in, s.z() - from[2] * in, from, from, r, BITE.colours()));
        bitten = null;
    }

    /** How many times something was bitten out of it. */
    public int bitten() {
        return (int) marks.stream().filter(m -> m.figure == BITE).count();
    }

    /** Whether something else that was done to it is where it was bitten since, and so is gone. */
    private boolean eaten(Mark m) {
        return !bites.isEmpty() && m.along != null && bites.stream().anyMatch(b -> b.joint() == m.joint && Math.hypot(Math.hypot(b.x() - m.x, b.y() - m.y), b.z() - m.z) < b.r());
    }

    /** What is left of a figure: itself, if nothing was bitten out of it. */
    public Figure left(Figure f) {
        int n = bitten();
        if (n == 0) {
            bites.clear();
            whole = bitten = null;
            return f;
        }
        if (bitten == null || whole != f || bites.size() != n) {
            bites.clear();
            marks.stream().filter(m -> m.figure == BITE).forEach(m -> bites.add(new Bitten.Bite(m.joint, m.x, m.y, m.z, m.size, m.along)));
            whole = f;
            bitten = Bitten.of(f, bites);
        }
        return bitten;
    }

    /** The colours that go with that. */
    public int[] left(int[] colours) {
        if (bitten() == 0) {
            return colours;
        }
        if (own != colours) {
            own = colours;
            raw = Bitten.colours(colours);
        }
        return raw;
    }

    private static Figure figure(Hide.Trace what) {
        return switch (what) {
            case NONE -> null;
            case GASH -> GASH;
            case HOLE -> HOLE;
            case BRUISE -> BRUISE;
            case SCRATCH -> SCRATCH;
            case DENT -> DENT;
            case SPLIT -> SPLIT;
            case PUNCHED -> PUNCHED;
            case CRACK -> CRACK;
            case OPEN -> OPEN;
            case TEAR -> TEAR;
        };
    }

    /** What is grey in a mark takes the colour of what it is in: 0x80 is just that. What isn't grey stays as it is. */
    private static int[] tinted(Figure f, int tint) {
        int[] out = f.colours().clone();
        for (int i = 0; i < out.length; i++) {
            int r = out[i] >> 16 & 255;
            int g = out[i] >> 8 & 255;
            int b = out[i] & 255;
            if (r == g && g == b) {
                float k = r / 128f;
                out[i] = Math.min(255, Math.round((tint >> 16 & 255) * k)) << 16 | Math.min(255, Math.round((tint >> 8 & 255) * k)) << 8 | Math.min(255, Math.round((tint & 255) * k));
            }
        }
        return out;
    }

    /**
     * Pieces are gone from now on, and what is left ends flat.
     *
     * @param on   the piece that stays, and where on it the cut is
     * @param wide half how thick it is there
     * @param away the way from the stump to what is gone, on the figure as it was made
     */
    public void sever(int[] pieces, int on, float[] at, float wide, float[] away, boolean leg, float fresh) {
        for (int j : pieces) {
            gone.set(j);
        }
        stuck.removeIf(m -> gone.get(m.joint));
        bent.keySet().removeIf(gone::get);
        marks.removeIf(m -> gone.get(m.joint) || m.joint == on && m.along == null && Math.abs(m.x - at[0]) + Math.abs(m.y - at[1]) + Math.abs(m.z - at[2]) < 0.1f);
        marks.add(new Mark(STUMP, on, at[0], at[1], at[2], null, away, wide / WIDE, colours(STUMP, fresh)));
        if (leg) {
            Figure peg = at[1] > 20 ? LONG_PEG : PEG;
            legs.removeIf(m -> m.x * at[0] > 0); // one to a side
            legs.add(new Mark(peg, on, at[0], at[1], at[2], null, away, 1, peg.colours()));
        }
    }

    /** The arms and legs somebody has lost, on a figure of theirs, and nothing else: from the elbow and the knee on. */
    public static Flesh lost(Figure f, com.example.abyss.item.Injuries i) {
        Flesh out = null;
        for (com.example.abyss.item.Injuries.Part p : com.example.abyss.item.Injuries.Part.values()) {
            if (!i.gone(p)) {
                continue;
            }
            out = out == null ? new Flesh() : out;
            boolean left = p == com.example.abyss.item.Injuries.Part.LEFT_ARM || p == com.example.abyss.item.Injuries.Part.LEFT_LEG;
            int[] pieces = p.arm() ? new int[]{left ? Look.ELBOW_L : Look.ELBOW_R}
                    : left ? new int[]{Look.KNEE_L, Look.FOOT_L, Look.CALF_L, Look.SHIN_L} : new int[]{Look.KNEE_R, Look.FOOT_R, Look.CALF_R, Look.SHIN_R};
            float[] at = f.pivot(pieces[0]);
            int on = p.arm() ? left ? Look.SHOULDER_L : Look.SHOULDER_R : left ? Look.HIP_L : Look.HIP_R;
            out.sever(pieces, on, new float[]{at[0], at[1], at[2]}, Touch.stump(f, pieces[0], p.arm()), p.arm() ? new float[]{(left ? 1 : -1) * 0.07f, -0.99f, 0.12f} : new float[]{0, -1, 0}, false, i.bound(p) ? 0 : 1);
            out.level(p.ordinal(), 3);
        }
        return out;
    }

    // ------------------------------------------------------------------ keeping

    private static final Figure[] KEPT = {GASH, HOLE, DENT, SCRATCH, SPLIT, PUNCHED, CRACK, OPEN, TEAR, BRUISE, STUMP, PEG, LONG_PEG, BITE};

    /** All of it, for a save. */
    public void write(java.io.DataOutput out) throws java.io.IOException {
        for (int l : levels) {
            out.writeByte(l);
        }
        out.writeLong(gone.isEmpty() ? 0 : gone.toLongArray()[0]);
        out.writeByte(bent.size());
        for (java.util.Map.Entry<Integer, Float> e : bent.entrySet()) {
            out.writeByte(e.getKey());
            out.writeFloat(e.getValue());
        }
        out.writeByte(stuck.size());
        for (Stuck s : stuck) {
            out.writeUTF(s.item.kind().name());
            out.writeUTF(s.item.owner());
            out.writeByte(s.joint);
            for (float v : new float[]{s.x, s.y, s.z, s.way[0], s.way[1], s.way[2]}) {
                out.writeFloat(v);
            }
        }
        write(out, marks);
        write(out, legs);
    }

    private static void write(java.io.DataOutput out, List<Mark> marks) throws java.io.IOException {
        out.writeByte(marks.size());
        for (Mark m : marks) {
            out.writeByte(java.util.Arrays.asList(KEPT).indexOf(m.figure));
            out.writeByte(m.joint);
            out.writeBoolean(m.along != null);
            float[] a = m.along == null ? new float[3] : m.along;
            for (float v : new float[]{m.x, m.y, m.z, a[0], a[1], a[2], m.out[0], m.out[1], m.out[2], m.size}) {
                out.writeFloat(v);
            }
            out.writeByte(m.colours.length);
            for (int c : m.colours) {
                out.writeInt(c);
            }
        }
    }

    public static Flesh read(java.io.DataInput in) throws java.io.IOException {
        Flesh f = new Flesh();
        for (int i = 0; i < f.levels.length; i++) {
            f.levels[i] = in.readByte();
        }
        f.gone.or(BitSet.valueOf(new long[]{in.readLong()}));
        for (int n = in.readUnsignedByte(); n > 0; n--) {
            f.bent.put(in.readUnsignedByte(), in.readFloat());
        }
        for (int n = in.readUnsignedByte(); n > 0; n--) {
            com.example.abyss.item.Kind k = com.example.abyss.item.Kind.named(in.readUTF());
            String owner = in.readUTF();
            Stuck s = new Stuck(new com.example.abyss.item.Item(k == null ? com.example.abyss.item.Kind.ARROW : k, 1, owner), in.readUnsignedByte(), in.readFloat(), in.readFloat(), in.readFloat(), new float[]{in.readFloat(), in.readFloat(), in.readFloat()});
            if (k != null) {
                f.stuck.add(s);
            }
        }
        read(in, f.marks);
        read(in, f.legs);
        return f;
    }

    private static void read(java.io.DataInput in, List<Mark> marks) throws java.io.IOException {
        for (int n = in.readUnsignedByte(); n > 0; n--) {
            Figure f = KEPT[in.readUnsignedByte()];
            int joint = in.readUnsignedByte();
            boolean runs = in.readBoolean();
            float[] v = new float[10];
            for (int i = 0; i < v.length; i++) {
                v[i] = in.readFloat();
            }
            int[] colours = new int[in.readUnsignedByte()];
            for (int i = 0; i < colours.length; i++) {
                colours[i] = in.readInt();
            }
            marks.add(new Mark(f, joint, v[0], v[1], v[2], runs ? new float[]{v[3], v[4], v[5]} : null, new float[]{v[6], v[7], v[8]}, v[9], colours.length == f.colours().length ? colours : f.colours()));
        }
    }

    /** Takes away what is gone from a figure that was just posed. */
    public void hide(Affine[] at) {
        for (int j = gone.nextSetBit(0); j >= 0; j = gone.nextSetBit(j + 1)) {
            at[j].hide();
        }
    }

    /** Puts the marks on it. {@code x, y, z}: where it is from the camera. */
    public void show(Stage stage, Figure f, Affine[] at, int lod, float open, float x, float y, float z) {
        if (lod > 1) {
            return;
        }
        for (Mark m : marks) {
            if (m.figure != BITE && !eaten(m)) {
                show(stage, f, at, m, lod, open, x, y, z);
            }
        }
        for (Stuck m : stuck) {
            // By its point, so far in.
            com.example.abyss.item.Kind kind = m.item.kind();
            Things.Thing t = Things.of(kind);
            float[] p = f.pivot(m.joint);
            Affine a = ONE[0].set(Cloth.near(at[m.joint], m.x, m.y, m.z)).move(m.x - p[0], m.y - p[1], m.z - p[2]);
            boolean up = t.y1() - t.y0() > t.z1() - t.z0();
            float[] q = t.figure().pivot(0);
            if (Weapon.of(kind).flies != Weapon.Flies.STRAIGHT && Weapon.of(kind).way(false) == Cut.Way.AXE) {
                // By its edge: the head is in, and the haft hangs out and down.
                Wield.set(a, new float[]{a.bx, a.by, a.bz}, turned(a, m.way[0], m.way[1], m.way[2]), Wield.scale(a));
                a.pitch(0.45f);
                a.move(0, 4 - (t.y1() - q[1]), 2.5f - (t.z1() - q[2]));
                stage.add(t.figure(), t.figure().colours(), lod, ONE, open, x, y, z, 2);
                continue;
            }
            a.swing(0, up ? 1 : 0, up ? 0 : 1, m.way[0], m.way[1], m.way[2]);
            float deep = kind == com.example.abyss.item.Kind.ARROW ? 4.5f : 6;
            a.move(0, up ? deep - (t.y1() - q[1]) : 0, up ? 0 : deep - (t.z1() - q[2]));
            stage.add(t.figure(), t.figure().colours(), lod, ONE, open, x, y, z, 2);
        }
        if (pegs) {
            for (Mark m : legs) {
                show(stage, f, at, m, lod, open, x, y, z);
            }
        }
    }

    private static void show(Stage stage, Figure f, Affine[] at, Mark m, int lod, float open, float x, float y, float z) {
        float[] p = f.pivot(m.joint);
        Affine a = ONE[0].set(Cloth.near(at[m.joint], m.x, m.y, m.z)).move(m.x - p[0], m.y - p[1], m.z - p[2]);
        if (m.along == null) {
            a.swing(0, 1, 0, m.out[0], m.out[1], m.out[2]);
        } else {
            turn(a, m.along, m.out);
        }
        a.scale(m.size);
        stage.add(m.figure, m.colours, lod, ONE, open, x, y, z, 1.5f);
    }

    /** Blood that has dried is brown, and there is less and less of it in the dead. */
    static int[] colours(Figure f, float fresh) {
        int[] c = f.colours();
        if (fresh >= 1) {
            return c;
        }
        int[] out = new int[c.length];
        for (int i = 0; i < c.length; i++) {
            int r = c[i] >> 16 & 255;
            int g = c[i] >> 8 & 255;
            int b = c[i] & 255;
            boolean bone = g > 150;
            float k = bone ? 0 : 1 - fresh;
            out[i] = c[i] & 0xFF000000 | Math.round(r + (r * 0.62f - r) * k) << 16 | Math.round(g + (r * 0.24f - g) * k) << 8 | Math.round(b + (r * 0.2f - b) * k);
        }
        return out;
    }

    /** What a cut end looks like, for what came off as well. */
    static Figure end() {
        return STUMP;
    }

    /** Turns something so that its x runs along one way and its z comes out another. */
    private static void turn(Affine a, float[] along, float[] out) {
        float dot = along[0] * out[0] + along[1] * out[1] + along[2] * out[2];
        float xx = along[0] - dot * out[0];
        float xy = along[1] - dot * out[1];
        float xz = along[2] - dot * out[2];
        float n = (float) Math.sqrt(xx * xx + xy * xy + xz * xz);
        if (n < 1e-3f) {
            xx = 1;
            xy = xz = 0;
            n = 1;
        }
        a.swing(0, 0, 1, out[0], out[1], out[2]);
        // Where that has put x, and how far round it has still to go.
        float h = 1 + out[2];
        float[] x0 = h < 1e-3f ? new float[]{-1, 0, 0} : new float[]{1 - out[0] * out[0] / h, -out[0] * out[1] / h, -out[0]};
        float[] y0 = {out[1] * x0[2] - out[2] * x0[1], out[2] * x0[0] - out[0] * x0[2], out[0] * x0[1] - out[1] * x0[0]};
        float c = (xx * x0[0] + xy * x0[1] + xz * x0[2]) / n;
        float s = (xx * y0[0] + xy * y0[1] + xz * y0[2]) / n;
        a.roll((float) Math.atan2(s, c));
    }

    /** A way in the world, of length one, in a piece's own space. */
    static float[] turned(Affine a, float x, float y, float z) {
        float[] v = {a.ax * x + a.ay * y + a.az * z, a.bx * x + a.by * y + a.bz * z, a.cx * x + a.cy * y + a.cz * z};
        float n = Math.max(1e-6f, (float) Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]));
        v[0] /= n;
        v[1] /= n;
        v[2] /= n;
        return v;
    }

    // ------------------------------------------------------------------ what they look like

    /** A thin line that goes in, and follows what is round: its ends run out under the skin. */
    private static Figure gash() {
        Sculpt q = new Sculpt();
        q.joint(0, 0, 0);
        q.put(new Sculpt.Form((x, y, z) -> Math.max(Math.abs(y) - 0.42f * (1 - x * x / 17), z - 0.2f + x * x * 0.045f), -4.1f, -0.6f, -1.5f, 4.1f, 0.6f, 0.3f),
                (x, y, z) -> Math.abs(y) < 0.2f && Math.abs(x) < 2.6f ? DARK : Sculpt.noise(x * 2, y * 2, z) > 0.55f ? RED2 : RED);
        // It has run down a little, in two places.
        q.put(box(-1.2f, -1.9f, -1, -0.9f, -0.2f, 0.12f), RED2);
        q.put(box(0.7f, -1.2f, -1, 1, -0.2f, 0.14f), RED2);
        return q.finish(FINE);
    }

    private static Figure hole() {
        Sculpt q = new Sculpt();
        q.joint(0, 0, 0);
        q.put(box(-0.9f, -0.9f, -1.5f, 0.9f, 0.9f, 0.18f).where((x, y, z) -> x * x * 2.2f + y * y < 0.7f), (x, y, z) -> x * x * 2.2f + y * y < 0.25f ? DARK : RED);
        q.put(box(-0.16f, -2.5f, -1, 0.16f, -0.6f, 0.12f), RED2);
        return q.finish(FINE);
    }

    private static int grey(double how) {
        int v = (int) Math.clamp(how * 128, 0, 255);
        return v << 16 | v << 8 | v;
    }

    /** Where a hammer met iron: it has gone in, and stands up round that. */
    private static Figure dent() {
        Sculpt q = new Sculpt();
        q.joint(0, 0, 0);
        q.put(Sculpt.field(-3.4f, -3.4f, -1.2f, 3.4f, 3.4f, 0.75f, (x, y, z) -> {
            float r = (float) Math.hypot(x, y * 1.08f) + 0.5f * (Sculpt.noise(x, y, 4) - 0.5f);
            return r < 3.2f && z < (r > 1.9f ? 0.5f - Math.abs(r - 2.5f) * 0.5f : 0.14f);
        }), (x, y, z) -> {
            float r = (float) Math.hypot(x, y * 1.08f);
            return r < 1.2f ? grey(0.34) : r < 1.95f ? grey(y > 0 ? 0.42 : 0.6) : grey(y > 0 ? 1.3 : 0.92);
        });
        return q.finish(FINE);
    }

    /** All an edge leaves on iron: a bright line. */
    private static Figure scratch() {
        Sculpt q = new Sculpt();
        q.joint(0, 0, 0);
        q.put(box(-3.4f, -0.17f, -1, 3.4f, 0.17f, 0.16f), (x, y, z) -> grey(Math.abs(x) > 2.4f ? 1.25 : 1.6));
        return q.finish(FINE);
    }

    /** An axe that went through iron: a slit with its lips bent in and out, and red in it. */
    private static Figure split() {
        Sculpt q = new Sculpt();
        q.joint(0, 0, 0);
        q.put(Sculpt.field(-4.2f, -1.4f, -1.2f, 4.2f, 1.4f, 0.8f, (x, y, z) -> {
            float w = 0.55f * (1 - x * x / 18);
            return Math.abs(y) < w ? z < 0.1f : Math.abs(y) < w + 0.6f && z < 0.5f - x * x * 0.03f;
        }), (x, y, z) -> Math.abs(y) < 0.55f * (1 - x * x / 18) ? Math.abs(x) < 2.4f ? DARK : grey(0.25) : grey(y > 0 ? 1.45 : 0.7));
        return q.finish(FINE);
    }

    private static Figure punched() {
        Sculpt q = new Sculpt();
        q.joint(0, 0, 0);
        q.put(Sculpt.field(-1.8f, -1.8f, -1.2f, 1.8f, 1.8f, 0.6f, (x, y, z) -> {
            float r = Math.max(Math.abs(x), Math.abs(y));
            return r < 0.7f ? z < 0.12f : r < 1.4f && Math.abs(x) + Math.abs(y) < 2.2f && z < 0.38f;
        }), (x, y, z) -> Math.max(Math.abs(x), Math.abs(y)) < 0.7f ? DARK : grey(y > 0 ? 1.4 : 0.6));
        return q.finish(FINE);
    }

    /** Lines that run out from where it was hit, and a few chips gone. */
    private static Figure crack() {
        Sculpt q = new Sculpt();
        q.joint(0, 0, 0);
        float[][] arms = {{0.2f, 5.4f}, {1.35f, 4}, {2.5f, 5.8f}, {3.7f, 4.4f}, {5.1f, 5}};
        for (int i = 0; i < arms.length; i++) {
            float px = 0;
            float py = 0;
            for (int k = 1; k <= 4; k++) {
                float a = arms[i][0] + 0.42f * (k % 2 == 0 ? 1 : -1) * (i % 2 == 0 ? 1 : -1);
                float x = px + arms[i][1] / 4 * (float) Math.cos(a);
                float y = py + arms[i][1] / 4 * (float) Math.sin(a);
                float sink = 0.02f * (x * x + y * y);
                q.put(rod(px, py, -0.2f - sink, x, y, -0.2f - sink, 0.42f - 0.05f * k, 0.36f - 0.05f * k), grey(0.22));
                px = x;
                py = y;
            }
        }
        q.put(Sculpt.field(-1.6f, -1.6f, -1, 1.6f, 1.6f, 0.2f, (x, y, z) -> Math.hypot(x, y) < 0.9f + 0.8f * Sculpt.noise(x * 1.3f, y * 1.3f, 7)), (x, y, z) -> Sculpt.noise(x * 2, y * 2, 3) > 0.5f ? grey(0.4) : grey(1.5));
        return q.finish(FINE);
    }

    /** A shell that has given way: what is soft lies bare. */
    private static Figure open() {
        Sculpt q = new Sculpt();
        q.joint(0, 0, 0);
        q.put(Sculpt.field(-4.6f, -4.6f, -2, 4.6f, 4.6f, 0.7f, (x, y, z) -> {
            float r = (float) Math.hypot(x, y) + 1.5f * (Sculpt.noise(x * 0.7f, y * 0.7f, 5) - 0.5f);
            return r < 3 ? z < 0.1f - 0.02f * r * r : r < 3.9f && z < 0.45f - 0.03f * r * r;
        }), (x, y, z) -> {
            float r = (float) Math.hypot(x, y) + 1.5f * (Sculpt.noise(x * 0.7f, y * 0.7f, 5) - 0.5f);
            return r < 3 ? Sculpt.noise(x, y, 2) > 0.55f ? 0x9c4a46 : r < 1.4f ? DARK : RED2 : grey(1.5);
        });
        return q.finish(FINE);
    }

    private static Figure tear() {
        Sculpt q = new Sculpt();
        q.joint(0, 0, 0);
        q.put(Sculpt.field(-3.6f, -0.8f, -1.2f, 3.6f, 0.8f, 0.2f, (x, y, z) -> Math.abs(y) < 0.5f * (1 - x * x / 14) + 0.2f * (Sculpt.noise(x * 2.2f, 1, 1) - 0.5f)), (x, y, z) -> Math.abs(y) < 0.24f ? grey(0.3) : grey(1.35));
        return q.finish(FINE);
    }

    /** Under the skin: blue and red, with no edge to it. */
    private static Figure bruise() {
        Sculpt q = new Sculpt();
        q.joint(0, 0, 0);
        q.put(Sculpt.field(-2.6f, -2.4f, -1.4f, 2.6f, 2.4f, 0.12f, (x, y, z) -> Math.hypot(x, y * 1.15f) < 1.5f + 1.5f * Sculpt.noise(x * 0.9f, y * 0.9f, 8) && z < 0.12f - 0.03f * (x * x + y * y)),
                (x, y, z) -> Math.hypot(x, y) < 1.1f + Sculpt.noise(x * 1.4f, y * 1.4f, 2) * 0.8f ? 0x5e3550 : 0x8a5560);
        return q.finish(FINE);
    }

    /** Flat, a unit wide to each side, with the bone in the middle; it faces up. */
    private static Figure stump() {
        Sculpt q = new Sculpt();
        q.joint(0, 0, 0);
        q.put(disc(0, 0, 2.75f, -1.1f, 0.7f), (x, y, z) -> x * x + z * z < 0.95f ? BONE : Sculpt.noise(x * 0.9f, y, z * 0.9f) > 0.52f ? RED : RED2);
        return q.finish(Look.CUBE);
    }

    private static Figure peg(float tall) {
        Sculpt q = new Sculpt();
        q.joint(0, 0, 0);
        q.put(disc(0, 0, 3, -2.6f, 1.6f), (x, y, z) -> Math.floorMod((int) Math.floor(y * 1.2f), 3) == 0 ? 0xbdb198 : 0xd9cfb8);
        q.put(rod(0, 1, 0, 0, tall, 0, 1.6f, 1.1f), Look.WOOD);
        return q.finish(Look.CUBE);
    }
}
