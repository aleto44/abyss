package com.example.abyss.delve;

import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.world.gen.Layer;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** One delver's life while nobody is near: a few numbers, what they have, and what has happened to them. {@link Careers} goes on with it. */
public final class Life {

    /** Something that happened, and when: hours since the first of them went down. */
    public record Told(double hour, String what) {
    }

    /** What is worth telling of somebody; the oldest is forgotten, but for how they began. */
    private static final int REMEMBERS = 60;

    public final int nr;
    public final String name;
    /** Their own number: how they look and go about things. */
    public final int dice;
    /** When they first went down. */
    public final double began;

    public Who.Temper temper;
    /** What they have been through; {@link #rank()} goes by it. */
    double seasoned;
    /** From 0, dead, to 1. */
    double health = 1;
    /** Where they are; THE_EDGE and {@link #home} for whoever is in town. */
    Layer at = Layer.THE_EDGE;
    Layer deepest = Layer.THE_EDGE;
    boolean home = true;
    /** Since when they are in this layer. */
    double since;
    /** When something happens to them next. */
    double next;
    /** What hangs on them, without the lamp, and what they mean to sell. */
    final List<Kind> has = new ArrayList<>();
    final List<Kind> sells = new ArrayList<>();
    /** How many lamps of other people's are on their hooks. */
    int lamps;
    final Map<Kind, Float> grown = new EnumMap<>(Kind.class);
    int coins;
    /** Whom they go with, or null. */
    Life with;
    /** What they think of whoever they have met: below 0 nothing good. */
    final Map<Integer, Integer> knows = new TreeMap<>();
    /** How often it was close. */
    int close;
    boolean dead;
    boolean retired;
    /** Which of the places of their layer they are at: a number to choose one by. */
    int spot;
    /** How often something has happened to them: whoever knew them at another count finds them changed. */
    int steps;
    /** When it ended for them. */
    double ended;
    /** Whether they stand near the player: then it is no longer numbers that decide. */
    boolean held;
    final List<Told> story = new ArrayList<>();

    Life(int nr, String name, int dice, Who.Temper temper, double hour) {
        this.nr = nr;
        this.name = name;
        this.dice = dice;
        this.temper = temper;
        this.began = hour;
        this.next = hour;
    }

    static final double[] RANKS = {0, 14, 48, 120, 230};

    /** How far they have come, from 0 to 4. */
    public int rank() {
        int r = 0;
        while (r < 4 && seasoned >= RANKS[r + 1]) {
            r++;
        }
        return r;
    }

    public boolean active() {
        return !dead && !retired;
    }

    boolean hostile() {
        return temper.hostile();
    }

    /** What they have to tell somebody they meet: only what they saw or went through themselves, in their own words. */
    final List<Told> saw = new ArrayList<>();

    void sees(double hour, String what) {
        saw.add(new Told(hour, what));
        if (saw.size() > 8) {
            saw.removeFirst();
        }
    }

    void tells(double hour, String what) {
        story.add(new Told(hour, what));
        if (story.size() > REMEMBERS) {
            story.remove(1);
        }
    }

    /** What they fight with: the best of what hangs on them, or null. */
    Kind arm() {
        Kind best = null;
        for (Kind k : has) {
            if (Careers.arms(k) > (best == null ? 0 : Careers.arms(best))) {
                best = k;
            }
        }
        return best;
    }

    /** Whether they get down where there is no way for legs. */
    boolean climbs() {
        return has.contains(Kind.ENDLESS_ROPE) || has.contains(Kind.UMBRELLA) || grown.getOrDefault(Kind.GLIDER_MEMBRANE, 0f) >= Means.GLIDES
                || grown.getOrDefault(Kind.LIMPET_GRIP, 0f) >= Means.GRIPS || grown.getOrDefault(Kind.FLOATER_SACS, 0f) >= Means.FLOATS;
    }

    /** How much they are a match for, as {@link Careers#danger} counts it. */
    double strong() {
        double s = 0.3 + rank() * 0.85 + (arm() == null ? 0 : Careers.arms(arm()));
        for (float g : grown.values()) {
            s += 0.22 * g;
        }
        s += 0.08 * Math.min(4, has.size());
        return s * (0.45 + 0.55 * health);
    }

    public List<Told> story() {
        return story;
    }

    public Layer at() {
        return at;
    }

    public boolean home() {
        return home;
    }

    /** When it ended for them, in hours since the first of them went down. */
    public double ended() {
        return ended;
    }

    public boolean dead() {
        return dead;
    }

    public int spot() {
        return spot;
    }

    public int steps() {
        return steps;
    }

    public double health() {
        return health;
    }

    public Map<Kind, Float> grown() {
        return grown;
    }

    /** What they mean to sell: it is in their bag. */
    public List<Kind> sells() {
        return sells;
    }

    public boolean goesWith(Life l) {
        return with == l;
    }

    /** What they are to whoever comes by: nobody is after a bag so near the town, and who is badly hurt wants help before anything else. */
    public Who.Temper seems() {
        if (hostile()) {
            return at == Layer.THE_EDGE ? Who.Temper.WARY : temper;
        }
        return health < 0.4 ? Who.Temper.NEEDY : temper;
    }

    /** What hangs on their hooks, the lamps first. Whoever is false has two too many, of people who came down before. */
    public List<Item> hooks() {
        List<Item> out = new ArrayList<>();
        for (int i = 0; i <= Math.max(lamps, temper == Who.Temper.FALSE ? 2 : 0); i++) {
            out.add(new Item(Kind.LAMP));
        }
        for (Kind k : has) {
            out.add(k == Kind.HOUND_KNIVES ? new Item(k, Math.max(1, rank()), "") : new Item(k));
        }
        return out;
    }

    /** They were near somebody, and this is what they have now. */
    public void has(List<Item> hooks, List<Item> bag) {
        has.clear();
        sells.clear();
        int lights = 0;
        for (Item i : hooks) {
            if (i.kind() == Kind.LAMP) {
                lights++;
            } else if (!has.contains(i.kind())) {
                has.add(i.kind());
            }
        }
        lamps = Math.max(0, lights - 1);
        for (Item i : bag) {
            if (i.kind().artifact() || i.kind().sort == Kind.Sort.CURIO) {
                sells.add(i.kind());
            }
        }
    }

    // ------------------------------------------------------------------ kept with the world

    void write(DataOutput out) throws IOException {
        out.writeInt(nr);
        out.writeUTF(name);
        out.writeInt(dice);
        out.writeDouble(began);
        out.writeByte(temper.ordinal());
        out.writeDouble(seasoned);
        out.writeDouble(health);
        out.writeUTF(at.name());
        out.writeUTF(deepest.name());
        out.writeByte((home ? 1 : 0) | (dead ? 2 : 0) | (retired ? 4 : 0));
        out.writeDouble(since);
        out.writeDouble(next);
        out.writeDouble(ended);
        out.writeInt(spot);
        out.writeInt(steps);
        out.writeInt(lamps);
        out.writeInt(coins);
        out.writeInt(close);
        out.writeInt(with == null ? -1 : with.nr);
        for (List<Kind> kinds : List.of(has, sells)) {
            out.writeInt(kinds.size());
            for (Kind k : kinds) {
                out.writeUTF(k.name());
            }
        }
        out.writeInt(grown.size());
        for (var e : grown.entrySet()) {
            out.writeUTF(e.getKey().name());
            out.writeFloat(e.getValue());
        }
        out.writeInt(knows.size());
        for (var e : knows.entrySet()) {
            out.writeInt(e.getKey());
            out.writeInt(e.getValue());
        }
        for (List<Told> all : List.of(story, saw)) {
            out.writeInt(all.size());
            for (Told t : all) {
                out.writeDouble(t.hour);
                out.writeUTF(t.what);
            }
        }
    }

    /** @param goes gets the number of whoever they go with, or -1 */
    static Life read(DataInput in, java.util.function.ObjIntConsumer<Life> goes) throws IOException {
        int nr = in.readInt();
        String name = in.readUTF();
        int dice = in.readInt();
        double began = in.readDouble();
        Life l = new Life(nr, name, dice, Who.Temper.values()[in.readByte()], began);
        l.seasoned = in.readDouble();
        l.health = in.readDouble();
        l.at = Layer.valueOf(in.readUTF());
        l.deepest = Layer.valueOf(in.readUTF());
        int f = in.readByte();
        l.home = (f & 1) != 0;
        l.dead = (f & 2) != 0;
        l.retired = (f & 4) != 0;
        l.since = in.readDouble();
        l.next = in.readDouble();
        l.ended = in.readDouble();
        l.spot = in.readInt();
        l.steps = in.readInt();
        l.lamps = in.readInt();
        l.coins = in.readInt();
        l.close = in.readInt();
        goes.accept(l, in.readInt());
        for (List<Kind> kinds : List.of(l.has, l.sells)) {
            for (int n = in.readInt(); n > 0; n--) {
                kind(in.readUTF()).ifPresent(kinds::add);
            }
        }
        for (int n = in.readInt(); n > 0; n--) {
            var k = kind(in.readUTF());
            float g = in.readFloat();
            k.ifPresent(x -> l.grown.put(x, g));
        }
        for (int n = in.readInt(); n > 0; n--) {
            l.knows.put(in.readInt(), in.readInt());
        }
        for (List<Told> all : List.of(l.story, l.saw)) {
            for (int n = in.readInt(); n > 0; n--) {
                all.add(new Told(in.readDouble(), in.readUTF()));
            }
        }
        return l;
    }

    /** One that is called something else by now is gone from their hooks, and nothing worse. */
    private static java.util.Optional<Kind> kind(String name) {
        return java.util.Arrays.stream(Kind.values()).filter(k -> k.name().equals(name)).findFirst();
    }
}
