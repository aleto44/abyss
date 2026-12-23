package com.example.abyss.life;

import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;

/** One of the town's piles, for whoever would like something from it: how many lie there, and one of them. */
public final class Heap {

    private final Folk folk;
    final Stock stock;

    Heap(Folk folk, Stock stock) {
        this.folk = folk;
        this.stock = stock;
    }

    public Kind kind() {
        return Things.kind(stock.what);
    }

    /** How many whole ones, or ones that something has been taken from. */
    public int left() {
        return stock.left(Piles.hour(folk.time()));
    }

    public double x() {
        return stock.x;
    }

    public double y() {
        return stock.y;
    }

    public double z() {
        return stock.z;
    }

    /** Which way its longer side lies, how long that is, how deep the other way, and how high it is now, in blocks. */
    public double yaw() {
        return stock.yaw();
    }

    public float[] size() {
        return stock.size(Piles.hour(folk.time()));
    }

    /** Takes one, or a part of one if it is given away in small. Null if there is none. */
    public Item take(boolean part) {
        if (!folk.piles.take(stock, part ? 1 : stock.parts(), folk.time())) {
            return null;
        }
        return new Item(kind(), 1, "the town");
    }

    /** Puts one there. False if there is no room. */
    public boolean put() {
        return folk.piles.put(stock, folk.time());
    }

    /** In how many parts one is sold. */
    public int parts() {
        return stock.parts();
    }

    /** What it is called where it lies. */
    public String name() {
        int n = left();
        String w = Words.thing(stock.what);
        return Character.toUpperCase(w.charAt(0)) + w.substring(1) + " (" + n + ")";
    }

    public boolean near(double px, double pz, double within) {
        return Math.hypot(stock.x - px, stock.z - pz) < within;
    }

    public long key() {
        return stock.key();
    }
}
