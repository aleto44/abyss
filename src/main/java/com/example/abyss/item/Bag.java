package com.example.abyss.item;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Things kept together, in a grid of slots: in a delver's bag, a pocket or a chest. Every thing takes up a block of slots of its own
 * size ({@link Kind#wide}, {@link Kind#high}) and may lie turned a quarter round; whatever finds a place goes in, and nothing
 * weighs anything. Small things of one kind lie in stacks, up to a number ({@link Kind#stack}); what is stolen never lies with what isn't.
 * The same for the player, everybody else and what stands about.
 */
public final class Bag {

    /** Where something lies: its upper left slot, counted from the bag's. {@code y} is under the last row for what there was no room for. */
    public record Place(Item item, int x, int y, boolean turned) {

        public int wide() {
            return turned ? item.kind().high : item.kind().wide;
        }

        public int high() {
            return turned ? item.kind().wide : item.kind().high;
        }

        boolean covers(int cx, int cy) {
            return cx >= x && cy >= y && cx < x + wide() && cy < y + high();
        }

        private boolean meets(Place o) {
            return x < o.x + o.wide() && o.x < x + wide() && y < o.y + o.high() && o.y < y + high();
        }
    }

    public final int wide;
    /** Changes with what somebody becomes. */
    public int high;
    /** Whether money has a purse of its own, and takes up no slots. */
    private final boolean purse;
    private final List<Place> places = new ArrayList<>();
    private Item money;

    public Bag(int wide, int high, boolean purse) {
        this.wide = wide;
        this.high = high;
        this.purse = purse;
    }

    /** What is in the slots, and where. */
    public List<Place> places() {
        return Collections.unmodifiableList(places);
    }

    /** The money in the purse, or null. */
    public Item purse() {
        return money;
    }

    /** Everything in it, the purse first. */
    public List<Item> items() {
        List<Item> out = new ArrayList<>();
        if (money != null) {
            out.add(money);
        }
        for (Place p : places) {
            out.add(p.item);
        }
        return out;
    }

    public boolean isEmpty() {
        return money == null && places.isEmpty();
    }

    /** How many rows it takes to show all of it: more than it has where something was put in without room for it. */
    public int rows() {
        int n = high;
        for (Place p : places) {
            n = Math.max(n, p.y + p.high());
        }
        return n;
    }

    /** How full it is, from 0 to 1. */
    public float full() {
        int taken = 0;
        for (Place p : places) {
            taken += p.item.kind().slots();
        }
        return Math.min(1, taken / (float) (wide * high));
    }

    // ------------------------------------------------------------------ where there is room

    /** What lies at a slot, or null. */
    public Place at(int x, int y) {
        for (Place p : places) {
            if (p.covers(x, y)) {
                return p;
            }
        }
        return null;
    }

    /** Whether something could lie with its upper left slot at (x, y), with nothing else there. */
    public boolean free(Item item, int x, int y, boolean turned) {
        return free(item, x, y, turned, null);
    }

    /** @param but what is taken out for it first, or null */
    public boolean free(Item item, int x, int y, boolean turned, Item but) {
        Place p = new Place(item, x, y, turned);
        if (x < 0 || y < 0 || x + p.wide() > wide || y + p.high() > high) {
            return false;
        }
        for (Place o : places) {
            if (o.item != but && p.meets(o)) {
                return false;
            }
        }
        return true;
    }

    /** The first free place for something from the top left, turned if it only fits so. Null for nowhere. */
    private Place place(Item item) {
        for (int turn = 0; turn < (item.kind().wide == item.kind().high ? 1 : 2); turn++) {
            for (int y = 0; y < high; y++) {
                for (int x = 0; x < wide; x++) {
                    if (free(item, x, y, turn == 1)) {
                        return new Place(item, x, y, turn == 1);
                    }
                }
            }
        }
        return null;
    }

    private boolean pays(Item item) {
        return purse && item.kind() == Kind.COINS;
    }

    /** How many of something would still go onto the stacks of it that are there. */
    private int onto(Item item) {
        long n = 0;
        for (Place p : places) {
            n += p.item.joins(item) ? p.item.spare() : 0;
        }
        return (int) Math.min(n, item.count());
    }

    /** How many of something there is room for. */
    public int space(Item item) {
        return pays(item) || place(item) != null ? item.count() : onto(item);
    }

    public boolean fits(Item item) {
        return space(item) == item.count();
    }

    /** Whether all of something goes onto the stacks that are there. */
    public boolean tops(Item item) {
        return pays(item) || onto(item) == item.count();
    }

    // ------------------------------------------------------------------ in and out

    /** Puts something in if there is a place for all of it: onto the stacks of it first. */
    public boolean add(Item item) {
        return fits(item) && fill(item) == null;
    }

    /** Puts as much of something in as there is room for. What is left over, or null. */
    public Item fill(Item item) {
        if (pays(item)) {
            money = money == null ? item : money.plus(item, item.count());
            return null;
        }
        Item left = item;
        for (Place p : List.copyOf(places)) {
            if (left != null && p.item.joins(left)) {
                left = join(p, left);
            }
        }
        Place p = left == null ? null : place(left);
        if (p == null) {
            return left;
        }
        places.add(p);
        return null;
    }

    /** Puts as much of something as goes onto a stack in here. What is left over, or null. */
    public Item join(Place stack, Item item) {
        int n = Math.min(item.count(), stack.item.spare());
        if (n > 0) {
            places.set(places.indexOf(stack), new Place(stack.item.plus(item, n), stack.x, stack.y, stack.turned));
        }
        return n == item.count() ? null : item.times(item.count() - n);
    }

    /** Puts something in at a slot of one's choosing, if that is free or holds a stack that all of it goes onto. */
    public boolean add(Item item, int x, int y, boolean turned) {
        if (pays(item)) {
            return add(item);
        }
        Place there = at(x, y);
        if (there != null && there.item.joins(item) && there.item.spare() >= item.count()) {
            return join(there, item) == null;
        }
        return free(item, x, y, turned) && places.add(new Place(item, x, y, turned));
    }

    /** Puts something in, whether or not there is room: without any it goes under the last row, from where it can only be taken out. */
    public void put(Item item) {
        if (!add(item)) {
            places.add(new Place(item, 0, rows(), false));
        }
    }

    /** Where this very thing lies, or null: also for what is in the purse, which lies nowhere. */
    public Place where(Item item) {
        for (Place p : places) {
            if (p.item == item) {
                return p;
            }
        }
        return null;
    }

    /** Takes out this very one, or failing that one just like it. False if there is none. */
    public boolean remove(Item item) {
        if (money != null && (money == item || money.equals(item))) {
            money = null;
            return true;
        }
        int at = index(item);
        if (at >= 0) {
            places.remove(at);
        }
        return at >= 0;
    }

    private int index(Item item) {
        int at = -1;
        for (int i = 0; i < places.size(); i++) {
            Item o = places.get(i).item;
            if (o == item) {
                return i;
            }
            at = o.equals(item) ? i : at;
        }
        return at;
    }

    /** Takes so many out of something in here, and leaves the rest where it lies. Null if it isn't there. */
    public Item split(Item item, int n) {
        if (n >= item.count()) {
            return remove(item) ? item : null;
        }
        Item rest = item.times(item.count() - n);
        if (money != null && (money == item || money.equals(item))) {
            money = rest;
            return item.times(n);
        }
        int at = index(item);
        if (at < 0) {
            return null;
        }
        Place p = places.get(at);
        places.set(at, new Place(rest, p.x, p.y, p.turned));
        return item.times(n);
    }

    /** Takes out the first of a kind, or null. */
    public Item take(Kind kind) {
        for (Item i : items()) {
            if (i.kind() == kind) {
                remove(i);
                return i;
            }
        }
        return null;
    }

    public boolean has(Kind kind) {
        return count(kind) > 0;
    }

    public int count(Kind kind) {
        int n = money != null && kind == Kind.COINS ? money.count() : 0;
        for (Place p : places) {
            n += p.item.kind() == kind ? p.item.count() : 0;
        }
        return n;
    }

    public int coins() {
        return count(Kind.COINS);
    }

    /** Pays out so many coins. False, and nothing happens, if there aren't as many. */
    public boolean pay(int coins) {
        int have = coins();
        if (have < coins) {
            return false;
        }
        if (coins > 0) {
            Item all = take(Kind.COINS);
            if (have > coins) {
                put(all.times(have - coins));
            }
        }
        return true;
    }

    /** Nobody is left whose it is: from now on it belongs to whoever takes it. */
    public void frees() {
        places.replaceAll(p -> p.item.stolen() ? new Place(p.item.of(""), p.x, p.y, p.turned) : p);
        money = money == null ? null : money.of("");
    }

    /** Takes out everything. */
    public List<Item> empty() {
        List<Item> all = items();
        places.clear();
        money = null;
        return all;
    }

    // ------------------------------------------------------------------ keeping

    /** The count is written less than 0 where it says where things lie, which it didn't at first. */
    public void write(DataOutput out) throws IOException {
        out.writeInt(~(places.size() + (money == null ? 0 : 1)));
        if (money != null) {
            write(out, new Place(money, 0, 0, false));
        }
        for (Place p : places) {
            write(out, p);
        }
    }

    private static void write(DataOutput out, Place p) throws IOException {
        p.item.write(out);
        out.writeByte(p.x);
        out.writeShort(p.y);
        out.writeBoolean(p.turned);
    }

    public void read(DataInput in) throws IOException {
        read(in, in.readInt());
    }

    /** What was packed when there were no slots yet is packed anew. */
    void read(DataInput in, int count) throws IOException {
        empty();
        for (int n = count < 0 ? ~count : count; n > 0; n--) {
            Item i = Item.read(in);
            if (count >= 0) {
                if (i != null) {
                    put(i);
                }
                continue;
            }
            int x = in.readByte();
            int y = in.readShort();
            boolean turned = in.readBoolean();
            if (i != null && (pays(i) || !add(i, x, y, turned))) {
                put(i); // its size has changed since, or it lay under the last row
            }
        }
    }
}
