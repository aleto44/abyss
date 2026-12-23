package com.example.abyss.item;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.EnumMap;
import java.util.Map;

/**
 * What a party has sold, and to whom ({@code docs/game/economy.md}): how often the leader has had each kind of artifact, how far the
 * smuggler trusts them, and what the hall keeps for them. Shared by all who go down together; none of it is ever shown as a number,
 * except the coins that were put by. The prices are in {@link Numbers}.
 */
public final class Dealings {

    /** How far the smuggler has come round, each by what they have paid out: says little; asks where things are from; has a name for them; has told them of the friend in town. */
    public enum Trust {STRANGER, CURIOUS, NAMED, TOLD}

    private final Map<Kind, Integer> eaten = new EnumMap<>(Kind.class);
    private long paid;
    private boolean told;
    private int kept;

    /** How often the leader has had one of these. */
    public int eaten(Kind k) {
        return eaten.getOrDefault(k, 0);
    }

    /** And how many of all kinds together. */
    public int eaten() {
        return eaten.values().stream().mapToInt(Integer::intValue).sum();
    }

    /** What the hall gives for one of something: the most for a kind that was never there, less for each one after. */
    public int hall(Item i, boolean known) {
        int one = Numbers.leaderPays(i, known);
        if (!i.kind().artifact()) {
            return one;
        }
        int n = eaten(i.kind());
        return (int) Math.round(one * (n == 0 ? Numbers.FIRST_OF_ITS_KIND : Math.max(Numbers.HAD_ENOUGH, 1 - Numbers.EACH_AGAIN * n)));
    }

    /**
     * What the smuggler, or with a smaller share their contact, gives: always more than the hall does, and as much for the tenth as for the second,
     * since who they sell to has never seen one. What was somebody's in the town is harder to be rid of.
     */
    public int unseen(Item i, boolean known, double share) {
        double worth = i.kind().artifact() ? Math.max(hall(i, known), Numbers.leaderPays(i, known)) : Numbers.worth(i.kind()) * i.count();
        return (int) Math.max(1, Math.round(worth * share * (i.stolen() ? Numbers.HOT : 1)));
    }

    /** The hall has bought something. */
    public void toHall(Item i) {
        if (i.kind().artifact()) {
            eaten.merge(i.kind(), i.count(), Integer::sum);
        }
    }

    /** The smuggler or the contact has paid so much for something. */
    public void unseen(int coins) {
        paid += coins;
    }

    public Trust trust() {
        return told ? Trust.TOLD : paid >= Numbers.TRUST[1] ? Trust.NAMED : paid >= Numbers.TRUST[0] ? Trust.CURIOUS : Trust.STRANGER;
    }

    /** Whether they are ready to be told of the contact, and haven't been: that is only ever said by word of mouth. */
    public boolean ready() {
        return !told && paid >= Numbers.TRUST[2];
    }

    public void told() {
        told = true;
    }

    /** Coins the hall's clerk keeps for them. */
    public int kept() {
        return kept;
    }

    public void keep(int coins) {
        kept = Math.max(0, kept + coins);
    }

    public void write(DataOutput out) throws IOException {
        out.writeByte(1);
        out.writeInt(eaten.size());
        for (Map.Entry<Kind, Integer> e : eaten.entrySet()) {
            out.writeUTF(e.getKey().name());
            out.writeInt(e.getValue());
        }
        out.writeLong(paid);
        out.writeBoolean(told);
        out.writeInt(kept);
    }

    public void read(DataInput in) throws IOException {
        in.readByte();
        eaten.clear();
        for (int n = in.readInt(); n > 0; n--) {
            Kind k = Kind.named(in.readUTF());
            int many = in.readInt();
            if (k != null) { // a kind there no longer is
                eaten.put(k, many);
            }
        }
        paid = in.readLong();
        told = in.readBoolean();
        kept = in.readInt();
    }
}
