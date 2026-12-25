package com.example.abyss.life;

import com.example.abyss.item.Numbers;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;

/** What the town thinks of somebody: what it has seen them do, and what it wants for that. It forgets slowly. */
public final class Standing {

    /** How the town takes them. */
    public enum Mood {
        /** Like anybody. */
        FINE,
        /** They have a fine to pay, and are kept an eye on. */
        OWES,
        /** Any guard who sees them comes to take them in. */
        WANTED,
        /** The guards don't talk any more. */
        HUNTED
    }

    /** How angry the town is, from 0 to 100. */
    float anger;
    /** What they have to pay for it, in coins. */
    int owed;
    /** Whether they have laid hands on a guard since it was last settled. */
    boolean fought;
    int killed;
    int guards;
    /** How many they are known to have killed who had given up. */
    int slain;

    public Mood mood() {
        return anger >= Numbers.HUNTED || fought && anger >= Numbers.WANTED ? Mood.HUNTED : anger >= Numbers.WANTED ? Mood.WANTED : anger >= Numbers.OWES ? Mood.OWES : Mood.FINE;
    }

    public float anger() {
        return anger;
    }

    public int owed() {
        return owed;
    }

    /** How many of the town they are known to have killed. */
    public int killed() {
        return killed;
    }

    /** And how many of its guards. */
    public int guards() {
        return guards;
    }

    public int slain() {
        return slain;
    }

    void add(float more, int fine) {
        anger = Math.min(100, anger + more);
        owed += fine;
    }

    /** It is settled: paid for, or taken out on them. What they did before that isn't forgotten altogether. */
    public void settle() {
        anger = Math.min(anger, killed > 0 ? Numbers.OWES * 0.9f : 0);
        owed = 0;
        fought = false;
    }

    void tick(float dt) {
        anger = Math.max(0, anger - dt / Numbers.FORGETS);
        if (anger == 0) {
            owed = 0;
            fought = false;
        }
    }

    void write(DataOutput out) throws IOException {
        out.writeFloat(anger);
        out.writeInt(owed);
        out.writeBoolean(fought);
        out.writeInt(killed);
        out.writeInt(guards);
    }

    static Standing read(DataInput in) throws IOException {
        Standing s = new Standing();
        s.anger = in.readFloat();
        s.owed = in.readInt();
        s.fought = in.readBoolean();
        s.killed = in.readInt();
        s.guards = in.readInt();
        return s;
    }
}
