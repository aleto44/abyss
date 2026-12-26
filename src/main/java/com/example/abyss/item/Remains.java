package com.example.abyss.item;

import com.example.abyss.entity.Body;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The body a delver left behind, where they fell, with all they carried and wore. It stays for ever, whoever comes for it
 * and however long that takes ({@code docs/game/modes_and_death.md}).
 */
public final class Remains extends Body {

    /** Radians: which way they looked. */
    public final float yaw;
    /** The world's age when they died, and of what. */
    public final double since;
    public final String how;
    public final Bag bag;
    public final List<Item> hooks = new ArrayList<>();
    public Item hand;
    private final Map<Kind.Part, Item> clothes = new EnumMap<>(Kind.Part.class);
    /** What had grown into them, and how far: it stays with them too, for whoever looks. */
    public final Map<Kind, Float> grown = new EnumMap<>(Kind.class);
    /** It lies still, until something near it changes. */
    boolean rests;
    /** What they died of who fell so far that the ground did all of it. */
    public static final String SPLAT = "You hit the ground.";
    /** Whether it has ever come to rest. */
    private boolean lain;
    /** Since when the layer grows over it, by the world's age: since they died, or later, for what is torn off has to grow again. */
    public double grows;
    /** What was in their pouch. */
    public final Pouch pouch = new Pouch();
    /** Seconds since it fell, as far as anybody was there to see it. */
    public float seen;

    private Remains(double x, double y, double z, float yaw, double since, String how, int high) {
        super(0.28, 0.45, x, y, z);
        this.yaw = yaw;
        this.since = since;
        grows = since;
        this.how = how;
        bag = new Bag(Numbers.BAG_WIDE, high, true);
    }

    /** Leaves everything somebody has with their body; what has grown into them and what they know is theirs still. */
    public static Remains of(Belongings own, double x, double y, double z, float yaw, double age, String how) {
        Remains r = new Remains(x, y, z, yaw, age, how, Math.max(own.bag.high, Numbers.BAG_HIGH));
        if (own.lifted != null) {
            own.bag.put(own.lifted);
            own.lifted = null;
        }
        for (Bag.Place p : own.bag.places()) {
            if (!r.bag.add(p.item(), p.x(), p.y(), p.turned())) {
                r.bag.put(p.item());
            }
        }
        if (own.bag.purse() != null) {
            r.bag.put(own.bag.purse());
        }
        own.bag.empty();
        r.hooks.addAll(own.hooks);
        own.hooks.clear();
        r.hand = own.hand;
        own.hand = null;
        // What other hands of theirs held is with it: in the bag, or beside what hung on them.
        Item[] others = {own.spare[0], own.spare[1], own.little};
        own.spare[0] = own.spare[1] = own.little = null;
        for (Item i : others) {
            if (i != null && !r.bag.add(i)) {
                r.hooks.add(i);
            }
        }
        own.pouch.into(r.pouch);
        for (Kind.Part p : Kind.Part.values()) {
            Item i = own.clothed(p);
            if (i != null) {
                own.lose(i);
                r.clothes.put(p, i);
            }
        }
        for (Kind k : own.worn()) {
            r.grown.put(k, own.growth(k, age));
        }
        return r;
    }

    public Item clothed(Kind.Part p) {
        return clothes.get(p);
    }

    /** Takes so many of something off it. Null if it isn't there. */
    public Item takes(Item i, int n) {
        if (hand == i) {
            hand = n >= i.count() ? null : i.times(i.count() - n);
            return i.times(Math.min(n, i.count()));
        }
        for (int k = 0; k < hooks.size(); k++) {
            if (hooks.get(k) == i) {
                hooks.remove(k);
                return i;
            }
        }
        for (Kind.Part p : Kind.Part.values()) {
            if (clothes.get(p) == i) {
                return clothes.remove(p);
            }
        }
        return bag.split(i, n);
    }

    /** Whether it lies as it hit the ground, after a long fall. */
    public boolean splat() {
        return how.equals(SPLAT);
    }

    /** All that is still on it. */
    public List<Item> all() {
        List<Item> out = new ArrayList<>();
        if (hand != null) {
            out.add(hand);
        }
        out.addAll(hooks);
        out.addAll(clothes.values());
        out.addAll(bag.items());
        return out;
    }

    /** Something near it changed: it may fall. */
    public void wake() {
        rests = false;
    }

    /** Whether it has come to rest where it is. */
    public boolean lain() {
        return lain;
    }

    /** Falls until it lies on something. What has closed over it holds it where it is. */
    public void settle(com.example.abyss.world.World world, float dt) {
        seen += dt;
        rests |= lain && held(world);
        if (rests) {
            prevX = x;
            prevY = y;
            prevZ = z;
            return;
        }
        double was = y;
        tick(world, dt);
        rests = onGround && !waitingForChunks && Math.abs(vx) + Math.abs(vz) < 0.05 && Math.abs(y - was) < 1e-4;
        lain |= rests;
    }

    /** Whether the ground has grown round it. */
    private boolean held(com.example.abyss.world.World world) {
        int block = world.getBlock((int) Math.floor(x), (int) Math.floor(y + 0.05), (int) Math.floor(z));
        return block != com.example.abyss.world.World.UNLOADED && (com.example.abyss.world.voxel.VoxelType.isSolid(block) || block == com.example.abyss.world.voxel.VoxelType.FINE.id());
    }

    // ------------------------------------------------------------------ keeping

    public void write(DataOutput out) throws IOException {
        out.writeDouble(x);
        out.writeDouble(y);
        out.writeDouble(z);
        out.writeFloat(yaw);
        out.writeDouble(since);
        out.writeUTF(how);
        out.writeInt(bag.high);
        bag.write(out);
        pouch.write(out);
        write(out, hooks);
        write(out, hand == null ? List.of() : List.of(hand));
        write(out, List.copyOf(clothes.values()));
        out.writeInt(grown.size());
        for (Map.Entry<Kind, Float> e : grown.entrySet()) {
            out.writeUTF(e.getKey().name());
            out.writeFloat(e.getValue());
        }
    }

    private static void write(DataOutput out, List<Item> items) throws IOException {
        out.writeInt(items.size());
        for (Item i : items) {
            i.write(out);
        }
    }

    public static Remains read(DataInput in) throws IOException {
        double x = in.readDouble();
        double y = in.readDouble();
        double z = in.readDouble();
        float yaw = in.readFloat();
        double since = in.readDouble();
        String how = in.readUTF();
        Remains r = new Remains(x, y, z, yaw, since, how, in.readInt());
        r.seen = 99;
        r.lain = true;
        r.bag.read(in);
        r.pouch.read(in);
        r.hooks.addAll(Belongings.items(in, in.readInt()));
        for (Item i : Belongings.items(in, in.readInt())) {
            r.hand = i;
        }
        for (Item i : Belongings.items(in, in.readInt())) {
            r.clothes.put(i.kind().part, i);
        }
        for (int n = in.readInt(); n > 0; n--) {
            Kind k = Kind.named(in.readUTF());
            float how2 = in.readFloat();
            if (k != null) {
                r.grown.put(k, how2);
            }
        }
        return r;
    }
}
