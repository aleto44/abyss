package com.example.abyss.life;

import com.example.abyss.item.Bag;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Numbers;

import java.util.Random;

/** What people have on them besides what they carry to be seen: money, and what goes with who they are. */
final class Pockets {

    private Pockets() {
    }

    /** An empty one: every delver has the same bag, everybody else what their clothes hold. */
    static Bag empty(int delver) {
        return delver >= 0 ? new Bag(Numbers.BAG_WIDE, Numbers.BAG_HIGH, true) : new Bag(6, 5, true);
    }

    static Bag of(String role, int delver, int guard, int dice) {
        Random r = new Random(dice * 0x9E3779B97F4A7C15L);
        Bag b = empty(delver);
        int coins = switch (role) {
            case "child" -> r.nextInt(3);
            case "merchant", "scribe", "assayer", "timber master", "captain", "harbour clerk", "innkeeper" -> 20 + r.nextInt(45);
            case "stallholder", "smith", "outfitter", "miller", "butcher", "master builder", "map keeper", "ledger keeper", "lift keeper" -> 10 + r.nextInt(25);
            default -> guard >= 0 ? 8 + guard * 14 + r.nextInt(14) : delver >= 0 ? 4 + delver * delver * 12 + r.nextInt(12 + delver * 14) : 2 + r.nextInt(12);
        };
        put(b, coins == 0 ? null : new Item(Kind.COINS, coins, role));
        String who = role;
        if (role.equals("child")) {
            put(b, item(r.nextBoolean() ? Kind.APPLE : Kind.CANDLE, who));
            return b;
        }
        switch (r.nextInt(6)) {
            // No delver eats: their helmet feeds them.
            case 0 -> put(b, delver >= 0 ? null : item(Kind.APPLE, who));
            case 1 -> put(b, delver >= 0 ? null : item(Kind.BREAD, who));
            case 2 -> put(b, item(Kind.LETTER, who));
            case 3 -> put(b, item(Kind.CANDLE, who));
            default -> {
            }
        }
        switch (role) {
            case "smith", "stone cutter", "carpenter", "boat builder", "mason", "unpacker", "packer" -> put(b, item(Kind.HAMMER, who));
            case "lumberjack", "log carrier" -> put(b, item(Kind.AXE, who));
            case "quarryman" -> {
                put(b, item(Kind.PICK, who));
                put(b, item(Kind.POWDER, who));
            }
            case "butcher" -> put(b, item(Kind.CLEAVER, who));
            case "hunter" -> {
                put(b, item(Kind.BOW, who));
                for (int k = 2 + r.nextInt(4); k > 0; k--) {
                    put(b, item(Kind.ARROW, who));
                }
            }
            case "reaper" -> put(b, item(Kind.SICKLE, who));
            case "scribe", "market clerk", "harbour clerk", "lift keeper" -> put(b, item(Kind.QUILL, who));
            case "servant", "finds sorter", "weigher" -> put(b, r.nextInt(3) == 0 ? item(Kind.trinket(r.nextInt(64)), who) : null);
            case "innkeeper" -> put(b, item(Kind.BOTTLE, who));
            case "goatherd" -> put(b, item(Kind.CHEESE, who));
            default -> {
            }
        }
        if (role.equals("servant")) {
            put(b, item(Kind.KEY, who));
        }
        if (guard >= 0) {
            put(b, item(Kind.DRESSING, who));
        }
        if (delver >= 0) {
            put(b, item(Kind.DRESSING, who));
            put(b, item(delver > 1 ? Kind.COIL : Kind.LAMP, who));
            for (int k = r.nextInt(1 + delver); k >= 0; k--) {
                put(b, item(Kind.trinket(r.nextInt(64)), who));
            }
            // What they haven't sold yet: the deeper they go, the likelier it is something.
            if (r.nextInt(8) < delver) {
                Kind[] have = {Kind.DEPTH_METER, Kind.BREATH_ANCHOR, Kind.LIMPET_GRIP, Kind.SMALL_WEATHER, Kind.FLOATER_SACS, Kind.PASSENGER, Kind.JAR_OF_QUIET, Kind.UPWARD_BUCKET};
                put(b, item(have[r.nextInt(have.length)], who));
            }
        } else if (r.nextInt(9) == 0) {
            put(b, item(Kind.KNIFE, who));
        }
        return b;
    }

    private static Item item(Kind k, String who) {
        return new Item(k, 1, who);
    }

    private static void put(Bag b, Item i) {
        if (i != null) {
            b.put(i);
        }
    }
}
