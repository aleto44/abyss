package com.example.abyss.play;

import com.example.abyss.item.Belongings;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Numbers;
import com.example.abyss.life.Heap;
import com.example.abyss.life.Person;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

import static com.example.abyss.item.Kind.*;

/**
 * What somebody sells and buys. What they buy is gone: it doesn't come back onto their shelves or the piles. The goods of the town come out of the piles that lie there, so what the carriers haven't brought
 * can't be bought; what a shop has besides is there again every day. What things cost is in {@link Numbers}.
 */
final class Shop {

    /** Something for sale. {@code heap} is where it comes from, and null for the shop's own. */
    private record Offer(Item item, int price, Heap heap, boolean part, int shelf) {
    }

    /** What the assayer asks for a look at something. */
    static final int LOOK = 25;
    /** Whoever sails doesn't ask where something is from, but pays like it. */
    private static final double SMUGGLED = 0.25;

    final Person who;
    final Town town;
    boolean selling;
    private final List<Offer> offers = new ArrayList<>();

    Shop(Person who, Town town) {
        this.who = who;
        this.town = town;
        stock();
    }

    static boolean trades(Person p) {
        return switch (p.role()) {
            case "stallholder", "merchant", "outfitter", "innkeeper", "smith", "quarryman", "harbour clerk", "scribe", "baker", "butcher", "captain", "timber master", "hunter", "miller" -> true;
            default -> false;
        };
    }

    String title() {
        return who.name() + ", " + who.role() + (selling ? ": what they'd buy" : ": for sale");
    }

    /** What the outfitter has one of, another each day. */
    private static final Kind[] FINERY = {ROBE, CREST, MANTLE, COWL};

    /** What somebody has on their shelves, whatever comes and goes in the piles. */
    private static Kind[] shelf(Person p, long day) {
        return switch (p.role()) {
            case "outfitter" -> new Kind[]{LAMP, COIL, KNIFE, PICK, DRESSING, DRESSING, DRESSING, HAMMER, HOOD, WIDE_HAT, CAPE, GREATCOAT, FINERY[(int) Math.floorMod(day, FINERY.length)]};
            case "innkeeper" -> new Kind[]{MUG, MUG, MUG, BOWL, BOWL, BREAD, CHEESE, BOTTLE};
            case "smith" -> new Kind[]{PICK, HAMMER, AXE, KNIFE, SICKLE};
            case "quarryman" -> new Kind[]{POWDER, POWDER, POWDER, PICK};
            case "hunter" -> new Kind[]{BOW, ARROW, ARROW, ARROW, ARROW, HIDE};
            case "captain" -> new Kind[]{BOTTLE, BOTTLE, COIL, LAMP};
            case "scribe" -> {
                // What he has had enough of for now.
                Random r = new Random(p.id().hashCode() * 31L + day);
                yield new Kind[]{Fill.artifact(r, 1), Fill.artifact(r, 2), Fill.artifact(r, 2)};
            }
            default -> new Kind[0];
        };
    }

    private void stock() {
        offers.clear();
        long day = town.day();
        Kind[] shelf = shelf(who, day);
        for (int i = 0; i < shelf.length; i++) {
            if (!town.sold(who, i)) {
                Item item = new Item(shelf[i]);
                offers.add(new Offer(item, price(item, 1), null, false, i));
            }
        }
        boolean port = who.role().equals("harbour clerk");
        List<Heap> near = new ArrayList<>();
        for (Heap h : town.heaps()) {
            if (deals(h.kind()) && Math.abs(h.y() - who.y()) < 5 && h.near(who.x(), who.z(), port ? 60 : who.role().equals("timber master") ? 25 : 6)) {
                near.add(h);
            }
        }
        near.sort(Comparator.comparingDouble(h -> Math.hypot(h.x() - who.x(), h.z() - who.z())));
        int most = port || who.role().equals("timber master") ? 14 : who.role().equals("merchant") ? 1 : 2;
        for (Heap h : near.subList(0, Math.min(most, near.size()))) {
            int left = h.left();
            Kind small = small(h.kind());
            if (small != null) {
                for (int i = 0; i < Math.min(5, left * h.parts()); i++) {
                    Item item = new Item(small);
                    offers.add(new Offer(item, price(item, 1), h, true, -1));
                }
            }
            for (int i = 0; i < Math.min(port ? 1 : 3, left); i++) {
                Item item = new Item(h.kind());
                offers.add(new Offer(item, price(item, port ? 0.8 : 1), h, false, -1));
            }
        }
    }

    /** What one gets who doesn't want all of it. */
    private static Kind small(Kind k) {
        return switch (k) {
            case LOAF -> BREAD;
            case CATCH -> FISH;
            case BASKET -> APPLE;
            case KEG -> BOTTLE;
            default -> null;
        };
    }

    private int price(Item i, double share) {
        if (town.free()) {
            return 0; // they'd rather have you go
        }
        return who.role().equals("scribe") ? Numbers.leaderWants(i) : (int) Math.max(1, Math.round(Numbers.worth(i.kind()) * i.count() * share));
    }

    /** Whether they have to do with such a thing. */
    private boolean deals(Kind k) {
        return switch (who.role()) {
            case "scribe" -> k.artifact() || k.sort == Kind.Sort.CURIO;
            case "stallholder" -> k.sort == Kind.Sort.FOOD;
            case "innkeeper" -> k.sort == Kind.Sort.FOOD || k == KEG || k == GAME;
            case "outfitter" -> k.sort == Kind.Sort.TOOL || k.sort == Kind.Sort.CLOTHES || k == HIDE || k == CLOTH;
            case "smith" -> k == BARS || k == PICK || k == HAMMER || k == AXE || k == SICKLE || k == TONGS || k == SWORD || k == SPEAR || k == KNIFE || k == CLEAVER || k == SAW;
            case "quarryman" -> k == STONE || k == POWDER || k == PICK;
            case "timber master" -> k == BOARDS || k == LOG || k == SAW || k == AXE;
            case "merchant", "harbour clerk" -> k.sort == Kind.Sort.GOODS && k != PACK && k != LOG && k != STONE && k != CHEST && k != CASE || k == COIL || k == BOTTLE || k == LAMP;
            case "baker" -> k == LOAF || k == BREAD || k == FLOUR;
            case "miller" -> k == FLOUR || k == SHEAF;
            case "butcher", "hunter" -> k == GAME || k == MEAT || k == HIDE || k == ARROW || k == BOW;
            case "captain" -> k != COINS;
            default -> false;
        };
    }

    /** What they give for something; 0 if they don't want it. */
    int gives(Item i) {
        if (i.kind() == COINS || !deals(i.kind())) {
            return 0;
        }
        if (who.role().equals("captain")) {
            return Math.max(1, (int) (Numbers.worth(i.kind()) * i.count() * SMUGGLED));
        }
        return i.stolen() ? 0 : who.role().equals("scribe") ? Numbers.leaderPays(i, town.play.own.knows(i.kind())) : Numbers.traderPays(i);
    }

    void lay(Spread s) {
        s.title = title();
        Belongings own = town.play.own;
        if (selling) {
            List<Item> all = own.all().stream().filter(i -> i.kind() != COINS).toList();
            s.rows(all, all.stream().map(i -> gives(one(i))).toList());
        } else {
            s.rows(offers.stream().map(Offer::item).toList(), offers.stream().map(Offer::price).toList());
        }
    }

    /** One of something, if it is several. */
    private static Item one(Item i) {
        return i.many() ? i.times(1) : i;
    }

    /** What they point at changes hands: one of it, or when they sell, {@code all} of the stack. */
    void deal(Spread.Slot slot, boolean all) {
        Play play = town.play;
        if (selling) {
            Item i = slot.item();
            int gives = gives(one(i));
            if (gives == 0) {
                play.say(i.stolen() && deals(i.kind()) ? "\"I know that mark. Take it back where you got it.\"" : "They don't want it.");
                return;
            }
            int n = i.many() ? all ? i.count() : 1 : i.count();
            if (play.own.part(i, n) == null) {
                return;
            }
            gives *= i.many() ? n : 1;
            play.own.bag.put(Item.coins(gives));
            play.say("+" + gives + " coins");
        } else {
            Offer o = null;
            for (Offer x : offers) {
                o = x.item == slot.item() ? x : o;
            }
            if (o == null) {
                return;
            }
            if (play.own.bag.coins() < o.price) {
                play.say("You haven't got " + o.price + " coins.");
                return;
            }
            if (!play.room(o.item)) {
                return;
            }
            if (o.heap != null && o.heap.take(o.part) == null) {
                play.say("Somebody else had the last one.");
            } else {
                play.own.bag.pay(o.price);
                if (o.price > 0) {
                    town.folk.pockets(who).put(Item.coins(o.price));
                }
                play.own.pocket(o.item);
                if (o.shelf >= 0) {
                    town.sells(who, o.shelf);
                }
            }
            stock();
        }
    }
}
