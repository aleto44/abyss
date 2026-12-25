package com.example.abyss.life;

import com.example.abyss.item.Injuries;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;

import java.util.EnumMap;
import java.util.Map;

/**
 * What a delver wears and has become: the same parts for the player and every other delver, so how far somebody has been can be
 * told by looking at them. It is drawn over the body of a {@link Look} by {@link Delver}.
 */
public final class Outfit {

    int coat = 0x4a6662;
    int scarf = 0x93432c;
    /** From new, 0, to in rags, 1: the colours fade, the hem frays, patches come on. */
    float wear = 0.2f;
    /** How full the pack is, from 0 to 1, or below 0 for none; and whether a bedroll lies on top of it. Every delver has one, as every one has the helmet. */
    float pack = 0.6f;
    boolean bedroll = true;
    /** What is worn over the helmet, and over the body and what has grown out of it; null for nothing. */
    Kind head;
    Kind body;
    /** The armor they wear, with the marks of blows on it, or null. */
    private Item armor;
    /** What has grown into them, and how far, from 0 to 1. */
    final Map<Kind, Float> grown = new EnumMap<>(Kind.class);
    int dice;
    /** What is hurt and what is bound up, by part ({@link Wounds}); and whether the red shows, which it does only to themselves. */
    int[] wounds = new int[Injuries.Part.values().length];
    boolean[] bound = new boolean[Injuries.Part.values().length];
    /** How much of the Mending Thread round each is still to be seen, in quarters. */
    int[] thread = new int[Injuries.Part.values().length];
    boolean felt;

    Outfit colours(int coat, int scarf) {
        this.coat = coat;
        this.scarf = scarf;
        return this;
    }

    float grown(Kind k) {
        return grown.getOrDefault(k, 0f);
    }

    Outfit grow(Kind k, float how) {
        if (how > 0) {
            grown.put(k, Math.min(1, how));
        }
        return this;
    }

    /** Puts something on over the rest. */
    Outfit over(Kind clothes) {
        if (clothes != null && clothes.part == Kind.Part.HEAD) {
            head = clothes;
        } else if (clothes != null) {
            body = clothes;
        }
        return this;
    }

    /** The player's, by what they are, carry and wear. */
    public static Outfit player(Map<Kind, Float> grown, float pack, Item head, Item body) {
        Outfit o = new Outfit().over(head == null ? null : head.kind()).over(body == null ? null : body.kind());
        o.armor = body;
        o.grown.putAll(grown);
        o.pack = pack;
        o.wear = 0.25f;
        return o;
    }

    /** With what is wrong with them. {@code felt}: as they see it themselves, red where it is hurt. */
    public Outfit hurt(Injuries i, boolean felt) {
        bound = Wounds.bound(i);
        for (Injuries.Part p : Injuries.Part.values()) {
            thread[p.ordinal()] = (int) Math.ceil(4 * i.thread(p));
        }
        this.felt = felt && i.any();
        if (this.felt || i.arms(Injuries.State.GONE) + i.legs(Injuries.State.GONE) > 0) {
            wounds = Wounds.levels(i);
        }
        return this;
    }

    /** How many dents are to be seen in a place of their armor; past {@link #HOLED} the last are holes. */
    int dents(Armor.Place p) {
        return armor == null ? 0 : (int) Math.ceil(armor.marked(p.ordinal()) * MOST_DENTS);
    }

    static final int MOST_DENTS = 8;
    static final int HOLED = 5;

    /** Whether it looks the same as another: growth counts in steps. */
    public String key() {
        StringBuilder s = new StringBuilder().append(coat).append(scarf).append(Math.round(wear * 10)).append(Math.round(pack * 5)).append(bedroll).append(head).append(body).append(felt).append(java.util.Arrays.toString(wounds)).append(java.util.Arrays.toString(bound)).append(java.util.Arrays.toString(thread));
        for (Armor.Place p : Armor.Place.values()) {
            s.append(dents(p));
        }
        grown.forEach((k, g) -> s.append(k).append(Math.round(g * STEPS)));
        return s.toString();
    }

    /** In how many steps something grows in, as one sees it. */
    static final int STEPS = 16;

    /** A whole figure of somebody dressed like this. */
    public Body figure() {
        Look l = fit(new Look());
        return new Body(l, l.finish(), Delver.arms(l), Delver.uppers(l));
    }

    /** Puts it all on somebody. */
    Look fit(Look l) {
        l.outfit = this;
        l.coat = Clothes.cloth(body, coat);
        l.coatTo = Clothes.hem(body);
        return l;
    }

    /** Somebody's figure, with what is needed to move it; and their forearms alone, as they see them. */
    public static final class Body {
        final Look look;
        public final Figure figure;
        public final Figure arms;
        final Figure uppers;

        Body(Look look, Figure figure, Figure arms, Figure uppers) {
            this.look = look;
            this.figure = figure;
            this.arms = arms;
            this.uppers = uppers;
        }
    }
}
