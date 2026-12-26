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
    /** What the two {@link Kind#SPARE_HANDS} hold, the left one first; and what a passenger with arms of its own holds. Null for nothing. All of it works as if it were in the hand. */
    public final Item[] spare = new Item[2];
    public Item little;
    /** Who has sat by a fire with them long enough to be a friend ({@link com.example.abyss.life.Person#who}), and from where those have heard them whistle since they were seen. */
    public final java.util.Map<String, String> friends = new java.util.LinkedHashMap<>();
    /** The sounds they have heard that a shell can make, the latest first. */
    public final List<String> sounds = new ArrayList<>();
    /** Whether the umbrella in their hand is up. */
    public boolean open;
    /** What of the gifts that share a key they chose last, or null. */
    public Kind gift;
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
        if (held(item)) {
            holds(item, rest);
            return item.times(n);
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
        if (item != null && held(item)) {
            return holds(item, null);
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
        for (Item i : new Item[]{spare[0], spare[1], little}) {
            if (i != null) {
                out.add(i);
            }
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
        return hand != null && hand.kind() == k || held(k) != null || hooks.stream().anyMatch(i -> i.kind() == k);
    }

    // ------------------------------------------------------------------ hands that have grown into them

    /** From when on spare hands are big enough to hold anything. */
    public static final float SPARES = 0.35f;

    /** Whether such hands take one of these: anything that goes into one hand and isn't there to fight with. They hold still; they don't swing. */
    public static boolean spares(Kind k) {
        return switch (k) {
            case HALF_DOOR, BLOOD_RELIC, COINS, KNIFE, SWORD, PICK, HAMMER, AXE, SICKLE, CLEAVER, BOW, ARROW, SPEAR, STAFF, SAW, HOE, FLAIL, ROD, PAILS, YOKE, BREATH_ANCHOR, JOINT_PICK, NAIL,
                 GRAPNEL, PATIENT_HAMMER, FAR_FIST, THIN_EDGE, HOUND_KNIVES, SMALL_MOON, FIRST_LIGHT, STANDING_CUT, GLUTTON, BACKBONE, GIVE_AND_TAKE, CRESCENT, GRUDGE, DOWNSTROKE, LAST_WORD -> false;
            default -> k.sort != Kind.Sort.AUGMENT && k.part == null && k.wide <= 3;
        };
    }

    /** The one of a kind that spare hands hold, or the passenger; or null. */
    public Item held(Kind k) {
        for (Item i : new Item[]{spare[0], spare[1], little}) {
            if (i != null && i.kind() == k) {
                return i;
            }
        }
        return null;
    }

    /** Whether that very thing is in one of those. */
    public boolean held(Item i) {
        return i != null && (spare[0] == i || spare[1] == i || little == i);
    }

    /** That hand holds something else from now on, or nothing. False if none held it. */
    public boolean holds(Item was, Item now) {
        if (was == null) {
            return false;
        }
        if (spare[0] == was) {
            spare[0] = now;
        } else if (spare[1] == was) {
            spare[1] = now;
        } else if (little == was) {
            little = now;
        } else {
            return false;
        }
        return true;
    }

    /** Something they have is another from now on, wherever they have it: burnt down further, or fuller. False if they haven't got it. */
    public boolean becomes(Item was, Item now) {
        if (hand == was) {
            hand = now;
        } else if (lifted == was) {
            lifted = now;
        } else if (!holds(was, now)) {
            int hook = hooks.indexOf(was);
            Bag.Place p = hook < 0 ? bag.where(was) : null;
            if (hook >= 0) {
                hooks.set(hook, now);
            } else if (p == null || !bag.remove(was) || !bag.add(now, p.x(), p.y(), p.turned())) {
                return false;
            }
        }
        return true;
    }

    /** What works from where it is, without being in their own hand: what hangs on the hooks, and what is in hands that have grown into them. */
    public List<Item> working() {
        if (spare[0] == null && spare[1] == null && little == null) {
            return hooks;
        }
        List<Item> out = new ArrayList<>(hooks);
        for (Item i : new Item[]{spare[0], spare[1], little}) {
            if (i != null) {
                out.add(i);
            }
        }
        return out;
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
        spare[0] = spare[1] = little = null;
        gift = null;
        friends.clear();
        sounds.clear();
        open = false;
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
        if (spare[0] != null || spare[1] != null || little != null || gift != null) {
            more(out, "spare", o -> {
                for (Item i : new Item[]{spare[0], spare[1], little}) {
                    o.writeBoolean(i != null);
                    if (i != null) {
                        i.write(o);
                    }
                }
                o.writeUTF(gift == null ? "" : gift.name());
            });
        }
        if (!friends.isEmpty() || !sounds.isEmpty() || open) {
            more(out, "handy", o -> {
                o.writeInt(friends.size());
                for (Map.Entry<String, String> e : friends.entrySet()) {
                    o.writeUTF(e.getKey());
                    o.writeUTF(e.getValue());
                }
                o.writeInt(sounds.size());
                for (String s : sounds) {
                    o.writeUTF(s);
                }
                o.writeBoolean(open);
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
            } else if (name.equals("handy")) {
                for (int n = in.readInt(); n > 0; n--) {
                    friends.put(in.readUTF(), in.readUTF());
                }
                for (int n = in.readInt(); n > 0; n--) {
                    sounds.add(in.readUTF());
                }
                open = in.readBoolean();
            } else if (name.equals("spare")) {
                spare[0] = in.readBoolean() ? Item.read(in) : null;
                spare[1] = in.readBoolean() ? Item.read(in) : null;
                little = in.readBoolean() ? Item.read(in) : null;
                gift = Kind.named(in.readUTF());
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
        spare[0] = spare[1] = little = null;
        gift = null;
        friends.clear();
        sounds.clear();
        open = false;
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
