package com.example.abyss.item;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * What a party has sold, and to whom ({@code docs/game/economy.md}): how often the leader has had each kind of artifact, how far the
 * smuggler trusts them, and what the hall keeps for them. Shared by all who go down together; none of it is ever shown as a number,
 * except the coins that were put by. The prices are in {@link Numbers}.
 * <p>
 * Nobody in a party is ever better off for having sold something before the others did: a kind fetches the same every time, and what the leader adds
 * for one that is new to him goes to each of them in full.
 */
public final class Dealings {

    /** How far the smuggler has come round, each by what they have paid out: says little; asks where things are from; has a name for them; has told them of the friend in town. */
    public enum Trust {STRANGER, CURIOUS, NAMED, TOLD}

    private final Map<Kind, Integer> eaten = new EnumMap<>(Kind.class);
    private long paid;
    private boolean told;
    private int kept;
    /** Everybody who has ever been of the party, by name, and what the hall still has for them of what others sold. */
    private final Map<String, Integer> party = new LinkedHashMap<>();

    /** Somebody goes down with them from now on. They get their part of whatever is new to the leader after this, also while they aren't there. */
    public void joins(String who) {
        party.putIfAbsent(who, 0);
    }

    /** How often the leader has had one of these. */
    public int eaten(Kind k) {
        return eaten.getOrDefault(k, 0);
    }

    /** And how many of all kinds together. */
    public int eaten() {
        return eaten.values().stream().mapToInt(Integer::intValue).sum();
    }

    /** What whoever sells something to the hall gets for it: the same every time, and more for a kind that was never there. */
    public int hall(Item i, boolean known) {
        return Numbers.leaderPays(i, known) + isNew(i);
    }

    /** What of that is for its being new to him; 0 for what isn't. */
    public int isNew(Item i) {
        return eaten(i.kind()) == 0 ? Numbers.newToHim(i) : 0;
    }

    /**
     * What the smuggler, or with a smaller share their contact, gives: always more than the hall does, and the same every time. What was somebody's in the
     * town is harder to be rid of.
     */
    public int unseen(Item i, boolean known, double share) {
        double worth = i.kind().artifact() ? Numbers.leaderPays(i, known) : Numbers.worth(i.kind()) * i.count();
        return (int) Math.max(1, Math.round(worth * share * (i.stolen() ? Numbers.HOT : 1)));
    }

    /**
     * The hall has bought something. If he never had one, everybody else gets what whoever sold it got for that.
     *
     * @param by who sold it, and has been paid for it
     */
    public void toHall(Item i, String by) {
        joins(by);
        int more = isNew(i);
        party.replaceAll((who, has) -> who.equals(by) ? has : has + more);
        if (i.kind().artifact()) {
            eaten.merge(i.kind(), i.count(), Integer::sum);
        }
    }

    /** What the hall has for somebody of what others of the party sold there. It is theirs then. */
    public int collects(String who) {
        joins(who);
        return party.put(who, 0);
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
        out.writeByte(2);
        out.writeInt(eaten.size());
        for (Map.Entry<Kind, Integer> e : eaten.entrySet()) {
            out.writeUTF(e.getKey().name());
            out.writeInt(e.getValue());
        }
        out.writeLong(paid);
        out.writeBoolean(told);
        out.writeInt(kept);
        out.writeInt(party.size());
        for (Map.Entry<String, Integer> e : party.entrySet()) {
            out.writeUTF(e.getKey());
            out.writeInt(e.getValue());
        }
    }

    public void read(DataInput in) throws IOException {
        int kind = in.readByte();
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
        for (int n = kind > 1 ? in.readInt() : 0; n > 0; n--) { // before there were parties it was one delver's
            party.put(in.readUTF(), in.readInt());
        }
    }
}
