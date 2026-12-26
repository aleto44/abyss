package com.example.abyss.play;

import com.example.abyss.delve.Careers;
import com.example.abyss.delve.Kit;
import com.example.abyss.delve.Legs;
import com.example.abyss.delve.Life;
import com.example.abyss.delve.Round;
import com.example.abyss.delve.Who;
import com.example.abyss.item.Bag;
import com.example.abyss.item.Item;
import com.example.abyss.item.Numbers;
import com.example.abyss.life.Person;
import com.example.abyss.life.Stranger;
import com.example.abyss.world.World;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.air.Day;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.gen.places.Places;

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
 * The other delvers. Each has a life that goes on by itself ({@link Careers}); whoever comes near one meets them as they are by then, with what they did to each other before,
 * and what comes of it goes back into that life. What one of them does while somebody is there is in {@link Other}.
 */
public final class Others {

    /** From how near on somebody is there, along the ground and up or down; and from how far off on they are left to themselves again. */
    private static final double COMES = 95;
    private static final double HIGH = 80;
    private static final double GOES = 130;
    /** From here on nobody sees whether it is still the same one who goes about there: nearer than this nobody comes or is gone before anybody's eyes. */
    private static final double UNSEEN = 300;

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
        /** How far on their life was when they were last seen: if it has gone on since, they have moved, and have other things. */
        int lived;
        /** Since when the layer grows over them where they lie, by the world's age. */
        double grows = Double.NaN;
    }

    /** How they are saved. */
    private static final int VERSION = 7;

    private final Play play;
    private long seed;
    /** The places of a layer where somebody may be. */
    private final Map<Layer, CompletableFuture<List<double[]>>> spots = new EnumMap<>(Layer.class);
    private CompletableFuture<Careers> careers;
    /** Those who go about by themselves, by the number of their life: only where they are is known of them, and how they look. */
    private final Map<Integer, Far> fars = new java.util.HashMap<>();
    /** Works out where they go about, one after another. */
    private final java.util.concurrent.ThreadPoolExecutor rounds = new java.util.concurrent.ThreadPoolExecutor(1, 1, 5, java.util.concurrent.TimeUnit.SECONDS, new java.util.concurrent.LinkedBlockingQueue<>(), r -> {
        Thread t = new Thread(r, "rounds");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        return t;
    });
    private ProceduralGenerator lays;

    /** One of them where nobody is near. */
    private final class Far {
        final Life life;
        /** Which place of theirs this is; and whether they were left there, and don't only happen to be about. */
        long place;
        double[] from;
        boolean left;
        double since;
        boolean goes;
        CompletableFuture<Round> round;
        final double[] at = new double[4];
        String looks;
        Stranger body;

        Far(Life life) {
            this.life = life;
        }

        /** They are about there from now on. */
        void moves(long place, double[] from, boolean left) {
            this.place = place;
            this.from = from;
            this.left = left;
            since = left ? play.air.age() : 0;
            goes = false;
            System.arraycopy(from, 0, at, 0, 3);
            int dice = life.spot();
            List<double[]> about = new ArrayList<>(List.of(from));
            var all = spots.get(Layer.forY((int) from[1]));
            for (int k = 1; !left && k < 4 && all != null && all.isDone() && !all.isCompletedExceptionally(); k++) {
                about.add(all.join().get(Math.floorMod(dice + k * 7919, all.join().size())));
            }
            round = CompletableFuture.supplyAsync(() -> {
                if (lays == null) {
                    lays = new ProceduralGenerator(seed);
                }
                return Round.of(lays, about, left, dice);
            }, rounds);
        }

        /** Whether it is known where they are. */
        boolean there() {
            return left || goes;
        }

        double away() {
            return Math.sqrt(squared(at));
        }

        /** Where they are by now. The dead, and who is too badly hurt to go anywhere, stay. */
        void goes() {
            if (!goes && round.isDone()) {
                goes = true;
                since = left ? play.air.age() : 0;
            }
            if (goes && !round.isCompletedExceptionally() && !life.dead() && life.health() >= 0.4) {
                // Whoever goes with somebody goes a step behind.
                if (Fires.night(play.air.hour()) && !Fires.walks(life)) {
                    System.arraycopy(from, 0, at, 0, 3); // by their fire
                } else {
                    round.join().at(Math.max(0, play.air.age() - since + (left ? 0 : 60 + life.nr % 3 * 1.1)), at);
                }
            }
            if (body != null) {
                body.goesTo(at[0], at[1], at[2], at[3]);
            }
        }

        /** Whether the light they carry shows: far from anybody everybody has it open. */
        boolean lit() {
            Past past = pasts.get(Who.id(life));
            return !life.dead() && (past == null || past.hooks == null || past.hooks.stream().anyMatch(i -> i.kind() == com.example.abyss.item.Kind.LAMP));
        }

        /** Has them look as they do by now, once that is made. */
        void dresses() {
            var made = looks(life);
            if (body != null && looks.equals(key(life)) || !made.isDone() || made.isCompletedExceptionally()) {
                return;
            }
            undresses();
            looks = key(life);
            body = play.town.folk.afar(Who.id(life), made.join(), at[0], at[1], at[2], at[3]);
            body.person().named(life.name);
            if (life.dead()) {
                body.lies();
            }
        }

        void undresses() {
            if (body != null) {
                play.town.folk.nowhere(body);
                body = null;
            }
        }
    }

    private double squared(double[] at) {
        double x = at[0] - play.player.x;
        double y = at[1] - play.player.y;
        double z = at[2] - play.player.z;
        return x * x + y * y + z * z;
    }

    private void forgets(Far f) {
        f.undresses();
        fars.remove(f.life.nr);
    }

    private static String key(Life l) {
        return Who.id(l) + ":" + l.steps();
    }

    private CompletableFuture<Stranger.Made> looks(Life l) {
        String key = key(l);
        if (!made.containsKey(key)) {
            made.keySet().removeIf(k -> k.startsWith(Who.id(l) + ":"));
            made.put(key, made(l));
        }
        return made.get(key);
    }

    private final Map<String, Past> pasts = new TreeMap<>();
    private final Map<String, CompletableFuture<Stranger.Made>> made = new java.util.HashMap<>();
    final List<Other> near = new ArrayList<>();
    private int ticks;
    /** What those who go down say of the player: below 0 it is nothing good. Never shown; heard in how they speak, and seen in what they do. */
    private float liked;
    private final Map<String, Foe> foes = new java.util.HashMap<>();
    /** Whether only those are there who were asked for: for clips and checks. */
    private boolean asked;

    Others(Play play) {
        this.play = play;
        rounds.allowCoreThreadTimeOut(true);
    }

    void arrive(long seed) {
        this.seed = seed;
        if (careers == null) { // a saved world brings its own, and may be read before the people are there
            careers = CompletableFuture.supplyAsync(() -> Careers.of(seed));
        }
    }

    private boolean live() {
        return careers != null && careers.isDone() && !careers.isCompletedExceptionally();
    }

    /** The lives of all of them, once they are there. For checks and commands. */
    public Careers careers() {
        return careers.join();
    }

    /** What one of them has to tell, or null if that was all. */
    String news(Other o, int nr) {
        return careers().news(o.life, nr);
    }

    void tick(float dt) {
        if (ticks++ % 30 == 0) {
            if (live()) {
                careers().until(Careers.hour(play.air.now() / Day.HOUR));
            }
            looks();
        }
        for (Far f : fars.values()) {
            f.goes();
            if (f.body != null) {
                f.body.lamp(f.there() && f.lit());
            }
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
        o.slain = true;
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
        if (asked || y > Layer.THE_EDGE.getYStart() + 200) {
            List.copyOf(fars.values()).forEach(this::forgets);
            return;
        }
        Layer here = y > Layer.THE_EDGE.getYStart() - 1 ? Layer.THE_EDGE : Layer.forY((int) y);
        if (!live()) {
            return;
        }
        var places = spots.computeIfAbsent(here, l -> CompletableFuture.supplyAsync(() -> Places.of(seed).spots(l, new ProceduralGenerator(seed))));
        if (!places.isDone() || places.isCompletedExceptionally() || places.join().isEmpty()) {
            return;
        }
        for (Life l : careers().all()) {
            if (near.stream().anyMatch(o -> o.life == l)) {
                continue;
            }
            Past past = pasts.get(Who.id(l));
            Far f = fars.get(l.nr);
            if (past != null && past.lived != l.steps()) {
                goneOn(l, past);
            }
            if (l.dead() && (past == null || past.at == null) && f != null && f.there() && f.away() < UNSEEN) {
                past = pasts.computeIfAbsent(Who.id(l), k -> new Past()); // they fall where they are
                past.at = java.util.Arrays.copyOf(f.at, 3);
                past.lived = l.steps();
                past.dead = true;
            }
            boolean left = past != null && past.at != null;
            double[] from = left ? past.at : l.home() || l.at() != here ? null : place(l, places.join());
            if (from != null && left && Layer.forY((int) from[1]) != here && Math.sqrt(squared(from)) > UNSEEN) {
                from = null;
            }
            long place = from == null ? 0 : java.util.Arrays.hashCode(new double[]{from[0], from[1], from[2]}) * 2L + 1;
            if (f != null && f.place != place) {
                boolean seen = f.there() && f.away() < UNSEEN;
                if (seen && !(left && l.dead())) {
                    from = f.from; // they stay about until nobody is there to see them go
                    place = f.place;
                } else if (from == null) {
                    forgets(f);
                }
            }
            if (from == null) {
                continue;
            }
            if (f == null || f.place != place) {
                if (f == null) {
                    if (!left && looked && Math.sqrt(squared(from)) < UNSEEN) {
                        continue; // nor does anybody come out of nothing
                    }
                    fars.put(l.nr, f = new Far(l));
                }
                f.moves(place, from, left);
            }
            if (!f.there()) {
                continue;
            }
            f.dresses();
            if (f.body != null && in(f.at, x, y, z)) {
                double[] stands = stands(f.at);
                if (stands != null) {
                    boolean lit = f.lit();
                    double yaw = f.at[3];
                    forgets(f);
                    comes(l, looks(l).join(), new double[]{stands[0], stands[1], stands[2], yaw}, lit);
                }
            }
        }
        // Whoever lives no more and lies nowhere is not to be seen either.
        var all = careers().all();
        List.copyOf(fars.values()).stream().filter(f -> !all.contains(f.life) && f.away() > UNSEEN).forEach(this::forgets);
        looked = lastHere == here && Math.hypot(x - lastX, z - lastZ) < 60 && Math.abs(y - lastY) < 60;
        lastHere = here;
        lastX = x;
        lastY = y;
        lastZ = z;
    }

    /** Whether the player was about here already when they last looked, and hasn't only just come. */
    private boolean looked;
    private Layer lastHere;
    private double lastX;
    private double lastY;
    private double lastZ;

    private static boolean in(double[] at, double x, double y, double z) {
        return Math.hypot(at[0] - x, at[2] - z) <= COMES && Math.abs(at[1] - y) <= HIGH;
    }

    private double[] stands(double[] at) {
        return play.world.getBlock((int) Math.floor(at[0]), (int) Math.floor(at[1]), (int) Math.floor(at[2])) == World.UNLOADED ? null : Legs.stand(play.world, at[0], at[1], at[2]);
    }

    /** Whoever goes together is at the same place. Some of those who are in the layers of the town's camps are there: it is where delvers meet. */
    private double[] place(Life l, List<double[]> of) {
        if (l.temper != Who.Temper.ROBBER && Math.floorMod(l.spot() / 7, 3) == 0) {
            double[] at = play.keepers.guest(l.at(), l.spot() + l.nr);
            if (at != null) {
                return at;
            }
        }
        return of.get(Math.floorMod(l.spot(), of.size()));
    }

    /** Things have happened to them since: they are somewhere else, with what they have by now. What was between them and the player stays. */
    private static void goneOn(Life l, Past past) {
        past.lived = l.steps();
        past.at = null;
        past.hooks = null;
        past.bag = null;
        past.bare = 0;
        past.dead = l.dead();
        if (l.temper != Who.Temper.FALSE) {
            past.over = false;
        }
        if (l.health() < 0.4) {
            past.helped = false; // they need somebody again
        }
    }

    private CompletableFuture<Stranger.Made> made(Life l) {
        int rank = l.rank();
        var grown = new EnumMap<com.example.abyss.item.Kind, Float>(com.example.abyss.item.Kind.class);
        grown.putAll(l.grown());
        List<Item> hooks = l.hooks();
        return CompletableFuture.supplyAsync(() -> Stranger.make(l.dice, rank, grown, hooks));
    }

    /** One of those in this layer who aren't near has seen the light of a fire, and comes from there. False if there is nobody. */
    boolean drawn(double[] at, java.util.Random r) {
        if (!live()) {
            return false;
        }
        Layer here = Layer.forY((int) at[1]);
        List<Life> could = careers().all().stream().filter(l -> l.active() && !l.home() && l.at() == here && l.temper != Who.Temper.NEEDY && l.temper != Who.Temper.WARY && l.health() > 0.6
                && near.stream().noneMatch(o -> o.life == l) && (pasts.get(Who.id(l)) == null || !pasts.get(Who.id(l)).wronged && !pasts.get(Who.id(l)).over)).toList();
        if (could.isEmpty()) {
            return false;
        }
        Life l = could.get(r.nextInt(could.size()));
        Far f = fars.get(l.nr);
        if (!looks(l).isDone() || f != null && f.there() && f.away() < UNSEEN) {
            return false;
        }
        if (f != null) {
            forgets(f);
        }
        comes(l, looks(l).join(), new double[]{at[0], at[1], at[2], 0}, true);
        near.getLast().invited();
        return true;
    }

    private void comes(Life l, Stranger.Made looks, double[] at, boolean lit) {
        Past past = pasts.computeIfAbsent(Who.id(l), k -> new Past());
        past.lived = l.steps();
        past.dead = l.dead();
        if (past.dead && Double.isNaN(past.grows)) {
            past.grows = play.air.age() - Math.max(0, Careers.hour(play.air.now() / Day.HOUR) - l.ended()) * Day.HOUR; // some died before anybody came
        }
        boolean fresh = past.bag == null;
        Other o = comes(Who.of(l, at), looks, at);
        o.life = l;
        if (lit && !l.dead()) {
            o.careless();
        }
        o.self.person().named(l.name);
        if (fresh) {
            for (com.example.abyss.item.Kind k : l.sells()) {
                o.self.bag().add(new Item(k));
            }
        }
        if (!l.dead()) {
            careers().holds(l);
            if (o.who.temper() != Who.Temper.NEEDY && l.health() < 0.95) {
                o.self.hurt((float) Math.max(0.45, l.health()));
            }
        }
    }

    /** Where somebody goes about whom one can only see from far off, and which way they look; null if there is nobody to be seen. For checks and clips. */
    public double[] afar(Life l) {
        Far f = fars.get(l.nr);
        return f == null || !f.there() ? null : f.at.clone();
    }

    /** Where whoever is nearest is, out of all there are: for clips. Null if nobody is known of yet. */
    public double[] nearest() {
        return java.util.stream.Stream.concat(fars.values().stream().filter(Far::there).filter(f -> !f.life.dead()).map(f -> f.at),
                near.stream().map(o -> o.self.person()).map(p -> new double[]{p.x(), p.y(), p.z()})).min(java.util.Comparator.comparingDouble(this::squared)).orElse(null);
    }

    /** One of the lives comes to be there. For checks. */
    Other near(Life l, double[] at) {
        comes(l, made(l).join(), at, false);
        return near.getLast();
    }

    /** They are left to themselves. For checks. */
    void leaves(Other o) {
        goes(o);
    }

    /** What has come of it while they were near goes into their life. */
    private void back(Other o) {
        Life l = o.life;
        if (l == null) {
            return;
        }
        Person p = o.self.person();
        if (p.dead()) {
            careers().fell(l, o.slain);
        } else {
            careers().now(l, p.health(), Layer.forY((int) p.y()));
            if (o.past.helped && !o.helpedBefore && !o.past.unasked && l.temper == Who.Temper.WARY) {
                careers().changes(l, Who.Temper.FRIEND, "thought better of people after you helped them");
            } else if (o.past.unasked && !o.unaskedBefore && l.temper == Who.Temper.FRIEND) {
                careers().changes(l, Who.Temper.WARY, "trusted nobody after you went for them");
            }
        }
        l.has(p.hooks(), o.self.bag().items());
        o.past.lived = l.steps();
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
        back(o);
        if (o.life != null) {
            careers().lets(o.life, o.self.person().health(), Layer.forY((int) o.self.person().y()));
        }
        near.remove(o);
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

    /** One of those who have a life of their own, and are glad of company, stands there: for clips. Nobody else comes meanwhile. */
    public boolean friend(double x, double y, double z) {
        double[] at = Legs.stand(play.world, x, y, z);
        Life l = careers().all().stream().filter(k -> !k.home() && !k.dead() && k.temper == Who.Temper.FRIEND && k.health() > 0.6 && k.rank() > 1).findFirst().orElse(null);
        if (at == null || l == null) {
            return false;
        }
        natural();
        asked = true;
        comes(l, made(l).join(), at, false);
        near.getLast().past.met = true;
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
        return !id.startsWith(Who.LIFE) && Integer.parseInt(id.substring(id.lastIndexOf(' ') + 1)) >= ASKED;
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

    /** All of them wherever they are, with what they are at in their lives, deepest first: for checks and commands. */
    public List<String> lives() {
        return careers().all().stream().filter(l -> !l.dead()).sorted(java.util.Comparator.comparing(Life::at).thenComparing(l -> l.nr).reversed())
                .map(l -> String.format(java.util.Locale.ROOT, "%s, %s, rank %d, %s: %s", l.name, l.temper.name().toLowerCase(java.util.Locale.ROOT), l.rank(),
                        l.home() ? "in town" : l.at().name().toLowerCase(java.util.Locale.ROOT).replace('_', ' '), l.story().getLast().what())).toList();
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
        for (Other o : near) {
            o.leaves();
            back(o);
        }
        out.writeByte(VERSION);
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
            out.writeInt(p.lived);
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
                for (int k = 0; k < 3; k++) {
                    out.writeDouble(p.at[k]);
                }
            }
        }
        out.writeBoolean(careers != null);
        if (careers != null) { // saved before anybody was there, they begin as in a new world
            careers().write(out);
        }
        var covered = kept.stream().filter(e -> !Double.isNaN(e.getValue().grows)).toList();
        out.writeInt(covered.size());
        for (var e : covered) {
            out.writeUTF(e.getKey());
            out.writeDouble(e.getValue().grows);
        }
    }

    /** What is between one of those who are near and the player; null for anybody else. */
    Past past(Person p) {
        for (Other o : near) {
            if (o.self.person() == p) {
                return o.past;
            }
        }
        return null;
    }

    public void read(DataInput in) throws IOException {
        if (in.readByte() != VERSION) {
            return; // from a world with other delvers: these are new to it
        }
        liked = in.readFloat();
        for (int n = in.readInt(); n > 0; n--) {
            Past p = new Past();
            String id = in.readUTF();
            int f = in.readByte();
            p.dead = (f & 1) != 0;
            p.met = (f & 2) != 0;
            p.wronged = (f & 4) != 0;
            p.over = (f & 8) != 0;
            p.gave = (f & 16) != 0;
            int g = in.readByte();
            p.helped = (g & 1) != 0;
            p.trusts = (g & 2) != 0;
            p.dealt = (g & 4) != 0;
            p.unasked = (g & 8) != 0;
            p.told = (g & 16) != 0;
            p.lamps = in.readByte();
            p.shied = in.readFloat();
            p.bare = in.readByte();
            p.lived = in.readInt();
            if ((g & 32) != 0) {
                p.hooks = new ArrayList<>();
                for (int k = in.readInt(); k > 0; k--) {
                    Item i = Item.read(in);
                    if (i != null) {
                        p.hooks.add(i);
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
        if (in.readBoolean()) {
            careers = CompletableFuture.completedFuture(Careers.read(in));
        }
        try {
            for (int n = in.readInt(); n > 0; n--) {
                Past p = pasts.get(in.readUTF());
                double grows = in.readDouble();
                if (p != null) {
                    p.grows = grows;
                }
            }
        } catch (java.io.EOFException e) {
            // saved before anything grew over them
        }
    }
}
