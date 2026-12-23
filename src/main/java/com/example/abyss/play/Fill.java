package com.example.abyss.play;

import com.example.abyss.item.Bag;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Rarity;
import com.example.abyss.world.gen.island.TownMap.Building;
import com.example.abyss.world.gen.island.TownMap.Fixture;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static com.example.abyss.item.Kind.*;

/** What is in the town's chests, crates, barrels and shelves and lies on its tables: worked out of where they stand, so nothing is kept of those nobody has opened. */
final class Fill {

    private Fill() {
    }

    /** Whose a building's things are, as people say it. */
    static String owner(Building b) {
        return switch (b.kind()) {
            case TOWN_HALL -> "the hall";
            case INN -> "the inn";
            case TAVERN -> "the tavern";
            case OUTFITTER -> "the outfitter";
            case CHANDLER -> "the chandler";
            case ASSAYER -> "the assayer";
            case MAP_HOUSE -> "the map house";
            case SMITHY -> "the smithy";
            case SAWMILL -> "the sawmill";
            case WASH_HOUSE -> "the wash house";
            case BAKERY -> "the bakery";
            case GRANARY -> "the granary";
            case MILL -> "the mill";
            case FARM -> "the farm";
            case LODGE -> "the hunters";
            case HEADQUARTERS -> "the delvers";
            case WAREHOUSE -> "the warehouse";
            case HARBOUR_OFFICE -> "the harbour";
            case BOAT_SHED -> "the boat shed";
            case LIGHTHOUSE -> "the lighthouse";
            case MARKET -> "the market";
            case QUARRY -> "the quarry";
            case BUILDING_SITE -> "the builders";
            case HOUSE, LONG_HOUSE, SMALL_HOUSE -> "somebody who lives here";
            case TENT -> "a delver";
            default -> "the town";
        };
    }

    static String name(Fixture f) {
        return switch (f.what()) {
            case CRATE -> "Crate";
            case BARREL -> "Barrel";
            case SHELVES -> "Shelves";
            case TABLE -> "Table";
            case CHEST -> "Chest";
            case HOARD -> "What he keeps";
            case EYE -> ""; // nothing to open
        };
    }

    /** An empty one of its size. */
    static Bag bag(Fixture f) {
        return switch (f.what()) {
            case CHEST, HOARD -> new Bag(10, 6, false);
            case BARREL -> new Bag(6, 8, false);
            case SHELVES -> new Bag(12, 6, false);
            default -> new Bag(10, 8, false);
        };
    }

    private static Random dice(long seed, Fixture f, int again) {
        long h = (seed * 31 + f.key()) * 0x9E3779B97F4A7C15L + again * 0xC2B2AE3D27D4EB4FL;
        return new Random(h ^ h >>> 29);
    }

    /** What is in it. {@code again} counts how often it has been filled anew. */
    static List<Item> of(long seed, Fixture f, int again) {
        Random r = dice(seed, f, again);
        String who = owner(f.in());
        List<Item> out = new ArrayList<>();
        switch (f.what()) {
            case CHEST -> {
                coins(out, 3 + r.nextInt(24), who);
                some(out, r, who, 1 + r.nextInt(3), LETTER, CANDLE, KNIFE, DRESSING, BOTTLE, APPLE, CLOTH, HIDE, BOOK);
                if (r.nextInt(6) == 0) {
                    out.add(new Item(FIND, 1, who));
                }
                if (r.nextInt(30) == 0) {
                    out.add(new Item(artifact(r, 2), 1, who)); // somebody's who came back up
                }
            }
            case HOARD -> {
                coins(out, 60 + r.nextInt(140), who);
                some(out, r, who, 2 + r.nextInt(3), FIND);
                out.add(new Item(artifact(r, 4), 1, who));
            }
            case SHELVES -> {
                switch (f.in().kind()) {
                    case INN, TAVERN -> some(out, r, who, 3 + r.nextInt(4), BOTTLE, BOTTLE, MUG, BREAD, CHEESE, BOWL);
                    case OUTFITTER, CHANDLER -> some(out, r, who, 4 + r.nextInt(3), LAMP, KNIFE, COIL, DRESSING, PICK, HOOD, CANDLE);
                    case ASSAYER -> some(out, r, who, 2 + r.nextInt(3), FIND, FIND, LEDGER, LETTER, BOTTLE);
                    case MAP_HOUSE -> some(out, r, who, 2 + r.nextInt(3), BOOK, LEDGER, LETTER, QUILL);
                    case HARBOUR_OFFICE -> some(out, r, who, 2 + r.nextInt(3), LEDGER, LETTER, QUILL, BOTTLE, CANDLE);
                    case LODGE -> some(out, r, who, 2 + r.nextInt(3), KNIFE, ARROW, ARROW, BOW, CHEESE, HIDE);
                    case HEADQUARTERS -> some(out, r, who, 3 + r.nextInt(3), COIL, LAMP, DRESSING, PEG, HAMMER, CANDLE, KNIFE);
                    default -> some(out, r, who, 1 + r.nextInt(4), BREAD, CHEESE, CANDLE, BOWL, MUG, APPLE, SPOON, BOTTLE);
                }
            }
            case BARREL -> {
                switch (f.in().kind()) {
                    case INN, TAVERN -> some(out, r, who, 2, MUG, BOTTLE);
                    case SMITHY, FARM -> {
                    } // water
                    case WAREHOUSE -> some(out, r, who, 1 + r.nextInt(3), FISH, BOTTLE, APPLE);
                    case BOAT_SHED, FISH_RACKS -> some(out, r, who, 1 + r.nextInt(3), FISH);
                    default -> some(out, r, who, r.nextInt(4), APPLE, APPLE, BREAD, CHEESE);
                }
            }
            case CRATE -> {
                switch (f.in().kind()) {
                    case WAREHOUSE, YARD, ROPE_STATION -> {
                        switch (r.nextInt(6)) {
                            case 0 -> some(out, r, who, 2 + r.nextInt(3), COIL);
                            case 1 -> some(out, r, who, 3 + r.nextInt(4), BOTTLE);
                            case 2 -> some(out, r, who, 2 + r.nextInt(3), CLOTH);
                            case 3 -> some(out, r, who, 1 + r.nextInt(3), BARS);
                            case 4 -> some(out, r, who, 3 + r.nextInt(4), LAMP, CANDLE, KNIFE);
                            default -> some(out, r, who, 3 + r.nextInt(3), HAMMER, PICK, SAW, TONGS);
                        }
                    }
                    case OUTFITTER, CHANDLER -> some(out, r, who, 2 + r.nextInt(3), COIL, LAMP, DRESSING, PICK, STAFF);
                    case QUARRY -> some(out, r, who, 1 + r.nextInt(2), POWDER);
                    case TENT -> {
                        coins(out, r.nextInt(12), who);
                        some(out, r, who, 1 + r.nextInt(3), HOOD, DRESSING, LAMP, KNIFE, FIND, LETTER);
                    }
                    default -> some(out, r, who, 1 + r.nextInt(3), APPLE, BREAD, CANDLE, HAMMER, COIL);
                }
            }
            case TABLE -> {
            }
        }
        return out;
    }

    /** What lies on a table. */
    static List<Item> on(long seed, Fixture f, int again) {
        Random r = dice(seed, f, again);
        String who = owner(f.in());
        List<Item> out = new ArrayList<>();
        boolean longer = Math.max(f.x1() - f.x0(), f.z1() - f.z0()) > 3;
        switch (f.in().kind()) {
            case INN, TAVERN -> some(out, r, who, longer ? 3 : 1 + r.nextInt(3), MUG, MUG, BOWL, BREAD, BOTTLE, CHEESE);
            case OUTFITTER, CHANDLER -> some(out, r, who, 3, LAMP, KNIFE, DRESSING, CANDLE, BOTTLE);
            case ASSAYER -> {
                some(out, r, who, 2, FIND, LEDGER, QUILL);
                if (r.nextInt(3) == 0) {
                    out.add(new Item(artifact(r, 1), 1, who));
                }
            }
            case TOWN_HALL -> {
                some(out, r, who, 1 + r.nextInt(2), QUILL, LETTER, LEDGER);
                if (r.nextInt(4) == 0) {
                    out.add(new Item(artifact(r, 3), 1, who));
                }
            }
            case MAP_HOUSE -> some(out, r, who, 2, BOOK, QUILL, LETTER, CANDLE);
            case HARBOUR_OFFICE -> some(out, r, who, 2, LEDGER, QUILL, LETTER);
            case LODGE -> some(out, r, who, 2, KNIFE, BREAD, MUG, ARROW);
            case HEADQUARTERS -> some(out, r, who, 3, MUG, LETTER, KNIFE, DRESSING, CANDLE);
            default -> some(out, r, who, 1 + r.nextInt(3), BREAD, APPLE, CANDLE, BOWL, MUG, LETTER, CHEESE, KNIFE);
        }
        return out;
    }

    private static final Kind[][] ARTIFACTS = new Kind[4][];

    static {
        for (int k = 0; k < 4; k++) {
            int rarity = k;
            ARTIFACTS[k] = java.util.Arrays.stream(Kind.values()).filter(i -> i.artifact() && i.sort != Kind.Sort.CURIO && i.rarity.ordinal() == rarity).toArray(Kind[]::new);
        }
    }

    /** One of the abyss's own, the likelier a rare one the higher {@code grand}; never one there is only one of, those are {@code Finds}'. */
    static Kind artifact(Random r, int grand) {
        int rarity = 0;
        while (rarity < Math.min(Rarity.UNIQUE.ordinal(), grand) && r.nextInt(10) < 2 + grand) {
            rarity++;
        }
        while (ARTIFACTS[rarity].length == 0) {
            rarity--;
        }
        return ARTIFACTS[rarity][r.nextInt(ARTIFACTS[rarity].length)];
    }

    private static void coins(List<Item> out, int n, String who) {
        if (n > 0) {
            out.add(new Item(COINS, n, who));
        }
    }

    private static void some(List<Item> out, Random r, String who, int n, Kind... of) {
        for (int k = 0; k < n; k++) {
            out.add(new Item(of[r.nextInt(of.length)], 1, who));
        }
    }
}
