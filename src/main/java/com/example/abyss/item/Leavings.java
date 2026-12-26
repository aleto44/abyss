package com.example.abyss.item;

import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.places.Dice;
import com.example.abyss.world.gen.places.Place;
import com.example.abyss.world.gen.places.Place.What;
import com.example.abyss.world.gen.places.Story;
import com.example.abyss.world.gen.places.Story.Ending;
import com.example.abyss.world.gen.places.Story.Maker;

import java.util.ArrayList;
import java.util.List;

import static com.example.abyss.item.Kind.*;

/**
 * What people left behind below: in the boxes and pots of a {@link Place}, in the bags of those who died there, and lying about. Worked out from who they were,
 * what became of the place, how long ago, how deep it is and the number of the thing it is in, so nothing is kept of what nobody has opened.
 * <p>
 * All of it is in the lists here: whatever is new in the game and might have been carried down gets a row. How deep it is says how good the best of it can be
 * ({@link #best}), not how good it is. A legendary one ({@link Rarity#LEGENDARY}) is never among it: those have places of their own
 * ({@link Finds}).
 */
public final class Leavings {

    private Leavings() {
    }

    /**
     * One sort of thing that gets left behind.
     *
     * @param often how often, against the others in its list
     * @param most  how many of it there are together at most
     * @param in    the only layer it turns up in, or null
     */
    private record Row(Kind kind, int often, int most, Layer in) {
    }

    private static Row row(Kind kind, int often, int most) {
        return new Row(kind, often, most, null);
    }

    private static Row sea(Kind kind, int often, int most) {
        return new Row(kind, often, most, Layer.OCEANIA);
    }

    // ------------------------------------------------------------------ the lists

    /** Delvers of today: what the outfitter sold them. */
    private static final Row[] TOWN_BAG = {row(DRESSING, 6, 3), row(CANDLE, 5, 4), row(COIL, 4, 1), row(LAMP, 3, 1), row(KNIFE, 3, 1), row(BOTTLE, 2, 1), row(LETTER, 3, 2),
            row(TORCH, 2, 3), row(HOOD, 2, 1), row(BOW, 2, 1), row(PICK, 1, 1), row(HAMMER, 1, 1), row(POWDER, 1, 1)};
    private static final Row[] TOWN_STORE = {row(CANDLE, 5, 6), row(COIL, 4, 1), row(GRAPNEL, 1, 1), row(DRESSING, 4, 3), row(BOTTLE, 3, 3), row(LAMP, 2, 1), row(PICK, 2, 1), row(HAMMER, 2, 1),
            row(TORCH, 2, 5), row(CAP_LAMP, 1, 1), row(CLOTH, 1, 1), row(HIDE, 1, 2), row(AXE, 1, 1), row(POWDER, 1, 1), sea(NET, 3, 1), sea(PADDLE, 3, 1)};
    private static final Row[] TOWN_CHEST = {row(DRESSING, 4, 4), row(LAMP, 2, 1), row(KNIFE, 2, 1), row(POWDER, 2, 1), row(LETTER, 2, 3), row(BOW, 2, 1), row(CAPE, 1, 1),
            row(GREATCOAT, 1, 1), row(COIL, 2, 1), row(QUILT, 1, 1), row(BOILED, 1, 1)};

    /** The companies: stores for many, and what was to pay them. */
    private static final Row[] COMPANY_BAG = {row(CANDLE, 5, 5), row(KNIFE, 4, 1), row(LETTER, 3, 3), row(LAMP, 2, 1), row(COIL, 2, 1), row(PICK, 2, 1), row(BOTTLE, 2, 1),
            row(DRESSING, 2, 2), row(HAMMER, 1, 1)};
    private static final Row[] COMPANY_STORE = {row(BARS, 4, 3), row(CANDLE, 4, 10), row(PICK, 3, 2), row(HAMMER, 3, 2), row(COIL, 3, 2), row(GRAPNEL, 1, 1), row(POWDER, 3, 2), row(BOTTLE, 3, 3),
            row(AXE, 2, 1), row(TORCH, 2, 5), row(FLARE, 2, 3), row(CAP_LAMP, 1, 1), row(CLOTH, 1, 1), row(SAW, 1, 1), row(PAIL, 1, 1), row(TONGS, 1, 1), sea(NET, 4, 1), sea(PADDLE, 3, 1)};
    private static final Row[] COMPANY_CHEST = {row(LETTER, 3, 5), row(LEDGER, 3, 1), row(CANDLE, 2, 6), row(POWDER, 2, 1), row(DRESSING, 2, 3), row(SPEAR, 1, 1), row(GREATCOAT, 1, 1),
            row(COWL, 1, 1), row(PLATES, 1, 1), row(QUILT, 1, 1)};

    /** The first who went down: little, and each of it chosen. */
    private static final Row[] FIRST_BAG = {row(KNIFE, 4, 1), row(HIDE, 1, 1), row(COIL, 2, 1), row(CREST, 1, 1)};
    private static final Row[] FIRST_STORE = {row(HIDE, 3, 1), row(KNIFE, 3, 1), row(COIL, 2, 1), row(AXE, 2, 1), row(SICKLE, 1, 1), row(STAFF, 1, 1), sea(NET, 3, 1), sea(PADDLE, 3, 1)};
    private static final Row[] FIRST_CHEST = {row(KNIFE, 3, 1), row(MANTLE, 2, 1), row(CREST, 2, 1), row(SPEAR, 1, 1)};

    /** Those who keep a house below: what one needs there, and nothing anybody would come down for. */
    private static final Row[] KEPT_SHELF = {row(BOTTLE, 4, 3), row(CANDLE, 4, 6), row(MUG, 3, 1), row(DRESSING, 3, 2), row(CHEESE, 1, 2), row(SPOON, 1, 1)};
    private static final Row[] KEPT_STORE = {row(CANDLE, 4, 8), row(DRESSING, 3, 3), row(COIL, 3, 1), row(LAMP, 2, 1), row(BOTTLE, 2, 3), row(PAIL, 1, 1), row(CLOTH, 1, 1),
            row(KNIFE, 1, 1), sea(NET, 2, 1), sea(FISH, 2, 2)};

    /** What lies about, by what for. */
    private static final Row[] TOWN_LIGHT = {row(LAMP, 2, 1), row(CANDLE, 2, 1), row(TORCH, 1, 1)};
    private static final Row[] ELDER_LIGHT = {row(GLOWCAP, 1, 1)};
    private static final Row[] TOWN_TOOL = {row(KNIFE, 3, 1), row(PICK, 3, 1), row(HAMMER, 3, 1), row(AXE, 2, 1), row(STAFF, 2, 1), row(BOW, 1, 1), sea(PADDLE, 4, 1), sea(ROD, 2, 1)};
    private static final Row[] TOWN_STUFF = {row(COIL, 4, 1), row(DRESSING, 3, 1), row(BOTTLE, 3, 1), row(LETTER, 2, 1), row(HOOD, 1, 1), row(PAIL, 1, 1), sea(NET, 3, 1)};
    private static final Row[] COMPANY_LIGHT = {row(LAMP, 1, 1), row(CANDLE, 2, 1)};
    private static final Row[] COMPANY_TOOL = {row(PICK, 4, 1), row(HAMMER, 4, 1), row(AXE, 2, 1), row(KNIFE, 1, 1), row(SAW, 1, 1), sea(PADDLE, 4, 1)};
    private static final Row[] COMPANY_STUFF = {row(BOTTLE, 3, 1), row(COIL, 3, 1), row(PAIL, 2, 1), row(BARS, 1, 1), row(CLOTH, 1, 1), sea(NET, 3, 1)};
    private static final Row[] FIRST_TOOL = {row(KNIFE, 3, 1), row(STAFF, 2, 1), row(SPEAR, 2, 1), row(AXE, 1, 1), sea(PADDLE, 3, 1)};
    private static final Row[] FIRST_STUFF = {row(HIDE, 3, 1), row(COIL, 1, 1), sea(NET, 2, 1)};

    // ------------------------------------------------------------------ how much, and how good

    /** How deep a place is, from 0 at the rim to 1 at the bottom of the world. */
    static double depth(Place p) {
        return Math.clamp(-p.y / -Layer.BOTTOM, 0.0, 1.0);
    }

    /** The rarest there can be among what was left so deep: whoever had better, nearer the rim, carried it home. */
    static Rarity best(double depth) {
        double y = depth * Layer.BOTTOM;
        return y > Layer.FOREST_DEPTHS.getYStart() ? Rarity.COMMON : y > Layer.CLOUD_FLOOR.getYStart() ? Rarity.RARE : Rarity.UNIQUE;
    }

    /** How likely there is an artifact in something, by what it is, who had it and how deep. */
    static double artifacts(What in, Maker by, double depth) {
        double lid = 0.04 + 0.26 * depth;
        return in == What.STONE_BOX && by == Maker.ELDER ? 1.4 * lid : in == What.CHEST || in == What.STONE_BOX ? lid : 0.4 * lid;
    }

    /** The same for the bag of somebody who died there: they had it with them. */
    static double carried(double depth) {
        return 0.08 + 0.42 * depth;
    }

    /** What is worth picking up at a glance: an artifact this often, else a small find. */
    static double prize(double depth) {
        return 0.06 + 0.3 * depth;
    }

    /** One of the abyss's own, as rare as it can be so deep and no rarer. */
    private static Kind artifact(Dice d, double depth) {
        Kind k;
        do {
            k = Finds.artifact(d.next(), depth);
        } while (k.rarity.compareTo(best(depth)) > 0);
        return k;
    }

    /** How much of a sort of thing is gone after the longest time there is, lying open: iron lasts, paper doesn't. */
    private static double rots(Kind k) {
        return switch (k) {
            case LETTER, LEDGER -> 0.95;
            case DRESSING, CLOTH, HOOD, CAPE, COWL -> 0.75;
            case COIL, NET, HIDE, GREATCOAT, MANTLE, CHEESE -> 0.55;
            case CANDLE, POWDER, ARROW, BOW, CREST -> 0.4;
            case STAFF, SPEAR, PADDLE, ROD -> 0.25;
            case BOTTLE, FIND, WARM_SPOON, DOWNHILL_MARBLE, WET_MATCH, LOYAL_COIN, DRY_SOCK, FRIENDS_WHISTLE, COINS -> 0;
            default -> 0.1;
        };
    }

    /** Whether something came through it all. */
    private static boolean lasted(Dice d, Kind k, Story s, boolean shut) {
        double gone = rots(k) * s.old() * (shut ? 0.4 : 1);
        if (s.ending() == Ending.FLOODED && rots(k) > 0.35) {
            gone = Math.max(gone, shut ? 0.5 : 0.85);
        }
        return !d.chance(gone);
    }

    // ------------------------------------------------------------------ boxes, bags, and what lies about

    /** An empty one of its size, in slots. */
    public static Bag bag(What what) {
        return switch (what) {
            case CHEST -> new Bag(10, 6, false);
            case BARREL -> new Bag(6, 8, false);
            case SHELF -> new Bag(12, 6, false);
            case SACK -> new Bag(6, 6, false);
            case STONE_BOX -> new Bag(8, 5, false);
            case POT -> new Bag(4, 5, false);
            case CRATE -> new Bag(10, 8, false);
        };
    }

    /** The artifacts in something, thrown for as often as the {@link Party} wants: the first time as for one alone. */
    private static void artifacts(Bag bag, Dice d, double chance, double depth, Party party) {
        for (int nr = 0; nr < party.throwsFor(); nr++) {
            Dice own = nr == 0 ? d : d.fork(100 + nr);
            if (own.chance(chance * party.share(nr))) {
                bag.put(new Item(artifact(own.fork(2), depth)));
            }
        }
    }

    public static Bag in(Place p, Place.Holder h) {
        return in(p, h, Party.ALONE);
    }

    /** What is in a box, a pot, on a shelf. */
    public static Bag in(Place p, Place.Holder h, Party party) {
        Dice d = new Dice(h.hash());
        Bag bag = bag(h.what());
        Maker by = p.story.maker();
        double depth = depth(p);
        if (p.kept()) {
            Row[] of = h.what() == What.SHELF ? KEPT_SHELF : KEPT_STORE;
            some(bag, d.fork(1), of, p, h.what() == What.POT || h.what() == What.SACK ? 1 : 2 + d.below(3), 1, true, owner(p));
            return bag;
        }
        boolean lid = h.what() == What.CHEST || h.what() == What.STONE_BOX;
        artifacts(bag, d, artifacts(h.what(), by, depth) * h.worth(), depth, party);
        if (by != Maker.ELDER) {
            Row[] of = switch (by) {
                case TOWN -> lid ? TOWN_CHEST : TOWN_STORE;
                case COMPANY -> lid ? COMPANY_CHEST : COMPANY_STORE;
                default -> lid ? FIRST_CHEST : FIRST_STORE;
            };
            int n = switch (h.what()) {
                case CRATE, SHELF -> 1 + d.below(4);
                case CHEST -> 1 + d.below(3);
                case BARREL -> 1 + d.below(2);
                case STONE_BOX -> d.below(3);
                case SACK, POT -> d.below(2);
            };
            some(bag, d.fork(1), of, p, by == Maker.FIRST ? Math.min(n, 2) : n, h.worth(), lid, Item.NOBODY);
        }
        if (lid && d.chance(h.worth())) {
            // What they had together already when they stopped: there is more to be had further down.
            double full = by == Maker.COMPANY ? 1 : by == Maker.ELDER ? 0.8 : 0.6;
            finds(bag, d.fork(3), full * (0.8 + 4 * depth) * party.more);
            if (by == Maker.COMPANY && d.chance(0.6)) {
                bag.put(Item.coins(12 + d.below(50))); // pay
            } else if (by == Maker.TOWN && d.chance(0.5)) {
                bag.put(Item.coins(3 + d.below(20)));
            }
        } else if (by == Maker.ELDER && d.chance(0.2 + 0.3 * depth)) {
            bag.put(new Item(Kind.trinket(d.below(64))));
        }
        return bag;
    }

    public static Bag on(Place p, Place.Dead who) {
        return on(p, who, Party.ALONE);
    }

    /** What somebody who died there has in their bag. */
    public static Bag on(Place p, Place.Dead who, Party party) {
        Dice d = new Dice(who.hash());
        Bag bag = new Bag(Numbers.BAG_WIDE, Numbers.BAG_HIGH, false);
        Maker by = p.story.maker();
        double depth = depth(p);
        // Who came by before did not leave them much.
        double left = p.story.ending() == Ending.ROBBED ? 0.35 : 1;
        artifacts(bag, d, carried(depth) * left, depth, party);
        if (by != Maker.ELDER) {
            Row[] of = by == Maker.TOWN ? TOWN_BAG : by == Maker.COMPANY ? COMPANY_BAG : FIRST_BAG;
            some(bag, d.fork(1), of, p, by == Maker.FIRST ? 1 + d.below(2) : 2 + d.below(3), left, true, Item.NOBODY);
            if (by != Maker.FIRST && d.chance(0.7 * left)) {
                bag.put(Item.coins(1 + d.below(by == Maker.TOWN ? 14 : 25)));
            }
        }
        if (d.chance(0.75 * left)) {
            finds(bag, d.fork(3), (0.7 + 2.5 * depth) * party.more);
        }
        return bag;
    }

    public static Kind lies(Place p, Place.Loose l) {
        return lies(p, l, Party.ALONE);
    }

    /** What it is that lies about somewhere; null if there is nothing left of it. */
    public static Kind lies(Place p, Place.Loose l, Party party) {
        if (p.kept()) {
            return null;
        }
        Dice d = new Dice(l.hash());
        double depth = depth(p);
        Maker by = p.story.maker();
        Row[] of = switch (l.role()) {
            case PRIZE -> null;
            case LIGHT -> by == Maker.TOWN ? TOWN_LIGHT : by == Maker.COMPANY ? COMPANY_LIGHT : ELDER_LIGHT; // before that they went by what shines of itself
            case TOOL -> by == Maker.TOWN ? TOWN_TOOL : by == Maker.COMPANY ? COMPANY_TOOL : by == Maker.FIRST ? FIRST_TOOL : null;
            case STUFF -> by == Maker.TOWN ? TOWN_STUFF : by == Maker.COMPANY ? COMPANY_STUFF : by == Maker.FIRST ? FIRST_STUFF : null;
        };
        if (of != null) {
            Kind k = pick(d, there(of, p.layer)).kind();
            return lasted(d, k, p.story, false) ? k : null;
        }
        return l.role() == Place.Role.PRIZE && d.chance(prize(depth) * party.more) ? artifact(d.fork(2), depth) : l.role() == Place.Role.TOOL && by == Maker.ELDER ? null : Kind.trinket(d.below(64));
    }

    /** Whose the things in a house below are, as people say it. */
    public static String owner(Place p) {
        return p.name.startsWith("The ") ? "the " + p.name.substring(4) : p.name;
    }

    // ------------------------------------------------------------------ drawing lots

    /** Puts so many sorts of things out of a list in a bag, each if it is still there and there is room. */
    private static void some(Bag bag, Dice d, Row[] of, Place p, int n, double left, boolean shut, String owner) {
        List<Row> there = there(of, p.layer);
        for (int k = 0; k < n && !there.isEmpty(); k++) {
            Row r = pick(d, there);
            there.remove(r);
            int many = 1 + d.below(r.most);
            boolean still = d.chance(left);
            if (!still || !lasted(d, r.kind, p.story, shut)) {
                continue;
            }
            if (r.kind.stack > 1) {
                bag.add(new Item(r.kind, many, owner));
            } else {
                for (int i = 0; i < many; i++) {
                    bag.add(new Item(r.kind, 1, owner));
                }
            }
            if (r.kind == BOW) {
                bag.add(new Item(ARROW, 2 + d.below(9), owner));
            }
        }
    }

    /** What of a list there is in a layer. */
    private static List<Row> there(Row[] of, Layer layer) {
        List<Row> there = new ArrayList<>();
        for (Row r : of) {
            if (r.in == null || r.in == layer) {
                there.add(r);
            }
        }
        return there;
    }

    private static Row pick(Dice d, List<Row> of) {
        int all = 0;
        for (Row r : of) {
            all += r.often;
        }
        int at = d.below(all);
        for (Row r : of) {
            at -= r.often;
            if (at < 0) {
                return r;
            }
        }
        throw new IllegalStateException("an empty list");
    }

    /** Small finds, about so many. */
    private static void finds(Bag bag, Dice d, double about) {
        int n = (int) (about * d.between(0.3, 1.7) + d.unit());
        while (n > 0) {
            int some = Math.min(n, 1 + d.below(2));
            bag.add(new Item(Kind.trinket(d.below(64)), some, Item.NOBODY));
            n -= some;
        }
    }
}
