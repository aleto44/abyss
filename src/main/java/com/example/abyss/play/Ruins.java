package com.example.abyss.play;

import com.example.abyss.entity.Body;
import com.example.abyss.item.Bag;
import com.example.abyss.item.Finds;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Leavings;
import com.example.abyss.life.Below;
import com.example.abyss.world.gen.places.Place;
import com.example.abyss.world.gen.places.Story.Maker;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A player and what people left below: the boxes in shelters and abandoned places ({@link Place}), the bags of those who died there, what lies about, and the
 * handle of a bell. What is in them is worked out of where they are ({@link Leavings}); from the first time somebody opens one, or breaks it, it is remembered.
 * What lies about is taken and remembered like all other {@link Finds}. Main thread only.
 */
final class Ruins {

    /** Something to look into: one of the two, in a place. */
    record Left(Place place, Place.Holder box, Place.Dead dead) {

        long hash() {
            return box != null ? box.hash() : dead.hash();
        }
    }

    /** The handle of a place's bell. */
    record Pull(Place place) {
    }

    /** What they have open. */
    record Box(Bag bag, String title) {
    }

    /** What sets the number of something that lies in a place apart from those {@link Finds} gives its own. */
    private static final long OURS = 1L << 61;
    /** Less than this much of a box is no box any more: about half of one that is whole. */
    private static final double STANDS = 0.17;

    private final Play play;
    private final Below below;
    /** What is in all that somebody has opened, by its own number. */
    private final Map<Long, Bag> opened = new LinkedHashMap<>();
    /** The places what lies about was last worked out for. */
    private List<Place> places = List.of();
    private List<Finds.Find> lying = List.of();

    /** What stands near by: the same list until there are others near. */
    List<Place> near() {
        return below.near.all();
    }

    /** Whether a block is part of a shelter that people keep up. */
    boolean keeps(double x, double y, double z) {
        return below.near.keeps((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
    }

    Ruins(Play play, Below below) {
        this.play = play;
        this.below = below;
    }

    /** Whether the player stands where a place does them this good. */
    boolean has(Place.Good good) {
        return below.near.has(good, play.player.x, play.player.y + 0.5, play.player.z);
    }

    /** What is felt most of the fires that somebody keeps in the places near by, or 0. */
    float fire(java.util.function.ToDoubleFunction<Place.Lit> felt) {
        double most = 0;
        for (Place p : below.near.all()) {
            for (Place.Lit l : play.keepers.burns(p) ? p.lit : List.<Place.Lit>of()) {
                if (l.fire()) {
                    most = Math.max(most, felt.applyAsDouble(l));
                }
            }
        }
        return (float) most;
    }

    /** The place they are in some room of, or null. */
    Place refuge(double x, double y, double z) {
        return below.near.in(x, y + 0.5, z);
    }

    /** What lies about in the places near by, taken or not: the same list until there are others near. */
    List<Finds.Find> lying() {
        List<Place> now = below.near.all();
        if (now != places) {
            places = now;
            List<Finds.Find> all = new ArrayList<>();
            for (Place p : now) {
                for (Place.Loose l : p.loose) {
                    Kind k = Leavings.lies(p, l, play.party);
                    if (k != null) {
                        all.add(new Finds.Find(l.hash() & OURS - 1 | OURS, k, l.x(), l.y(), l.z(), l.yaw()));
                    }
                }
            }
            lying = List.copyOf(all);
        }
        return lying;
    }

    // ------------------------------------------------------------------ looking

    /** What of it they look at; null for nothing. */
    Aim look(double x, double y, double z, float dx, float dy, float dz, double free) {
        Aim best = null;
        double least = Math.min(Play.REACH, free) + 0.4;
        for (Place p : below.near.all()) {
            for (Place.Holder h : p.holders) {
                double t = along(x, y, z, dx, dy, dz, h.x(), h.y(), h.z(), h.facing(), h.halfWidth(), -h.halfHeight(), h.halfHeight(), h.halfDepth());
                if (t < least && stands(h)) {
                    least = t;
                    best = new Aim(Aim.What.LEFT, new Left(p, h, null), name(h.what()) + (p.kept() ? " (" + Leavings.owner(p) + ")" : ""), "look inside");
                }
            }
            for (Place.Dead d : p.dead) {
                boolean sat = d.pose() == Place.Pose.SAT;
                double t = along(x, y, z, dx, dy, dz, d.x(), Below.lies(play.world, d), d.z(), d.facing(), 0.4, 0, sat ? 1.1 : 0.5, sat ? 0.55 : 0.95);
                if (t < least) {
                    least = t;
                    best = new Aim(Aim.What.LEFT, new Left(p, null, d), p.story.maker() == Maker.TOWN ? "A dead delver" : "Old bones", "go through their bag");
                }
            }
            for (Place.Moving m : p.moving) {
                if (m.what() == Place.Works.PULL) {
                    double t = along(x, y, z, dx, dy, dz, m.x(), m.y(), m.z(), m.facing(), 0.3, -0.5, 0.5, 0.3);
                    if (t < least) {
                        least = t;
                        best = new Aim(Aim.What.LEFT, new Pull(p), "Bell pull", "ring it");
                    }
                }
            }
        }
        return best;
    }

    /** How far along a look a box begins that is turned a way, its halves given from the foot of its middle; far away if it isn't hit. */
    private static double along(double x, double y, double z, float dx, float dy, float dz, double px, double py, double pz, double facing,
                                double halfWidth, double low, double high, double halfDepth) {
        if (Math.abs(px - x) > 6 || Math.abs(pz - z) > 6 || Math.abs(py - y) > 6) {
            return 99;
        }
        double c = Math.cos(facing);
        double s = Math.sin(facing);
        double ox = x - px;
        double oz = z - pz;
        return Town.box(ox * c + oz * s, y - py, oz * c - ox * s, (float) (dx * c + dz * s), dy, (float) (dz * c - dx * s),
                -halfDepth, low, -halfWidth, halfDepth, high, halfWidth);
    }

    private static String name(Place.What what) {
        return switch (what) {
            case CRATE -> "Crate";
            case CHEST -> "Chest";
            case BARREL -> "Barrel";
            case SHELF -> "Shelves";
            case SACK -> "Sack";
            case STONE_BOX -> "Stone box";
            case POT -> "Pot";
        };
    }

    /** Whether there is enough left of a box to hold anything. */
    private boolean stands(Place.Holder h) {
        double c = Math.cos(h.facing());
        double s = Math.sin(h.facing());
        int in = 0;
        int all = 0;
        for (double up = -h.halfHeight() + 0.125; up < h.halfHeight(); up += 0.25) {
            for (double out = -h.halfDepth() + 0.125; out < h.halfDepth(); out += 0.25) {
                for (double aside = -h.halfWidth() + 0.125; aside < h.halfWidth(); aside += 0.25) {
                    double x = h.x() + out * c - aside * s;
                    double y = h.y() + up;
                    double z = h.z() + out * s + aside * c;
                    all++;
                    in += Body.overlapsSolid(play.world, x - 0.01, y - 0.01, z - 0.01, x + 0.01, y + 0.01, z + 0.01) ? 1 : 0;
                }
            }
        }
        return in > STANDS * all;
    }

    // ------------------------------------------------------------------ opening

    /** They look into something, or ring a bell. */
    void open(Object what) {
        if (what instanceof Pull p) {
            below.ring(p.place, play.air.time());
        } else if (what instanceof Left l) {
            String title = l.dead != null ? "Bag" : name(l.box.what());
            play.lay(play.open(Spread.Of.LEFT, "", new Box(in(l), title)));
        }
    }

    /** What is in something. It is remembered from now on. */
    private Bag in(Left l) {
        return opened.computeIfAbsent(l.hash(), k -> l.box != null ? Leavings.in(l.place, l.box, play.party) : Leavings.on(l.place, l.dead, play.party));
    }

    /** Something may have been broken at a block: what was in it falls out. */
    void changed(int x, int y, int z) {
        for (Place p : below.near.all()) {
            if (!p.around(x, y, z)) {
                continue;
            }
            for (Place.Holder h : p.holders) {
                double r = 1 + Math.max(h.halfWidth(), h.halfDepth());
                if (Math.abs(x + 0.5 - h.x()) > r || Math.abs(z + 0.5 - h.z()) > r || Math.abs(y + 0.5 - h.y()) > 0.5 + h.halfHeight() || stands(h)) {
                    continue;
                }
                Bag bag = in(new Left(p, h, null));
                if (play.spread != null && play.spread.whose instanceof Box b && b.bag() == bag) {
                    play.close(); // what they had on the pointer goes back in, and falls out with the rest
                }
                List<Item> all = bag.empty();
                for (int i = 0; i < all.size(); i++) {
                    double a = i * 2.4;
                    play.lying.drop(all.get(i), h.x() + Math.cos(a) * 0.2, h.y() + i * 0.1, h.z() + Math.sin(a) * 0.2, (float) a, (float) Math.cos(a) * 0.7f, 1.5f,
                            (float) Math.sin(a) * 0.7f, play.air.age());
                }
            }
        }
    }

    // ------------------------------------------------------------------ keeping

    /** The way it is written now: another number when that changes. */
    private static final int WRITTEN = 1;
    /** More rows or columns than this no box has. */
    private static final int LARGEST = 64;

    void write(DataOutput out) throws IOException {
        out.writeByte(WRITTEN);
        out.writeInt(opened.size());
        for (Map.Entry<Long, Bag> e : opened.entrySet()) {
            out.writeLong(e.getKey());
            out.writeInt(e.getValue().wide);
            out.writeInt(e.getValue().high);
            e.getValue().write(out);
        }
    }

    void read(DataInput in) throws IOException {
        int written = in.readUnsignedByte();
        if (written != WRITTEN) {
            throw new IOException("what was opened below is written in a way unknown here: " + written);
        }
        for (int n = in.readInt(); n > 0; n--) {
            long key = in.readLong();
            int wide = in.readInt();
            int high = in.readInt();
            if (wide < 1 || wide > LARGEST || high < 1 || high > LARGEST) {
                throw new IOException("a box below " + wide + " wide and " + high + " high");
            }
            Bag b = new Bag(wide, high, false);
            b.read(in);
            opened.put(key, b);
        }
    }
}
