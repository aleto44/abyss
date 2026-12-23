package com.example.abyss.item;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;

/**
 * A thing: carried by someone, in a chest or lying about. The same for the player, the people of the island and the world.
 *
 * @param count how many are in the stack ({@link Kind#stack}), or in the heap ({@link Kind#heaps}), or how many halves of a door; else 1
 * @param owner whose it is by the town's reckoning: a role, "the town", or "" for nobody's, which is also what you came by honestly
 * @param blood who gave a blood relic their blood, one after another; "" for nobody, as for every other thing
 */
public record Item(Kind kind, int count, String owner, String blood) {

    public static final String NOBODY = "";

    public Item(Kind kind, int count, String owner) {
        this(kind, count, owner, "");
    }

    public Item(Kind kind) {
        this(kind, kind == Kind.HALF_DOOR ? 2 : 1, NOBODY); // both halves
    }

    public static Item coins(int n) {
        return new Item(Kind.COINS, n, NOBODY);
    }

    public boolean stolen() {
        return !owner.isEmpty();
    }

    /** The same, belonging to someone else. */
    public Item of(String who) {
        return who.equals(owner) ? this : new Item(kind, count, who, blood);
    }

    /** Whether somebody gave it blood. */
    public boolean knows(String who) {
        return ("\n" + blood + "\n").contains("\n" + who + "\n");
    }

    /** The same, with somebody's blood in it as well. */
    public Item given(String who) {
        return knows(who) ? this : new Item(kind, count, owner, blood.isEmpty() ? who : blood + "\n" + who);
    }

    /** So many of it. */
    public Item times(int n) {
        return n == count ? this : new Item(kind, n, owner, blood);
    }

    /** Whether it is several things that can be taken apart. */
    public boolean many() {
        return count > 1 && (kind.heaps() || kind.stack > 1);
    }

    /** Whether another can lie in a stack with it: the same, and just as much or as little somebody else's. Money is money. */
    public boolean joins(Item o) {
        return kind == o.kind && (kind.heaps() || kind.stack > 1 && owner.equals(o.owner));
    }

    /** How many more go on a stack of it. */
    public int spare() {
        return kind.heaps() ? Integer.MAX_VALUE - count : Math.max(0, kind.stack - count);
    }

    /** So many more of it, out of another. */
    public Item plus(Item o, int n) {
        return new Item(kind, count + n, owner.equals(o.owner) ? owner : NOBODY);
    }

    /** What to call it, how many, by someone who knows it or not. */
    public String name(boolean known) {
        return kind.heaps() ? count + (count == 1 ? " coin" : " coins") : kind == Kind.HALF_DOOR && known && count == 1 ? "The other half of a door" : kind.name(known) + (many() ? " x" + count : "");
    }

    public void write(DataOutput out) throws IOException {
        out.writeUTF(kind.name());
        out.writeInt(count);
        out.writeUTF(owner);
        if (kind == Kind.BLOOD_RELIC) { // no other kind has any, and older saves have none of this kind
            out.writeUTF(blood);
        }
    }

    /** Null for a kind that is no more. */
    public static Item read(DataInput in) throws IOException {
        Kind kind = Kind.named(in.readUTF());
        int count = in.readInt();
        String owner = in.readUTF();
        String blood = kind == Kind.BLOOD_RELIC ? in.readUTF() : "";
        return kind == null ? null : new Item(kind, count, owner, blood);
    }
}
