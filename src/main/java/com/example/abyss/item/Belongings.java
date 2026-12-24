package com.example.abyss.item;

import com.example.abyss.world.gen.Layer;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInput;
import java.io.DataInputStream;
import java.io.DataOutput;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What a player has and is: the bag, what hangs on its hooks, what is in their hands, what they wear over the rest, what has grown
 * into them, what they know and how they are. Theirs, not the world's: saved apart from it.
 */
public final class Belongings {

    public final Bag bag = new Bag(Numbers.BAG_WIDE, Numbers.BAG_HIGH, true);
    /** What hangs outside the bag, and works from there. */
    public final List<Item> hooks = new ArrayList<>();
    /** What is in the hands, or null. */
    public Item hand;
    /** What is on the pointer while the bag is open, on its way from one place to another; or null. */
    public Item lifted;
    /** Whether what is in the hands belongs on a hook, and where in the bag it was, or null. */
    private boolean hooked;
    private Bag.Place home;
    /** Clothes, worn over the helmet and over what has grown out of them. */
    private final Map<Kind.Part, Item> clothes = new EnumMap<>(Kind.Part.class);
    /** What has been put on, and how old the world was then. For good. */
    private final Map<Kind, Double> grown = new EnumMap<>(Kind.class);
    private final Set<Kind> known = EnumSet.noneOf(Kind.class);
    /** What is wrong with their body. */
    public final Injuries injuries = new Injuries();
    /** Their material for building. */
    public final Pouch pouch = new Pouch();

    /** They have no bag: they left it where it was given to them. Then there is nothing to put things into, or to hang them on. */
    private boolean bagless;

    /** Hollow through the chest, a bag has more rows. */
    private void refit() {
        bag.high = bagless ? 0 : wears(Kind.HOLLOW_CHEST) ? Numbers.BAG_HOLLOW : Numbers.BAG_HIGH;
    }

    public boolean bagless() {
        return bagless;
    }

    /** They have a bag from now on, or none. */
    public void bagless(boolean none) {
        bagless = none;
        refit();
    }

    // ------------------------------------------------------------------ carrying

    /** Takes something up: onto a stack of it, or into the hands if they are free, else into the bag or onto a hook. False if there is no room for it. */
    public boolean take(Item item) {
        if (item.kind().heaps() || bag.tops(item)) {
            bag.put(item);
            return true;
        }
        if (hand == null) {
            hand = item;
            hooked = false;
            home = null;
            return true;
        }
        if (inHand(item)) {
            hand = hand.plus(item, item.count());
            return true;
        }
        return stow(item);
    }

    /** Whether all of it goes onto the stack in their hands. */
    private boolean inHand(Item item) {
        return hand != null && hand.joins(item) && hand.spare() >= item.count();
    }

    /** Whether they could take something up. */
    public boolean room(Item item) {
        return hand == null || inHand(item) || bag.fits(item) || hooks(item);
    }

    /** Whether there is a hook free that it hangs on. */
    private boolean hooks(Item item) {
        return !bagless && hangs(item.kind()) && hooks.size() < Numbers.HOOKS;
    }

    /** Puts something away: into the bag, or if it doesn't fit there and hangs, on a hook. */
    public boolean stow(Item item) {
        return bag.add(item) || hooks(item) && hooks.add(item);
    }

    /** How many of something they could put away, one way or another. */
    public int space(Item item) {
        return hand == null || hooks(item) || inHand(item) ? item.count() : bag.space(item);
    }

    /** Puts away as much of something as there is room for, wherever that is: in the bag, on a hook, or in empty hands. What is left over, or null. */
    public Item pocket(Item item) {
        Item left = bag.fill(item);
        if (left != null && hooks(left)) {
            hooks.add(left);
            left = null;
        }
        if (left != null && inHand(left)) {
            hand = hand.plus(left, left.count());
            left = null;
        }
        if (left != null && hand == null) {
            hand = left;
            hooked = false;
            home = null;
            left = null;
        }
        return left;
    }

    /** Takes so many out of something of theirs, wherever they have it, and leaves the rest there. Null if they haven't got it. */
    public Item part(Item item, int n) {
        if (n >= item.count()) {
            return lose(item) ? item : null;
        }
        Item rest = item.times(item.count() - n);
        if (hand == item) {
            hand = rest;
            return item.times(n);
        }
        for (int i = 0; i < hooks.size(); i++) {
            if (hooks.get(i) == item) {
                hooks.set(i, rest);
                return item.times(n);
            }
        }
        return bag.split(item, n);
    }

    /** One of what is in their hands is used up. */
    public void use() {
        hand = hand.many() ? hand.times(hand.count() - 1) : null;
    }

    public static boolean hangs(Kind k) {
        return k.sort == Kind.Sort.UTILITY && k != Kind.HALF_DOOR || k.sort == Kind.Sort.TOOL && k.slots() <= 16 && k != Kind.TORCH; // not against the leg
    }

    /** Takes something of theirs out from wherever they have it. False if they haven't. */
    public boolean lose(Item item) {
        if (hand == item) {
            hand = null;
            return true;
        }
        if (lifted == item) {
            lifted = null;
            return true;
        }
        for (int i = 0; i < hooks.size(); i++) {
            if (hooks.get(i) == item) {
                hooks.remove(i);
                return true;
            }
        }
        for (Kind.Part p : Kind.Part.values()) {
            if (clothes.get(p) == item) {
                clothes.remove(p);
                return true;
            }
        }
        return bag.remove(item);
    }

    /**
     * Swaps what is in the hands for something they have, or for nothing; what they held goes back to where it was, if that is still free.
     * False if there is no room for it.
     */
    public boolean hold(Item item) {
        if (item == hand) {
            return true;
        }
        Item was = hand;
        boolean from = hooks.stream().anyMatch(i -> i == item);
        Bag.Place place = item == null ? null : bag.where(item);
        if (item != null) {
            lose(item);
        }
        hand = null;
        if (was != null) {
            if (hooked && hooks(was)) {
                hooks.add(was);
            } else if (!(home != null && bag.add(was, home.x(), home.y(), home.turned())) && !stow(was)) {
                if (from) {
                    hooks.add(item);
                } else if (item != null && !(place != null && bag.add(item, place.x(), place.y(), place.turned()))) {
                    bag.put(item);
                }
                hand = was;
                return false;
            }
        }
        hand = item;
        hooked = from;
        home = place;
        return true;
    }

    /** Hangs something on a hook, for what hangs there; on the next free one if none does. */
    public void hang(int nr, Item item) {
        if (nr < hooks.size()) {
            hooks.set(nr, item);
        } else {
            hooks.add(item);
        }
    }

    /** Everything they have, the hands first. */
    public List<Item> all() {
        List<Item> out = new ArrayList<>();
        if (hand != null) {
            out.add(hand);
        }
        if (lifted != null) {
            out.add(lifted);
        }
        out.addAll(hooks);
        out.addAll(bag.items());
        return out;
    }

    /** All that and what they wear. */
    public List<Item> everything() {
        List<Item> out = all();
        out.addAll(clothes.values());
        return out;
    }

    // ------------------------------------------------------------------ clothes

    /** What they wear at a place, or null. */
    public Item clothed(Kind.Part p) {
        return clothes.get(p);
    }

    /** How much of the cold their clothes keep off, 0 to 1, when they are so wet. */
    public float warmth(float wet) {
        float all = 0;
        for (Item i : clothes.values()) {
            all += Numbers.warms(i.kind(), wet);
        }
        return Math.min(1, all);
    }

    /** Puts clothes on that are nowhere else, for what they wore there. */
    public void clothe(Item item) {
        clothes.put(item.kind().part, item);
    }

    /** Puts clothes on that they have. What they wore there before goes into the hands if they are free, else into the bag; false if it finds no room. */
    public boolean dress(Item item) {
        Kind.Part part = item.kind().part;
        if (part == null || clothes.get(part) == item) {
            return part != null;
        }
        Bag.Place from = bag.where(item);
        boolean held = hand == item;
        if (!lose(item)) {
            return false;
        }
        Item was = clothes.put(part, item);
        if (was == null || from != null && bag.add(was, from.x(), from.y(), from.turned()) || take(was)) {
            return true;
        }
        clothes.put(part, was);
        if (held) {
            hand = item;
        } else if (from == null || !bag.add(item, from.x(), from.y(), from.turned())) {
            bag.put(item);
        }
        return false;
    }

    /** Takes clothes off, into the bag, or into the hands if there is no room. False if there is none there either. */
    public boolean undress(Kind.Part p) {
        Item i = clothes.remove(p);
        if (i == null || bag.add(i) || take(i)) {
            return true;
        }
        clothes.put(p, i);
        return false;
    }

    /** Whether they have one of a kind in their hands or on a hook, where it works. */
    public boolean ready(Kind k) {
        return hand != null && hand.kind() == k || hooks.stream().anyMatch(i -> i.kind() == k);
    }

    // ------------------------------------------------------------------ what grows into them

    /** Puts an augment on, for good. */
    public void putOn(Kind k, double age) {
        grown.putIfAbsent(k, age);
        refit();
    }

    /** Takes everything off again, which nothing in the game does: for trying things out. */
    public void shed() {
        grown.clear();
        refit();
    }

    /** Somebody else has the bag now, who knows nothing and to whom nothing has happened. What was carried in it is gone before, or goes now. */
    public void anew() {
        shed();
        bag.empty();
        hooks.clear();
        clothes.clear();
        hand = lifted = null;
        hooked = false;
        home = null;
        pouch.into(new Pouch());
        known.clear();
        layers.clear();
        deepest = 0;
        injuries.clear();
    }

    public boolean wears(Kind k) {
        return grown.containsKey(k);
    }

    public Set<Kind> worn() {
        return grown.keySet();
    }

    /** How far one has grown in, from 0 to 1. */
    public float growth(Kind k, double age) {
        Double since = grown.get(k);
        return since == null ? 0 : (float) Math.clamp(0.12 + 0.88 * (age - since) / (Numbers.GROWS_DAYS * 1200), 0, 1);
    }

    // ------------------------------------------------------------------ what they know

    public boolean knows(Kind k) {
        return !k.artifact() || known.contains(k);
    }

    /** Every artifact they know. */
    public Set<Kind> known() {
        return java.util.Collections.unmodifiableSet(known);
    }

    /** From now on they know what it does. True if that is news. */
    public boolean learn(Kind k) {
        return k.artifact() && known.add(k);
    }

    /** How deep they have been, as a height; and in which layers. */
    private double deepest;
    private final Set<Layer> layers = EnumSet.noneOf(Layer.class);

    /** They are somewhere now. True if they have never been in that layer. */
    public boolean been(double y) {
        deepest = Math.min(deepest, y);
        return layers.add(Layer.forY((int) Math.floor(y)));
    }

    public boolean been(Layer l) {
        return layers.contains(l);
    }

    public double deepest() {
        return deepest;
    }

    // ------------------------------------------------------------------ keeping

    /** Marks how it is written: at first a save began with how many things are in the bag; then it had a number for their health, where their injuries are now. */
    private static final int HEALTHY = Integer.MIN_VALUE;
    private static final int WRITTEN = HEALTHY + 1;

    public void write(DataOutput out) throws IOException {
        out.writeInt(WRITTEN);
        // First what says how big the bag is.
        out.writeInt(grown.size());
        for (Map.Entry<Kind, Double> e : grown.entrySet()) {
            out.writeUTF(e.getKey().name());
            out.writeDouble(e.getValue());
        }
        out.writeInt(known.size());
        for (Kind k : known) {
            out.writeUTF(k.name());
        }
        injuries.write(out);
        bag.write(out);
        write(out, hooks);
        List<Item> held = new ArrayList<>();
        for (Item i : new Item[]{hand, lifted}) {
            if (i != null) {
                held.add(i);
            }
        }
        write(out, held);
        write(out, clothes.values());
        more(out, "been", o -> {
            o.writeDouble(deepest);
            o.writeInt(layers.size());
            for (Layer l : layers) {
                o.writeUTF(l.name());
            }
        });
        more(out, "pouch", pouch::write);
        if (bagless) {
            more(out, "bagless", o -> {
            });
        }
        out.writeUTF("");
    }

    /** What came to be saved later: each with its name and its length, so that a game that doesn't know it goes past it. */
    private interface More {
        void to(DataOutputStream out) throws IOException;
    }

    private static void more(DataOutput out, String name, More what) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        what.to(new DataOutputStream(bytes));
        out.writeUTF(name);
        out.writeInt(bytes.size());
        out.write(bytes.toByteArray());
    }

    private void more(DataInput all) throws IOException {
        for (String name = all.readUTF(); !name.isEmpty(); name = all.readUTF()) {
            byte[] bytes = new byte[all.readInt()];
            all.readFully(bytes);
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes));
            if (name.equals("been")) {
                deepest = in.readDouble();
                for (int n = in.readInt(); n > 0; n--) {
                    String l = in.readUTF();
                    java.util.Arrays.stream(Layer.values()).filter(i -> i.name().equals(l)).forEach(layers::add);
                }
            } else if (name.equals("pouch")) {
                pouch.read(in);
            } else if (name.equals("bagless")) {
                bagless(true);
            }
        }
    }

    private static void write(DataOutput out, Collection<Item> items) throws IOException {
        out.writeInt(items.size());
        for (Item i : items) {
            i.write(out);
        }
    }

    static List<Item> items(DataInput in, int count) throws IOException {
        List<Item> out = new ArrayList<>();
        for (int n = count; n > 0; n--) {
            Item i = Item.read(in);
            if (i != null) {
                out.add(i);
            }
        }
        return out;
    }

    public void read(DataInput in) throws IOException {
        int first = in.readInt();
        hooks.clear();
        clothes.clear();
        lifted = null;
        if (first != WRITTEN && first != HEALTHY) {
            List<Item> loose = items(in, first);
            hooks.addAll(items(in, in.readInt()));
            hand = in.readBoolean() ? Item.read(in) : null;
            become(in, false);
            bag.empty();
            loose.forEach(bag::put);
            return;
        }
        become(in, first == WRITTEN);
        bag.read(in);
        hooks.addAll(items(in, in.readInt()));
        List<Item> held = items(in, in.readInt());
        hand = held.isEmpty() ? null : held.getFirst();
        held.stream().skip(1).forEach(bag::put); // it was on the pointer
        for (Item i : items(in, in.readInt())) {
            if (i.kind().part != null) {
                clothes.put(i.kind().part, i);
            }
        }
        if (first == WRITTEN) {
            more(in);
        }
    }

    private void become(DataInput in, boolean injured) throws IOException {
        for (int n = in.readInt(); n > 0; n--) {
            Kind k = Kind.named(in.readUTF());
            double since = in.readDouble();
            if (k != null) {
                grown.put(k, since);
            }
        }
        for (int n = in.readInt(); n > 0; n--) {
            Kind k = Kind.named(in.readUTF());
            if (k != null) {
                known.add(k);
            }
        }
        if (injured) {
            injuries.read(in);
        } else {
            injuries.were(in.readFloat());
        }
        refit();
    }
}
