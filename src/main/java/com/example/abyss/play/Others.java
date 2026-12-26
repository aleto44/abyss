package com.example.abyss.play;

import com.example.abyss.delve.Kit;
import com.example.abyss.delve.Legs;
import com.example.abyss.delve.Roster;
import com.example.abyss.delve.Who;
import com.example.abyss.item.Bag;
import com.example.abyss.item.Item;
import com.example.abyss.item.Numbers;
import com.example.abyss.life.Person;
import com.example.abyss.life.Stranger;
import com.example.abyss.world.World;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.ProceduralGenerator;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;

/**
 * The other delvers: who there are is settled by the seed ({@link Roster}), and whoever comes near one meets them, with what they did to each other before. What one of
 * them does while somebody is there is in {@link Other}.
 */
public final class Others {

    /** From how near on somebody is there, along the ground and up or down; and from how far off on they are left to themselves again. */
    private static final double COMES = 95;
    private static final double HIGH = 45;
    private static final double GOES = 130;

    /** What was between one of them and the player, for as long as the world lasts; whoever is dead lies where they fell for as long, for nobody comes in their place. */
    static final class Past {
        boolean dead;
        /** They have spoken; the player went for them; they got what they wanted, or had enough of it. */
        boolean met;
        boolean wronged;
        boolean over;
        /** They gave something for a wound. */
        boolean gave;
        /** What is in their bag, once anybody has had to do with it; null before. */
        Bag bag;
        /** Where they were last, or null. */
        double[] at;
        /** They were helped when they needed it; have made up their mind to trust somebody; have traded fairly; were gone for without a reason. */
        boolean helped;
        boolean trusts;
        boolean dealt;
        boolean unasked;
        /** Whether what was done to them is known already. */
        boolean told;
        /** How often somebody has asked about those lamps. */
        int lamps;
        /** What was taken off them of what they wore: their head's, 1, and their body's, 2. */
        int bare;
        /** What hangs on their hooks, once they were met; null before. */
        List<Item> hooks;
        /** How strong somebody looked whom they let go by because of it; 0 if they never did. */
        float shied;
    }

    private final Play play;
    private long seed;
    private final Map<Layer, CompletableFuture<List<Who>>> layers = new EnumMap<>(Layer.class);
    private final Map<String, Past> pasts = new TreeMap<>();
    private final Map<Who, CompletableFuture<Stranger.Made>> made = new java.util.HashMap<>();
    final List<Other> near = new ArrayList<>();
    private int ticks;
    /** What those who go down say of the player: below 0 it is nothing good. Never shown; heard in how they speak, and seen in what they do. */
    private float liked;
    private final Map<String, Foe> foes = new java.util.HashMap<>();
    /** Whether only those are there who were asked for: for clips and checks. */
    private boolean asked;

    Others(Play play) {
        this.play = play;
    }

    void arrive(long seed) {
        this.seed = seed;
    }

    void tick(float dt) {
        if (ticks++ % 30 == 0) {
            looks();
        }
        List.copyOf(near).forEach(o -> o.tick(dt));
    }

    float liked() {
        return liked;
    }

    /** Something is said of the player from now on, by whoever saw it. */
    void speaks(float good) {
        liked = Math.clamp(liked + good, -12, 12);
    }

    /** Somebody the player went for has got away, and talks. */
    void told(Other o) {
        if (!o.past.told && !o.bad()) {
            o.past.told = true;
            speaks(o.past.unasked ? -4 : -1);
        }
    }

    /** The player has killed somebody: it is known if anybody was there to see it, and nobody holds it against them that it was a robber. */
    void killed(Other o) {
        for (Other w : near) {
            if (w != o && !w.self.person().dead() && !w.bad() && w.away() < 30 && w.self.sees(play.town)) {
                speaks(o.bad() ? 1.5f : -5);
                return;
            }
        }
    }

    /** One of them as another who fights them has them before them. */
    Foe between(Other fights, Other them) {
        return foes.computeIfAbsent(fights.who.id() + ">" + them.who.id(), k -> Foe.person(play, them.self.person(), () -> between(them, fights)));
    }

    private void looks() {
        double x = play.player.x;
        double y = play.player.y;
        double z = play.player.z;
        for (Other o : List.copyOf(near)) {
            if (o.away() > GOES) {
                goes(o);
            }
        }
        if (asked || y > Layer.THE_EDGE.getYStart() - 30) {
            return;
        }
        Layer here = Layer.forY((int) y);
        var all = layers.computeIfAbsent(here, l -> CompletableFuture.supplyAsync(() -> Roster.of(seed, l, new ProceduralGenerator(seed))));
        if (!all.isDone() || all.isCompletedExceptionally()) {
            return;
        }
        for (Who w : all.join()) {
            Past past = pasts.get(w.id());
            double[] at = past == null || past.at == null ? new double[]{w.x(), w.y(), w.z()} : past.at;
            if (past != null && past.dead && past.at == null || Math.hypot(at[0] - x, at[2] - z) > COMES || Math.abs(at[1] - y) > HIGH || near.stream().anyMatch(o -> o.who.equals(w))) {
                continue;
            }
            var looks = made.computeIfAbsent(w, k -> CompletableFuture.supplyAsync(() -> made(k)));
            if (looks.isDone() && play.world.getBlock((int) Math.floor(at[0]), (int) Math.floor(at[1]), (int) Math.floor(at[2])) != World.UNLOADED) {
                double[] stands = Legs.stand(play.world, at[0], at[1], at[2]);
                if (stands != null) {
                    comes(w, looks.join(), stands);
                }
            }
        }
    }

    private static Stranger.Made made(Who w) {
        return Stranger.make(w.dice(), w.rank(), grown -> Kit.of(w.dice(), w.rank(), w.temper(), grown));
    }

    private Other comes(Who w, Stranger.Made looks, double[] at) {
        Other o = new Other(play, w, pasts.computeIfAbsent(w.id(), k -> new Past()), looks, at);
        near.add(o);
        return o;
    }

    private void goes(Other o) {
        o.ends();
        near.remove(o);
        made.remove(o.who);
        foes.keySet().removeIf(k -> k.startsWith(o.who.id() + ">") || k.endsWith(">" + o.who.id()));
        play.town.folk.goes(o.self);
    }

    /** All that were asked for go, and those of the seed may come again. */
    public void natural() {
        List.copyOf(near).forEach(this::goes);
        pasts.keySet().removeIf(Others::asked);
        asked = false;
    }

    /** Has one stand somewhere, for whoever wants to see one: nobody of the seed comes meanwhile. */
    public boolean asks(Who.Temper temper, int rank, double x, double y, double z) {
        return asks(temper, rank, 0, x, y, z, false);
    }

    /**
     * @param dice another one of that kind, with other things
     * @param too  whether whoever was asked for before stays
     */
    public boolean asks(Who.Temper temper, int rank, int dice, double x, double y, double z, boolean too) {
        double[] at = Legs.stand(play.world, x, y, z);
        if (at == null || play.town == null) {
            return false;
        }
        if (!too) {
            natural();
        }
        asked = true;
        Who w = new Who(Layer.forY((int) y), ASKED + temper.ordinal() + 10 * near.size(), rank, temper, 4711 * (rank + 1) + temper.ordinal() * 977 + dice * 7919, at[0], at[1], at[2]);
        pasts.remove(w.id());
        comes(w, made(w), at);
        return true;
    }

    /** Gives one of them just these things, for clips and checks. */
    public void has(int nr, com.example.abyss.item.Kind... kinds) {
        List<Item> hooks = near.get(nr).self.person().hooks();
        hooks.clear();
        for (com.example.abyss.item.Kind k : kinds) {
            hooks.add(k == com.example.abyss.item.Kind.HOUND_KNIVES ? new Item(k, 3, "") : new Item(k));
        }
    }

    /** One of them comes along from now on. */
    public void along(int nr) {
        near.get(nr).past.met = true;
        near.get(nr).goesAlong();
    }

    /** What one of them makes of the player once they have looked them over, for clips: whether they strike without a word, or let them go. */
    public void minds(int nr, boolean strikes) {
        near.get(nr).scout.will = strikes ? Scout.Mind.STRIKES : Scout.Mind.GOES;
        near.get(nr).spots();
    }

    /** One of them has been struck by the player. */
    public void provokes(int nr) {
        near.get(nr).struck(play.town, false);
    }

    /** One comes who has that grown into them, or who has nothing but their legs for null, with so much left of what they can take. False if there is nobody like that. */
    public boolean grown(com.example.abyss.item.Kind k, int rank, double x, double y, double z) {
        for (int dice = 0; dice < 600; dice++) {
            if (!asks(Who.Temper.ROBBER, rank, dice, x, y, z, false)) {
                return false;
            }
            Other o = near.get(0);
            if (k == null ? !o.spry.gifted() && !o.legs.flies() : o.self.grown(k) > 0.3f) {
                return true;
            }
        }
        return false;
    }

    /** One of them has little left, and knows it. */
    public void weary(int nr, float left) {
        near.get(nr).self.hurt(left);
    }

    /** Nothing they have done to the player so far counts. */
    public void spares() {
        play.town.unbeaten();
    }

    /** One of them is dead. */
    public void falls(int nr) {
        Other o = near.get(nr);
        for (int i = 0; i < 20 && !o.self.person().dead(); i++) {
            play.town.folk.strike(play.town, o.self.person(), 90, 1, 0);
        }
    }

    /** The player goes through what one of them had. */
    public void searched(int nr) {
        play.lay(play.open(Spread.Of.PERSON, "", near.get(nr).self.person()));
    }

    /** From this number on they are none of the seed's. */
    private static final int ASKED = 900;

    private static boolean asked(String id) {
        return Integer.parseInt(id.substring(id.lastIndexOf(' ') + 1)) >= ASKED;
    }

    private Other of(Person p) {
        for (Other o : near) {
            if (o.self.person() == p) {
                return o;
            }
        }
        return null;
    }

    String greets(Person p) {
        Other o = of(p);
        return o == null ? null : o.greets();
    }

    boolean menu(Town.Talk t) {
        Other o = of(t.who);
        return o != null && o.menu(t);
    }

    /** Where they are and what they are at: for checks and commands. */
    public List<String> state() {
        return near.stream().map(Other::state).toList();
    }

    /** Where one is, or null: for clips. */
    public double[] whereIs(int nr) {
        return nr >= near.size() ? null : new double[]{near.get(nr).self.person().x(), near.get(nr).self.person().y(), near.get(nr).self.person().z()};
    }

    /** They talk with one who is near. */
    public void meets(int nr) {
        if (nr < near.size()) {
            play.town.meet(near.get(nr).self.person());
        }
    }

    /** And say one of the things they can. */
    public void says(int nr) {
        play.town.choose(nr);
    }

    // ------------------------------------------------------------------ kept with the world

    public void write(DataOutput out) throws IOException {
        near.forEach(Other::leaves);
        out.writeByte(5);
        out.writeFloat(liked);
        var kept = pasts.entrySet().stream().filter(e -> !asked(e.getKey())).toList();
        out.writeInt(kept.size());
        for (var e : kept) {
            Past p = e.getValue();
            out.writeUTF(e.getKey());
            out.writeByte((p.dead ? 1 : 0) | (p.met ? 2 : 0) | (p.wronged ? 4 : 0) | (p.over ? 8 : 0) | (p.gave ? 16 : 0) | (p.bag != null ? 32 : 0) | (p.at != null ? 64 : 0));
            out.writeByte((p.helped ? 1 : 0) | (p.trusts ? 2 : 0) | (p.dealt ? 4 : 0) | (p.unasked ? 8 : 0) | (p.told ? 16 : 0) | (p.hooks != null ? 32 : 0));
            out.writeByte(p.lamps);
            out.writeFloat(p.shied);
            out.writeByte(p.bare);
            if (p.hooks != null) {
                out.writeInt(p.hooks.size());
                for (Item i : p.hooks) {
                    i.write(out);
                }
            }
            if (p.bag != null) {
                p.bag.write(out);
            }
            if (p.at != null) {
                for (double d : p.at) {
                    out.writeDouble(d);
                }
            }
        }
    }

    public void read(DataInput in) throws IOException {
        int version = in.readByte();
        liked = version > 1 ? in.readFloat() : 0;
        for (int n = in.readInt(); n > 0; n--) {
            Past p = new Past();
            String id = in.readUTF();
            int f = in.readByte();
            p.dead = (f & 1) != 0;
            p.met = (f & 2) != 0;
            p.wronged = (f & 4) != 0;
            p.over = (f & 8) != 0;
            p.gave = (f & 16) != 0;
            if (version > 1) {
                int g = in.readByte();
                p.helped = (g & 1) != 0;
                p.trusts = (g & 2) != 0;
                p.dealt = (g & 4) != 0;
                p.unasked = (g & 8) != 0;
                p.told = (g & 16) != 0;
                p.lamps = in.readByte();
                p.shied = version > 3 ? in.readFloat() : 0;
                p.bare = version > 4 ? in.readByte() : 0;
                if (version == 2) {
                    in.readDouble(); // when they died: they used to be gone after a while
                }
                if ((g & 32) != 0) {
                    p.hooks = new ArrayList<>();
                    for (int k = in.readInt(); k > 0; k--) {
                        Item i = Item.read(in);
                        if (i != null) {
                            p.hooks.add(i);
                        }
                    }
                }
            }
            if ((f & 32) != 0) {
                p.bag = new Bag(Numbers.BAG_WIDE, Numbers.BAG_HIGH, true);
                p.bag.read(in);
            }
            if ((f & 64) != 0) {
                p.at = new double[]{in.readDouble(), in.readDouble(), in.readDouble()};
            }
            pasts.put(id, p);
        }
    }
}
