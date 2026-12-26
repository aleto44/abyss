package com.example.abyss.delve;

import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Rarity;
import com.example.abyss.world.gen.Layer;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * What the other delvers live through while nobody is near them. Every few hours something happens to each: they go deeper, find something, are hurt, rob or are robbed, go on
 * together with somebody, go home, stop, or die. Whoever is gone leaves a place for a rookie from the town. It is all numbers, without a world to look at, so years go by in a
 * moment.
 */
public final class Careers {

    /** How many go down at once, more or less; and how many beginners there are at the very least. */
    static final int MANY = 36;
    static final int ROOKIES = 10;
    /**
     * What happens here kills nobody of a rank when there are only so many of it left: they get away with their life, just. A player has no such regard, so by a player's hand
     * a rank can be gone, until others have come that far.
     */
    static final int[] LEAST = {3, 5, 5, 3, 2};
    /** A year of theirs, in days, and how long they have been at it when a world begins. */
    static final int BEFORE = 400;

    private static final Layer[] LAYERS = Layer.values();

    final List<Life> lives = new ArrayList<>();
    /** Whoever died or stopped, newest last. */
    final List<Life> gone = new ArrayList<>();
    private final Chance r;
    double hour;
    private double comes;
    private int nr;
    /** What was counted, for whoever tunes it. */
    int saved;
    final java.util.Map<String, Integer> ends = new java.util.TreeMap<>();
    final java.util.Map<String, Integer> turns = new java.util.TreeMap<>();

    public Careers(long seed) {
        r = new Chance(seed * 0x9E3779B97F4A7C15L + 0x5EED);
    }

    /** With the time before the player came. */
    public static Careers of(long seed) {
        Careers c = new Careers(seed);
        c.until(BEFORE * 24);
        c.gone.removeIf(l -> !l.dead || l.ended < (BEFORE - 10) * 24); // whoever died lately still lies there
        return c;
    }

    // ------------------------------------------------------------------ time

    /** Goes on to that hour, one thing after the other as it happens. */
    public void until(double to) {
        while (true) {
            Life first = null;
            for (Life l : lives) {
                if (!l.held && (first == null || l.next < first.next)) {
                    first = l;
                }
            }
            double at = Math.min(comes, first == null ? Double.MAX_VALUE : first.next);
            if (at > to) {
                break;
            }
            hour = Math.max(hour, at);
            if (comes <= at) {
                rookies();
            } else {
                first.next = hour + 2.5 + r.nextDouble() * 5;
                if (first.with != null && first.with.held) {
                    continue; // they wait for whoever they are with
                }
                first.steps++;
                if (first.home) {
                    town(first);
                } else {
                    below(first);
                }
            }
        }
        hour = Math.max(hour, to); // whoever sets the clock back takes nothing back
    }

    /** What the hour is here, so many of the world's hours after the player came. */
    public static double hour(double since) {
        return BEFORE * 24 + since;
    }

    /** Somebody is dead by the player's hand: nothing holds that up. */
    public void killed(Life l) {
        ends(l, YOU, "you");
    }

    private static final String YOU = "was killed by you";

    // ------------------------------------------------------------------ near the player

    /** Everybody there is, and whoever lies dead where they fell. */
    public List<Life> all() {
        List<Life> out = new ArrayList<>(lives);
        gone.stream().filter(l -> l.dead).forEach(out::add);
        return out;
    }

    /** The player comes near one of them: from here on it goes as it goes, and not by chance. */
    public void holds(Life l) {
        l.held = true;
    }

    /** They are by themselves again, so well and so deep. */
    public void lets(Life l, double health, Layer at) {
        l.held = false;
        if (!l.active()) {
            return;
        }
        l.next = hour + 2 + r.nextDouble() * 5;
        now(l, health, at);
    }

    /** How they are while somebody is there. Nothing happens to them, or to whoever they go with, for two hours from now: so that a saved world finds them where they were. */
    public void now(Life l, double health, Layer at) {
        if (!l.active()) {
            return;
        }
        l.home = false;
        l.next = Math.max(l.next, hour + 2);
        if (l.with != null) {
            l.with.next = Math.max(l.with.next, hour + 2);
        }
        l.health = Math.clamp(health, 0.1, 1);
        Layer to = at.ordinal() < Layer.THE_EDGE.ordinal() ? Layer.THE_EDGE : at == Layer.THE_SOURCE ? Layer.THE_BOILER : at;
        if (to != l.at) {
            if (l.with != null) {
                l.tells(hour, "and " + l.with.name + " lost each other");
                l.with.tells(hour, "and " + l.name + " lost each other");
                parts(l, l.with);
            }
            goes(l, to);
        }
    }

    /** They died with the player near, by the player's hand or not. */
    public void fell(Life l, boolean yours) {
        if (l.active()) {
            ends(l, yours ? YOU : "was killed " + where(l.at), yours ? "you" : "near you");
        }
    }

    /** What the player has done makes somebody else of them. */
    public void changes(Life l, Who.Temper to, String told) {
        if (l.active() && l.temper != to) {
            turns(l, to, told);
        }
    }

    /** They have found a house to keep, and go down no further. */
    public void stays(Life l, String where) {
        if (l.active()) {
            l.retired = true;
            l.tells(hour, "took up the lamp of " + where + ", and stayed there");
            leaves(l, "stopped");
        }
    }

    /** For so many days they still speak of something. */
    private static final double SPEAKS = 7;

    /**
     * What one of them has to tell, the latest first: what happened to them, or to whoever they were with at the time. Of anybody else down there they know nothing, and
     * mostly there is nothing to tell. Null if that was all.
     */
    public String news(Life l, int nr) {
        List<Life.Told> all = l.saw.reversed().stream().filter(t -> hour - t.hour() < SPEAKS * 24).toList();
        if (nr >= all.size()) {
            return null;
        }
        double days = (hour - all.get(nr).hour()) / 24;
        return (days < 0.7 ? "" : days < 1.7 ? "Yesterday. " : days < 4 ? "A few days ago. " : "Some days back. ") + all.get(nr).what();
    }

    // ------------------------------------------------------------------ kept with the world

    public void write(DataOutput out) throws IOException {
        out.writeByte(1);
        out.writeLong(r.state);
        out.writeDouble(hour);
        out.writeDouble(comes);
        out.writeInt(nr);
        for (List<Life> some : List.of(lives, gone)) {
            out.writeInt(some.size());
            for (Life l : some) {
                l.write(out);
            }
        }
    }

    public static Careers read(DataInput in) throws IOException {
        in.readByte();
        Careers c = new Careers(0);
        c.r.state = in.readLong();
        c.hour = in.readDouble();
        c.comes = in.readDouble();
        c.nr = in.readInt();
        java.util.Map<Life, Integer> with = new java.util.HashMap<>();
        for (List<Life> some : List.of(c.lives, c.gone)) {
            for (int n = in.readInt(); n > 0; n--) {
                some.add(Life.read(in, with::put));
            }
        }
        with.forEach((l, o) -> l.with = c.lives.stream().filter(x -> x.nr == o).findFirst().orElse(null));
        return c;
    }

    // ------------------------------------------------------------------ who there is

    private int count(int rank) {
        int n = 0;
        for (Life l : lives) {
            n += l.rank() == rank ? 1 : 0;
        }
        return n;
    }

    /** Beginners come as long as there are few, soon if there are hardly any. */
    private void rookies() {
        int young = count(0) + count(1);
        if (young < ROOKIES || lives.size() < MANY) {
            int d = r.nextInt(100);
            Life l = new Life(nr++, named(), r.nextInt() & 0xFFFFFF, d < 40 ? Who.Temper.FRIEND : d < 72 ? Who.Temper.WARY : d < 92 ? Who.Temper.ROBBER : Who.Temper.FALSE, hour);
            l.has.add(pick(Kind.KNIFE, Kind.STAFF, Kind.HAMMER));
            l.coins = 10 + r.nextInt(30);
            l.tells(hour, "came to town to go down, with a " + says(l.has.getFirst()));
            lives.add(l);
        }
        comes = hour + (young < ROOKIES ? 8 + r.nextInt(24) : 48 + r.nextInt(72));
    }

    private String named() {
        for (int i = 0; ; i++) {
            String n = com.example.abyss.life.Person.NAMES[r.nextInt(com.example.abyss.life.Person.NAMES.length)];
            if (i > 60 || lives.stream().noneMatch(l -> l.name.equals(n)) && gone.stream().skip(Math.max(0, gone.size() - 15)).noneMatch(l -> l.name.equals(n))) {
                return n;
            }
        }
    }

    // ------------------------------------------------------------------ in town

    private void town(Life l) {
        l.health = Math.min(1, l.health + 0.16);
        for (Kind k : l.sells) {
            l.coins += com.example.abyss.item.Numbers.worth(k) / 2;
        }
        l.sells.clear();
        if (l.health < 0.95) {
            return;
        }
        double days = (hour - l.began) / 24;
        double enough = l.close * 0.008 + (l.coins > 2500 ? 0.05 : 0) + Math.max(0, days - 150) * 0.001;
        if (l.rank() > 0 && r.nextDouble() < enough && count(l.rank()) > LEAST[l.rank()]) {
            l.retired = true;
            l.tells(hour, l.coins > 2500 ? "had enough coins, and stayed in town for good" : l.close > 1 ? "had been lucky too often, and stopped going down" : "was tired of it, and stopped going down");
            leaves(l, "stopped");
            return;
        }
        if (l.arm() == null || arms(l.arm()) < 0.7 && l.coins >= 40) {
            Kind k = l.coins < 40 ? Kind.KNIFE : pick(Kind.AXE, Kind.SPEAR, Kind.SWORD, Kind.CLEAVER);
            l.coins = Math.max(0, l.coins - (k == Kind.KNIFE ? 10 : 40));
            l.has.removeIf(h -> arms(h) > 0);
            l.has.add(k);
        }
        if (!l.has.contains(Kind.DRESSING) && l.coins >= 8) {
            l.coins -= 8;
            l.has.add(Kind.DRESSING);
        }
        l.home = false;
        l.at = Layer.THE_EDGE;
        l.spot = r.nextInt(1 << 20);
        l.since = hour;
    }

    // ------------------------------------------------------------------ below

    private void below(Life l) {
        l.health = Math.min(1, l.health + 0.03);
        l.seasoned += 0.12;
        l.grown.replaceAll((k, g) -> Math.min(1, g + 0.012f));
        if (l.health < 0.4) {
            hurt(l);
            return;
        }
        if (l.with != null && r.nextInt(60) == 0) {
            l.tells(hour, "and " + l.with.name + " went their own ways");
            l.with.tells(hour, "and " + l.name + " went their own ways");
            parts(l, l.with);
        }
        if (r.nextInt(4) == 0) {
            l.spot = r.nextInt(1 << 20);
            if (l.with != null) {
                l.with.spot = l.spot;
            }
        }
        double d = r.nextDouble();
        if (d < 0.2) {
            beast(l);
        } else if (d < 0.36) {
            finds(l);
        } else if (d < 0.46) {
            meets(l);
        } else if (d < (l.at.ordinal() < l.deepest.ordinal() ? 0.86 : 0.66)) { // where they know the way they don't linger
            moves(l);
        }
    }

    /** What it takes to go down into a layer. */
    static int needs(Layer to) {
        return switch (to) {
            case SURFACE, THE_EDGE -> 0;
            case FOREST_DEPTHS -> 1;
            case HANGING_GARDENS, THE_THROAT -> 2;
            case CLOUD_FLOOR, THE_SPLINTERS -> 3;
            case THE_SOURCE -> 99;
            default -> 4;
        };
    }

    private void moves(Life l) {
        if (l.sells.size() > 3 + l.rank() || l.health < 0.6 || l.lamps > 1 && l.sells.size() > 1) {
            up(l);
            return;
        }
        Layer to = LAYERS[l.at.ordinal() + 1];
        Life w = l.with;
        if (to == Layer.THE_SOURCE || l.rank() < needs(to) || l.health < 0.7 || needs(to) >= 2 && to != Layer.HANGING_GARDENS && !l.climbs()) {
            if (r.nextInt(to == Layer.THE_SOURCE ? 3 : 8) == 0) {
                up(l); // there is nothing new for them here
            }
            return;
        }
        // How far down they stay is their own: some go no further than they must.
        if (l.strong() + (w == null ? 0 : 0.6) < danger(to) * 0.9 + (l.dice & 3) * 0.12) {
            return;
        }
        if (to.ordinal() > l.deepest.ordinal() && hour - l.since < 30 + (l.dice >>> 4 & 3) * 24) {
            return; // nobody goes on into what they don't know before they know where they are
        }
        if (w != null && (w.rank() < needs(to) || w.health < 0.6)) {
            if (r.nextInt(5) > 0) {
                return; // they wait for them
            }
            parts(l, w);
            l.tells(hour, "went on without " + w.name);
            w.tells(hour, l.name + " went on without them");
            w = null;
        }
        goes(l, to);
        if (w != null) {
            goes(w, to);
        }
    }

    private void goes(Life l, Layer to) {
        l.at = to;
        l.since = hour;
        l.spot = l.with != null && l.with.at == to ? l.with.spot : r.nextInt(1 << 20);
        if (to.ordinal() > l.deepest.ordinal()) {
            l.deepest = to;
            l.seasoned += 2;
            l.tells(hour, "saw " + name(to) + " for the first time" + (l.with == null ? "" : ", with " + l.with.name));
        }
    }

    /** Up a layer, and home from the topmost ones. */
    private void up(Life l) {
        for (Life x : l.with == null ? new Life[]{l} : new Life[]{l, l.with}) {
            if (x.at.ordinal() <= Layer.FOREST_DEPTHS.ordinal()) {
                x.home = true;
                x.at = Layer.THE_EDGE;
            } else {
                x.at = LAYERS[x.at.ordinal() - 1];
                x.since = hour;
                x.spot = x.with != null && x.with.at == x.at ? x.with.spot : r.nextInt(1 << 20);
            }
        }
    }

    private void hurt(Life l) {
        for (Kind k : new Kind[]{Kind.MENDING_THREAD, Kind.DRESSING}) {
            if (l.has.contains(k)) {
                l.health += k == Kind.DRESSING ? 0.25 : 0.4;
                if (k == Kind.DRESSING) {
                    l.has.remove(k);
                }
                return;
            }
        }
        if (l.with != null) {
            l.health += 0.12;
            l.with.health = Math.min(1, l.with.health);
            up(l);
            return;
        }
        if (l.health < 0.2 && r.nextInt(14) == 0) {
            dies(l, "died of their wounds " + where(l.at) + (l.with == null ? ", alone" : ""), "their wounds");
        } else if (r.nextInt(3) > 0) {
            up(l);
        }
    }

    /** How much there is to be a match for in a layer. */
    static double danger(Layer l) {
        return switch (l) {
            case SURFACE, THE_EDGE -> 0.35;
            case FOREST_DEPTHS -> 1.2;
            case HANGING_GARDENS -> 1.9;
            case THE_THROAT -> 2.7;
            case CLOUD_FLOOR -> 3.6;
            case THE_SPLINTERS -> 4.1;
            case UPSIDE_DOWN_FOREST -> 4.7;
            case OCEANIA -> 5;
            case THE_DRAIN -> 5.4;
            default -> 5.8;
        };
    }

    private String[] what(Layer l) {
        return switch (l) {
            case SURFACE, THE_EDGE -> new String[]{"a fall", "a fall", "a bonedropper", "the terns"};
            case FOREST_DEPTHS -> new String[]{"a curtain cat", "a moss ox", "the stump", "the follower", "a knocker", "a fall"};
            case HANGING_GARDENS -> new String[]{"a fall", "a fall", "an island that gave way", "a curtain cat"};
            case THE_THROAT -> new String[]{"a net-spinner", "the wind", "a fall"};
            case CLOUD_FLOOR -> new String[]{"a listener", "the heelers", "a cloud floater"};
            case THE_SPLINTERS -> new String[]{"a seamsnake", "a false shelf", "a fall"};
            case UPSIDE_DOWN_FOREST -> new String[]{"the undershadow", "a podfall", "a fall"};
            case OCEANIA -> new String[]{"an eruption", "the second shore"};
            case THE_DRAIN -> new String[]{"a fall", "an eruption"};
            default -> new String[]{"the vent worms", "a kettleback"};
        };
    }

    private void beast(Life l) {
        String by = pick(what(l.at));
        double s = l.strong() + (l.with == null ? 0 : 0.5 * l.with.strong());
        double takes = 0.25 - 0.14 * (s - danger(l.at)) + r.nextGaussian() * 0.27;
        l.seasoned += 0.5 + 0.15 * l.at.ordinal();
        if (takes <= 0.05) {
            return;
        }
        l.health -= Math.min(takes, 0.85);
        if (l.health <= 0) {
            dies(l, (by.equals("a fall") ? "fell to their death" : by.equals("the wind") ? "was blown over an edge" : "was killed by " + by) + " " + where(l.at), by);
        } else if (l.health < 0.25) {
            l.close++;
            l.sees(hour, (by.equals("a fall") ? "I fell " + where(l.at) + ". I shouldn't be here" : by.equals("the wind") ? "The wind nearly had me over an edge " + where(l.at) : "I barely got away from " + by + " " + where(l.at)) + ".");
            l.tells(hour, (by.equals("a fall") ? "barely lived through a fall" : by.equals("the wind") ? "was nearly blown over an edge" : "barely got away from " + by) + " " + where(l.at) + (l.with == null ? "" : ", for " + l.with.name + " was there"));
        }
    }

    // ------------------------------------------------------------------ what they find

    private void finds(Life l) {
        int deep = l.at.ordinal();
        if (r.nextInt(100) >= 34 + deep * 3) {
            l.sells.add(Kind.trinket(r.nextInt(1 << 20)));
            l.seasoned += 0.2;
            return;
        }
        l.seasoned += 0.6;
        double u = r.nextDouble();
        Rarity rarity = deep >= Layer.CLOUD_FLOOR.ordinal() && u < 0.03 ? Rarity.LEGENDARY : deep > 2 && u < 0.03 + 0.035 * (deep - 2) ? Rarity.UNIQUE : u < 0.3 + 0.05 * deep ? Rarity.RARE : Rarity.COMMON;
        Kind[] all = java.util.Arrays.stream(Kind.values()).filter(k -> k.rarity == rarity && (k.sort == Kind.Sort.AUGMENT || k.sort == Kind.Sort.UTILITY)
                && k != Kind.LAST_WORD && k != Kind.SLOW_CANDLE && k != Kind.HALF_DOOR && k != Kind.NAIL).toArray(Kind[]::new);
        if (all.length == 0) {
            return;
        }
        Kind k = all[r.nextInt(all.length)];
        if (k == Kind.THIN_EDGE && (l.rank() < 4 || r.nextInt(5) > 1 || lives.stream().anyMatch(o -> o.has.contains(Kind.THIN_EDGE)))) {
            return;
        }
        if (k.sort == Kind.Sort.AUGMENT) {
            if (l.grown.containsKey(k) || l.grown.size() >= l.rank()) {
                l.sells.add(k);
            } else {
                l.grown.put(k, 0.1f);
                l.tells(hour, "let " + says(k) + " grow into them");
            }
            return;
        }
        takes(l, k, "found " + says(k) + " " + where(l.at));
    }

    /** Hangs something on their hooks if it is of use to them, or puts it with what they mean to sell. */
    private void takes(Life l, Kind k, String told) {
        if (arms(k) > 0) {
            Kind old = l.arm();
            if (old == null || arms(k) > arms(old)) {
                l.has.add(k);
                l.has.stream().filter(h -> arms(h) > 0 && h != k).min(java.util.Comparator.comparingDouble(Careers::arms)).filter(h -> l.has.stream().filter(x -> arms(x) > 0).count() > 2).ifPresent(h -> {
                    l.has.remove(h);
                    l.sells.add(h);
                });
                if (told != null && k.rarity != null && k.artifact()) {
                    l.tells(hour, told);
                }
                return;
            }
        } else if (USE.contains(k) && !l.has.contains(k) && l.has.size() < 7) {
            l.has.add(k);
            if (told != null && k.artifact() && k.rarity != Rarity.COMMON) {
                l.tells(hour, told);
            }
            return;
        }
        l.sells.add(k);
    }

    /** What is of use to one of them besides what they fight with: they know how to use these ({@code play/Craft}). */
    private static final java.util.Set<Kind> USE = java.util.EnumSet.of(Kind.ENDLESS_ROPE, Kind.UMBRELLA, Kind.QUICKTHORN, Kind.SKIPSTONE, Kind.DRESSING, Kind.BOTTLE_OF_BREATH,
            Kind.BONE_OF_CONTENTION, Kind.HOUND_KNIVES, Kind.THICK_AIR, Kind.FAR_FIST, Kind.MENDING_THREAD, Kind.UPWARD_BUCKET, Kind.COIL);

    /** How much somebody with that in their hand is a match for; 0 for what nobody fights with. */
    static double arms(Kind k) {
        return switch (k) {
            case KNIFE, STAFF, HAMMER -> 0.3;
            case AXE, SPEAR, SWORD, CLEAVER -> 0.7;
            case JOINT_PICK -> 0.8;
            case BACKBONE, CRESCENT, GIVE_AND_TAKE -> 1.1;
            case GLUTTON, STANDING_CUT, DOWNSTROKE -> 1.4;
            case FIRST_LIGHT, SMALL_MOON -> 1.6;
            case THIN_EDGE -> 2;
            default -> 0;
        };
    }

    // ------------------------------------------------------------------ one another

    private void meets(Life l) {
        List<Life> there = lives.stream().filter(o -> o != l && o != l.with && !o.home && !o.held && (o.with == null || !o.with.held) && o.at == l.at).toList();
        if (there.isEmpty()) {
            return;
        }
        Life o = there.get(r.nextInt(there.size()));
        int think = l.knows.getOrDefault(o.nr, 0);
        if (l.at != Layer.THE_EDGE && (l.hostile() || o.hostile())) {
            Life robs = l.hostile() ? l : o;
            Life has = robs == l ? o : l;
            if (has.hostile() && r.nextInt(3) > 0) {
                return; // they know each other for what they are, and go round
            }
            if (has.knows.getOrDefault(robs.nr, 0) < 0 && r.nextInt(4) > 0) {
                return; // once was enough: they know who that is, and keep clear
            }
            robs(robs, has);
            return;
        }
        if (think < 0) {
            return;
        }
        if (o.health < 0.4 || l.health < 0.4) {
            Life hurt = o.health < l.health ? o : l;
            Life well = hurt == o ? l : o;
            if (well.has.remove(Kind.DRESSING) || well.temper == Who.Temper.FRIEND) {
                hurt.health += 0.25;
                likes(hurt, well, 2);
                likes(well, hurt, 1);
                hurt.sees(hour, "I was in a bad way " + where(l.at) + ". " + well.name + " helped me. There are still some like that.");
                well.sees(hour, "I came on " + hurt.name + " " + where(l.at) + ", badly hurt. I did what I could.");
                hurt.tells(hour, "was hurt, and " + well.name + " helped them " + where(l.at));
                if (hurt.temper == Who.Temper.WARY && r.nextInt(3) == 0) {
                    turns(hurt, Who.Temper.FRIEND, "thought better of people after that");
                }
            }
            return;
        }
        likes(l, o, 1);
        likes(o, l, 1);
        if (l.with == null && o.with == null && Math.abs(l.rank() - o.rank()) < 2 && (l.temper == Who.Temper.FRIEND || o.temper == Who.Temper.FRIEND) && think + 2 > r.nextInt(12)) {
            l.with = o;
            o.with = l;
            o.spot = l.spot;
            l.tells(hour, "went on together with " + o.name);
            o.tells(hour, "went on together with " + l.name);
        }
    }

    private void robs(Life robs, Life has) {
        double s = robs.strong() + (robs.with == null ? 0 : 0.5 * robs.with.strong());
        double t = has.strong() + (has.with == null ? 0 : 0.5 * has.with.strong());
        if (t > s || r.nextInt(3) == 0 || has.sells.size() < 2 && has.has.stream().noneMatch(Kind::artifact)) {
            return; // too strong, or not worth it
        }
        likes(has, robs, -4);
        double over = s - t + 0.25 + r.nextGaussian() * 0.8;
        robs.seasoned += 0.6;
        has.seasoned += 0.6;
        if (over > 0) {
            Kind best = has.has.stream().filter(k -> k.artifact()).max(java.util.Comparator.comparingInt(com.example.abyss.item.Numbers::worth)).orElse(null);
            has.health -= 0.15 + r.nextDouble() * 0.4;
            robs.sells.addAll(has.sells);
            has.sells.clear();
            if (has.health <= 0 && r.nextInt(2) == 0 && dies(has, "was killed by " + robs.name + ", for what they had, " + where(has.at), "robbers")) {
                robs.tells(hour, "killed " + has.name + " " + where(robs.at) + " for what they had");
                robs.lamps = robs.temper == Who.Temper.FALSE ? Math.min(2, robs.lamps + 1) : 0;
                for (Kind k : has.has) {
                    takes(robs, k, null);
                }
                has.has.clear();
                return;
            }
            has.health = Math.max(0.12, has.health);
            if (best != null) {
                has.has.remove(best);
                takes(robs, best, null);
                robs.tells(hour, "took " + says(best) + " off " + has.name + " " + where(robs.at));
            }
            String of = best == null ? "" : " of " + says(best);
            has.sees(hour, robs.name + " robbed me" + of + " " + where(has.at) + ". Keep clear of them.");
            if (has.with != null) {
                has.with.sees(hour, robs.name + " robbed " + has.name + of + " " + where(has.at) + ". I was right there.");
            }
            has.tells(hour, "was robbed " + (best == null ? "" : "of " + says(best) + " ") + "by " + robs.name + " " + where(has.at));
            if (has.temper == Who.Temper.FRIEND && r.nextInt(5) == 0) {
                turns(has, Who.Temper.WARY, "trusted nobody after that");
            } else if (has.temper == Who.Temper.WARY && r.nextInt(5) == 0) {
                turns(has, r.nextInt(4) == 0 ? Who.Temper.FALSE : Who.Temper.ROBBER, "began to do as was done to them");
            }
        } else {
            robs.health -= 0.2 + r.nextDouble() * 0.5;
            if (robs.health <= 0) {
                if (dies(robs, "tried to rob " + has.name + " " + where(robs.at) + ", and was killed", "whom they robbed")) {
                    has.sees(hour, robs.name + " went for me " + where(has.at) + ". They're dead. I didn't want that.");
                    has.tells(hour, "was set upon by " + robs.name + ", and killed them");
                    return;
                }
            }
            robs.tells(hour, "tried to rob " + has.name + " " + where(robs.at) + ", and got the worst of it");
            has.sees(hour, robs.name + " was after my bag " + where(has.at) + ". I fought them off, but they're still about.");
            has.tells(hour, "fought off " + robs.name + ", who was after their bag");
            if (r.nextInt(5) == 0) {
                turns(robs, Who.Temper.WARY, "let other people be from then on");
            }
        }
    }

    private void likes(Life l, Life o, int much) {
        l.knows.merge(o.nr, much, Integer::sum);
    }

    private void turns(Life l, Who.Temper to, String told) {
        turns.merge(l.temper + " to " + to, 1, Integer::sum);
        l.temper = to;
        l.tells(hour, told);
        if (l.with != null && l.hostile()) {
            parts(l, l.with);
        }
    }

    private void parts(Life a, Life b) {
        a.with = null;
        b.with = null;
    }

    // ------------------------------------------------------------------ how it ends

    /** Whether it did. When there are few of their rank they come through, and it is told as what it was: luck. */
    private boolean dies(Life l, String told, String by) {
        if (count(l.rank()) <= LEAST[l.rank()]) {
            l.health = 0.12;
            l.close++;
            saved++;
            l.tells(hour, "was left for dead " + where(l.at) + ", and came through");
            return false;
        }
        ends(l, told, by);
        return true;
    }

    private void ends(Life l, String told, String by) {
        l.dead = true;
        l.steps++;
        l.health = 0;
        l.tells(hour, told);
        Life w = l.with;
        leaves(l, by);
        if (w != null) {
            w.sees(hour, "I went with " + l.name + ". " + switch (by) {
                case "you" -> "You know what became of them.";
                case "a fall" -> "They fell to their death " + where(l.at) + ". I saw it.";
                case "the wind" -> "The wind took them over an edge " + where(l.at) + ". I saw it.";
                case "near you", "robbers", "whom they robbed", "their wounds" -> "They died " + where(l.at) + ". I was with them.";
                default -> "They were killed by " + by + " " + where(l.at) + ". I couldn't do anything.";
            });
            w.tells(hour, "lost " + l.name + (r.nextInt(3) == 0 ? ", and went home" : ""));
            if (w.temper == Who.Temper.FRIEND && r.nextInt(4) == 0) {
                turns(w, Who.Temper.WARY, "kept to themselves after that");
            }
        }
    }

    private void leaves(Life l, String by) {
        ends.merge(by, 1, Integer::sum);
        l.ended = hour;
        lives.remove(l);
        gone.add(l);
        if (l.with != null) {
            parts(l, l.with);
        }
    }

    // ------------------------------------------------------------------ words

    /** Where that is: "on The Edge", "in the Forest Depths". */
    static String where(Layer l) {
        return (l == Layer.THE_EDGE || l == Layer.CLOUD_FLOOR ? "on " : "in ") + name(l);
    }

    static String name(Layer l) {
        return switch (l) {
            case SURFACE, THE_EDGE -> "The Edge";
            case FOREST_DEPTHS -> "the Forest Depths";
            case HANGING_GARDENS -> "the Hanging Gardens";
            case THE_THROAT -> "the Throat";
            case CLOUD_FLOOR -> "the Cloud Floor";
            case THE_SPLINTERS -> "the Splinters";
            case UPSIDE_DOWN_FOREST -> "the Upside-Down Forest";
            case OCEANIA -> "Oceania";
            case THE_DRAIN -> "the Drain";
            default -> "the Boiler";
        };
    }

    static String says(Kind k) {
        String s = new Item(k).kind().label;
        return s.startsWith("The ") ? "the" + s.substring(3) : k.artifact() ? "the " + s : s.toLowerCase(Locale.ROOT);
    }

    @SafeVarargs
    private <T> T pick(T... of) {
        return of[r.nextInt(of.length)];
    }
}
