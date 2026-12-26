package com.example.abyss.play;

import com.example.abyss.item.Belongings;
import com.example.abyss.item.Dealings;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Numbers;
import com.example.abyss.life.Folk;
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

    /** Who sells for the hall: they all have the same things, and what one sold none of them has. */
    private static final String STORE = "scribe";

    final Person who;
    final Town town;
    /** Which of the two camps below it is, or null ({@link Keepers#trade}). */
    private final String camp;
    boolean selling;
    private final List<Offer> offers = new ArrayList<>();

    Shop(Person who, Town town) {
        this.who = who;
        this.town = town;
        camp = town.play.keepers.trade(who);
        stock();
    }

    static boolean trades(Person p) {
        return p.isLeader() || Folk.shady(p) || switch (p.role()) {
            case "stallholder", "merchant", "outfitter", "innkeeper", "smith", "quarryman", "harbour clerk", "scribe", "baker", "butcher", "captain", "timber master", "hunter", "miller" -> true;
            default -> false;
        };
    }

    String title() {
        return who.called() + (selling ? ": what they'd buy" : ": for sale");
    }

    /** What the outfitter has one of, another each day. */
    private static final Kind[] FINERY = {ROBE, CREST, MANTLE, COWL};

    /** What somebody has on their shelves, whatever comes and goes in the piles. */
    private static Kind[] shelf(Person p, long day) {
        return switch (p.role()) {
            case "outfitter" -> new Kind[]{LAMP, TORCH, TORCH, CANDLE, CANDLE, CAP_LAMP, COIL, COIL, GRAPNEL, HAMMER, PEG, PEG, DRESSING, DRESSING, DRESSING, KNIFE, PICK, HOOD, WIDE_HAT, CAPE, GREATCOAT, QUILT, BOILED, FINERY[(int) Math.floorMod(day, FINERY.length)]};
            case "innkeeper" -> new Kind[]{MUG, MUG, MUG, BOWL, BOWL, BREAD, CHEESE, BOTTLE};
            case "smith" -> new Kind[]{PICK, HAMMER, AXE, KNIFE, SICKLE, PLATES};
            case "quarryman" -> new Kind[]{POWDER, POWDER, POWDER, FLARE, FLARE, FLARE, PICK};
            case "hunter" -> new Kind[]{BOW, ARROW, ARROW, ARROW, ARROW, HIDE};
            case "captain" -> new Kind[]{BOTTLE, BOTTLE, COIL, LAMP};
            case STORE -> store(day);
            case Folk.SMUGGLER -> {
                // What nobody in town would sell to just anybody.
                Random r = new Random(p.id().hashCode() * 31L + day * 7);
                yield new Kind[]{SWORD, POWDER, POWDER, COIL, DRESSING, Fill.artifact(r, 2)};
            }
            default -> new Kind[0];
        };
    }

    /**
     * What the hall's store has on a day: what every delver needs, what a base is built of, something to wear, a blood relic to carry, and a few
     * relics other delvers brought up, never one of the rarest. There is so much of each and no more until the next day.
     */
    private static Kind[] store(long day) {
        Random r = new Random(day * 0x9E3779B97F4A7C15L + 11);
        List<Kind> all = new ArrayList<>(List.of(LAMP, LAMP, TORCH, TORCH, TORCH, FLARE, COIL, COIL, COIL, GRAPNEL, HAMMER, PICK, PEG, PEG, PEG, DRESSING, DRESSING, DRESSING, KNIFE, BARS, BARS, BOARDS, BOARDS, CLOTH, HOOD, CAPE, GREATCOAT));
        all.add(FINERY[(int) Math.floorMod(day + 1, FINERY.length)]);
        all.add(BLOOD_RELIC);
        all.add(MENDING_THREAD); // they buy every spool that comes up, and sell them on
        all.add(MENDING_THREAD);
        for (int found = 0; found < 3; ) {
            Kind k = Fill.artifact(r, found);
            if (!all.contains(k)) {
                all.add(k);
                found++;
            }
        }
        return all.toArray(Kind[]::new);
    }

    /** What the camps have, carried down from the town: all of it things one needs on the way, and something to eat for whoever wants to remember what that is like. */
    private static final Kind[] STOVEPIPE = {LAMP, TORCH, TORCH, CANDLE, FLARE, COIL, COIL, COIL, PEG, PEG, HAMMER, DRESSING, DRESSING, BOWL, BOWL, BREAD, CHEESE, HOOD, GREATCOAT, PICK};
    private static final Kind[] LOW_LAMP = {LAMP, TORCH, CANDLE, COIL, COIL, PEG, DRESSING, DRESSING, DRESSING, MENDING_THREAD, POWDER, MUG, MUG, BOWL, BREAD, CLOTH, PAIL, QUILT, KNIFE};

    /** What is on the shelves of a camp: less from day to day once nobody comes down with anything, and nothing that the town is out of itself. */
    private Kind[] carried() {
        Kind[] all = camp.equals("low lamp") ? LOW_LAMP : STOVEPIPE;
        double there = town.play.keepers.supplied(who);
        for (int i = 0; i < all.length; i++) {
            Kind k = all[i];
            boolean out = town.heaps().stream().anyMatch(h -> h.kind() == k || small(h.kind()) == k) && town.heaps().stream().noneMatch(h -> (h.kind() == k || small(h.kind()) == k) && h.left() > 0);
            if (Math.floorMod(i * 7919 + 13, 100) / 100.0 >= there || out) {
                all = all.clone();
                all[i] = null;
            }
        }
        return all;
    }

    /** Whose shelves these are, for remembering what was sold off them today. */
    private String shelves() {
        return who.role().equals(STORE) ? "the hall" : who.id();
    }

    private void stock() {
        offers.clear();
        if (who.isLeader() || who.role().equals(Folk.CONTACT)) {
            return; // they only buy
        }
        long day = town.day();
        Kind[] shelf = camp != null ? carried() : shelf(who, day);
        for (int i = 0; i < shelf.length; i++) {
            if (shelf[i] == null || shelf[i] == BLOOD_RELIC && town.play.fate.hard()) {
                continue; // in such a world nobody has ever seen one
            }
            if (!town.sold(shelves(), i)) {
                Item item = new Item(shelf[i]);
                item = item.times(Math.max(item.count(), Numbers.several(shelf[i])));
                offers.add(new Offer(item, price(item, camp != null ? Keepers.ASKS : 1), null, false, i));
            }
        }
        if (camp != null) {
            return; // the piles are up in the town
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
                offers.add(new Offer(item, price(item, port ? Numbers.PORT_PRICE : 1), h, false, -1));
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
        return who.role().equals(STORE) || Folk.shady(who) ? Numbers.leaderWants(i) : (int) Math.max(1, Math.round(Numbers.worth(i.kind()) * i.count() * share));
    }

    /** Whether they have to do with such a thing. */
    private boolean deals(Kind k) {
        if (camp != null) {
            return k.artifact() || k.sort == Kind.Sort.CURIO;
        }
        return switch (who.role()) {
            case STORE, "leader", Folk.CONTACT -> k.artifact() || k.sort == Kind.Sort.CURIO;
            // Anything small enough to go under a coat.
            case Folk.SMUGGLER -> k.artifact() || k.sort == Kind.Sort.CURIO || k == SWORD || k == POWDER || k == BLOOD_RELIC;
            case "stallholder" -> k.sort == Kind.Sort.FOOD;
            case "innkeeper" -> k.sort == Kind.Sort.FOOD || k == KEG || k == GAME;
            case "outfitter" -> k.sort == Kind.Sort.TOOL || k.sort == Kind.Sort.CLOTHES || k == HIDE || k == CLOTH;
            case "smith" -> k == BARS || k == PICK || k == HAMMER || k == AXE || k == SICKLE || k == TONGS || k == SWORD || k == SPEAR || k == KNIFE || k == CLEAVER || k == SAW || k == PLATES;
            case "quarryman" -> k == STONE || k == POWDER || k == PICK || k == FLARE;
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
            return Math.max(1, (int) (Numbers.worth(i.kind()) * i.count() * Numbers.CAPTAIN));
        }
        boolean known = town.play.own.knows(i.kind());
        if (Folk.shady(who)) {
            return town.play.dealings.unseen(i, known, i.kind().artifact() || i.kind().sort == Kind.Sort.CURIO ? Dealers.share(who) : Numbers.SMUGGLER_ORDINARY);
        }
        if (camp != null) {
            return i.stolen() ? 0 : (int) Math.max(1, town.play.dealings.hall(i, known) * Keepers.GIVES); // it still has to be carried up
        }
        return i.stolen() ? 0 : who.isLeader() || who.role().equals(STORE) ? town.play.dealings.hall(i, known) : Numbers.traderPays(i);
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

    /** What comes of having sold them something. */
    private void sold(Item i, int coins) {
        Dealings all = town.play.dealings;
        if (Folk.shady(who)) {
            all.unseen(coins);
        } else if (camp != null || who.isLeader() || who.role().equals(STORE)) {
            all.toHall(i, Play.ME);
            if (who.isLeader()) {
                town.play.close(); // that is worth watching
                town.ate(who, i);
            }
        }
    }

    /** One of something, if it is several. */
    private static Item one(Item i) {
        return i.many() ? i.times(1) : i;
    }

    /** What they point at changes hands: one of it, or when they sell, {@code all} of the stack. */
    void deal(Spread.Slot slot, boolean all) {
        if (selling) {
            sell(slot.item(), all);
        } else {
            buy(slot);
        }
    }

    void sell(Item i, boolean all) {
        Play play = town.play;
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
        int more = who.isLeader() || who.role().equals(STORE) ? play.dealings.isNew(i) : 0;
        play.say("+" + gives + " coins" + (more > 0 ? ", " + more + " of them for something new here" : ""));
        sold(i.times(n), gives);
    }

    private void buy(Spread.Slot slot) {
        Play play = town.play;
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
                town.sells(shelves(), o.shelf);
            }
        }
        stock();
    }
}
