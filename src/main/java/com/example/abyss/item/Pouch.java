package com.example.abyss.item;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;

/** The pouch every delver is given for building material. It holds that and nothing else, and takes no slots of the bag. */
public final class Pouch {

    private final int[] has = new int[Stuff.values().length];

    public int of(Stuff s) {
        return has[s.ordinal()];
    }

    /** Puts some in, as much as there is room for. How much that was. */
    public int put(Stuff s, int n) {
        int in = Math.max(0, Math.min(n, s.most - of(s)));
        has[s.ordinal()] += in;
        return in;
    }

    /** Whether there is enough for something that takes so much of each. */
    public boolean covers(int[] cost) {
        for (int i = 0; i < has.length; i++) {
            if (has[i] < cost[i]) {
                return false;
            }
        }
        return true;
    }

    /** What there isn't enough of, or null. */
    public Stuff lacks(int[] cost) {
        for (Stuff s : Stuff.values()) {
            if (of(s) < cost[s.ordinal()]) {
                return s;
            }
        }
        return null;
    }

    public void spend(int[] cost) {
        for (int i = 0; i < has.length; i++) {
            has[i] -= cost[i];
        }
    }

    /** All that something was made of comes back, as far as there is room. */
    public void back(int[] cost) {
        for (Stuff s : Stuff.values()) {
            put(s, cost[s.ordinal()]);
        }
    }

    public boolean empty() {
        for (int n : has) {
            if (n > 0) {
                return false;
            }
        }
        return true;
    }

    /** All of it goes over to another, as far as there is room there. */
    public void into(Pouch o) {
        for (Stuff s : Stuff.values()) {
            has[s.ordinal()] -= o.put(s, of(s));
        }
    }

    public void write(DataOutput out) throws IOException {
        out.writeByte(has.length);
        for (int n : has) {
            out.writeInt(n);
        }
    }

    public void read(DataInput in) throws IOException {
        for (int i = in.readByte(), k = 0; i > 0; i--, k++) {
            int n = in.readInt();
            if (k < has.length) {
                has[k] = n;
            }
        }
    }
}
