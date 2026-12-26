package com.example.abyss.play;

import com.example.abyss.delve.Legs;
import com.example.abyss.entity.Gifts;
import com.example.abyss.item.Bag;
import com.example.abyss.item.Device;
import com.example.abyss.item.Injuries;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Numbers;
import com.example.abyss.life.Person;
import com.example.abyss.life.Stranger;
import com.example.abyss.life.Stranger.Pose;
import com.example.abyss.life.Swing;
import com.example.abyss.life.Visitor;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.air.Breath;
import com.example.abyss.world.air.Day;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.places.Place;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * One of those who live in a shelter below, while somebody is near: goes about the house by the hour, has a word for whoever comes in, does for them what that house does, and answers for
 * what is theirs ({@link Keepers}).
 */
final class Keeper implements Stranger.Mind {

    /** They go to bed, and get up. */
    private static final double BED = 21.6;
    private static final double UP = 6;
    /** From how near on they have something to say to whoever comes in. */
    private static final double GREETS = 6;
    /** So long the mender takes for a step of better, in seconds. */
    private static final float MENDS = 90;
    /** So many days until they have something else to swap, and until they can give something again. */
    private static final double RESTOCKS = 6;
    private static final double GIVES = 5;

    private final Play play;
    /** Where they live; null for somebody who has stepped out of a stolen relic somewhere else. */
    private final Place place;
    final Keepers.Kept house;
    final int nr;
    final Stranger self;
    /** What they are and say; null for whoever has taken a lamp up. */
    private final Household.Member who;
    private final Keepers.Past past;
    private final Legs legs;
    private final Random dice;
    private Place.Post post;
    /** Seconds at what they do there, and until they do something else; whether they are there; since when they are on their way. */
    private float at;
    private float next;
    private boolean there;
    private boolean walks;
    private float goes;
    private float looked;
    private boolean greeted;
    private float faces;
    /** They were woken, for so long yet. */
    private float woken;
    /** What the player does with their relic: how often they have reached for it, and whether they do just now. */
    private int reached;
    private boolean reaches;
    /** When they last said something about a blade. */
    private float blade;
    /** They want back what is theirs, and come for whoever has it. */
    private boolean robbed;
    private float hunts;
    private boolean fought;
    private boolean left;
    /** The relic they stepped out of somewhere else. */
    Device stolen;
    /** Whom they are mending: for so long yet. */
    private float mends;
    /** They ring a bell somewhere, in so many seconds. */
    private float rings = -1;

    Keeper(Play play, Place place, Keepers.Kept house, int nr, Stranger.Made looks, double[] from) {
        this.play = play;
        this.place = place;
        this.house = house;
        this.nr = nr;
        who = house.heir.isEmpty() ? house.of.people().get(nr) : null;
        past = who == null ? new Keepers.Past() : house.people[nr];
        dice = new Random(Double.hashCode(play.air.age()) * 31L + nr);
        post = place == null ? null : post();
        double[] at = from != null ? from : post != null ? new double[]{post.x(), post.y(), post.z(), yaw(post)} : new double[]{place.x, place.y, place.z, place.facing};
        self = play.town.folk.comes("keeper " + house.of.layer() + " " + nr + (past.times > 0 ? " " + past.times : ""), looks, at[0], at[1], at[2], at[3], this);
        self.person().named(who == null ? house.heir : who.name());
        Kind arms = arms();
        if (self.person().hooks().stream().noneMatch(i -> i.kind() == arms)) {
            self.person().hooks().add(new Item(arms));
        }
        if (past.bag != null) {
            self.bag(past.bag);
        }
        legs = new Legs(play.world, k -> 0, new Bare());
        legs.patient = play.town.folk.patient;
        legs.at(at[0], at[1], at[2], at[3]);
        there = from == null && post != null;
        next = 20 + dice.nextInt(60);
        if (there && bed(post)) {
            self.stands(Pose.SLEEPS);
        }
    }

    /** They have nothing to climb with, and need nothing: they are at home. */
    private final class Bare implements Legs.Gear {
        @Override
        public int has(Kind k) {
            return 0;
        }

        @Override
        public Device hang(Kind k, double x, double y, double z) {
            return null;
        }

        @Override
        public void takes(Device d) {
        }

        @Override
        public Device pours(double x, double y, double z) {
            return null;
        }

        @Override
        public Gifts.Climbs climbs() {
            return play.player.gifts.climbs;
        }

        @Override
        public List<double[]> lines() {
            return List.of();
        }
    }

    private Kind arms() {
        return who == null ? Kind.KNIFE : who.arms();
    }

    /** What is in their bag is what they had when they were last seen. */
    void leaves() {
        if (!self.person().dead() && past.bag != null) {
            past.bag = self.bag();
        }
        if (stolen != null && !self.person().dead()) {
            // Nobody stopped them: they take it, and go home.
            play.devices.remove(stolen);
            Item theirs = play.keepers.carried(house);
            Item relic = theirs != null && play.own.lose(theirs) ? theirs : stolen.item;
            stolen = null;
            home(relic);
        }
    }

    private void home(Item relic) {
        if (house.relic != null) {
            play.keepers.brings(house, relic, house.relic[0], house.relic[1], house.relic[2], house.relic[3]);
        }
        house.dark = -1;
        play.keepers.tells();
    }

    double away() {
        Person p = self.person();
        return Math.sqrt(Math.pow(p.x() - play.player.x, 2) + Math.pow(p.y() - play.player.y, 2) + Math.pow(p.z() - play.player.z, 2));
    }

    /** Whether they are awake and see the player. */
    boolean sees() {
        return !self.person().dead() && !self.person().asleep() && self.sees(play.town);
    }

    private double now() {
        return play.air.now();
    }

    private String pick(String... of) {
        return of[dice.nextInt(of.length)];
    }

    void says(String what) {
        self.says(what);
        faces = 3;
    }

    String state() {
        Person p = self.person();
        return String.format(java.util.Locale.ROOT, "%s of %s at %.1f %.1f %.1f: %s%s", p.name(), house.of.lamp(), p.x(), p.y(), p.z(),
                p.dead() ? "dead" : self.fights() ? "fights" : robbed ? "after what is theirs" : post == null ? "about" : post.task().name().toLowerCase(java.util.Locale.ROOT), there ? "" : ", on the way");
    }

    // ------------------------------------------------------------------ where they are, by the hour

    private static boolean bed(Place.Post p) {
        return p.task() == Place.Task.SLEEPS;
    }

    private static boolean seat(Place.Post p) {
        return p.task() == Place.Task.SITS;
    }

    /** Which way somebody there looks: one who lies there is stood at the foot of it with their back to it. */
    private static double yaw(Place.Post p) {
        return p.facing();
    }

    private boolean night() {
        double h = play.air.hour();
        return h > BED + nr * 0.3 || h < UP - (nr == 1 ? 1 : 0);
    }

    /** What they do next. */
    private Place.Post post() {
        List<Place.Post> mine = place.posts.stream().filter(o -> (o.who() == nr || who == null) && o.task() != Place.Task.RELIC && o.task() != Place.Task.WAY).toList();
        if (mine.isEmpty()) {
            return null;
        }
        boolean sleeps = night() && woken <= 0;
        List<Place.Post> fit = mine.stream().filter(o -> bed(o) == sleeps && o != post).toList();
        return fit.isEmpty() ? post != null ? post : mine.getFirst() : fit.get(dice.nextInt(fit.size()));
    }

    private void moves(Place.Post to) {
        if (to == post && there) {
            next = 30;
            return;
        }
        post = to;
        there = false;
        goes = 0;
        looked = 9;
    }

    /** Seconds before the abyss breathes out for good that whoever is at the Waiting Bell goes into it, and seconds they stay in afterwards. */
    private static final float IN = 40;
    private boolean inside;

    /** In the Waiting Bell nobody stays outside while it erupts: over to the pool, down, and up again inside it, on the bench. Whether they are at that. */
    private boolean waits(float dt) {
        if (house.of.layer() != Layer.THE_DRAIN || place == null) {
            return false;
        }
        float t = (float) play.air.time();
        boolean now = Breath.untilEruption(t) < IN || Breath.stage(t) == Breath.Stage.ERUPTION;
        Place.Post bench = place.posts.stream().filter(o -> o.task() == Place.Task.WAY).findFirst().orElse(null);
        if (bench == null || !now && !inside) {
            return false;
        }
        Person p = self.person();
        if (now && !inside) {
            double d = Math.hypot(bench.x() - p.x(), bench.z() - p.z());
            goes += dt;
            if (there) {
                there = false;
                goes = 0;
                says("That's the warning. Into the bell. Down, under the rim, and up.");
                faces = 0;
            }
            if (d > POOL && goes < 9) {
                heads(bench.x(), p.y(), bench.z(), POOL - 0.4, true, dt);
                return true;
            }
            dives(bench);
            inside = true;
        } else if (!now) {
            inside = false;
            dives(post = post());
            there = true;
            return true;
        }
        self.settles(bench.x(), bench.y(), bench.z(), yaw(bench));
        self.stands(Pose.SITS);
        return true;
    }

    /** From the bell's middle to where the pool ends. */
    private static final double POOL = 6;

    private void dives(Place.Post to) {
        Person p = self.person();
        play.heard(Sound.SPLASH, p.x(), p.y() + 0.3, p.z(), 0.8f, 0.9f);
        self.carries(null);
        walks = false;
        legs.stop();
        self.puts(to.x(), to.y(), to.z(), yaw(to));
        legs.at(to.x(), to.y(), to.z(), yaw(to));
        play.heard(Sound.SPLASH, to.x(), to.y(), to.z(), 0.6f, 1.1f);
    }

    private void home(float dt) {
        if (waits(dt)) {
            return;
        }
        if (place == null || post == null) {
            stops(dt);
            return;
        }
        at += dt;
        boolean sleeps = night() && woken <= 0;
        if (there && (at > next && !bed(post) || bed(post) != sleeps)) {
            at = 0;
            next = 35 + dice.nextInt(90);
            moves(post());
        }
        if (there) {
            does();
        } else {
            walk(dt);
        }
    }

    /** They are where they want to be. */
    private void does() {
        self.settles(post.x(), post.y(), post.z(), yaw(post));
        self.stands(switch (post.task()) {
            case SITS -> Pose.SITS;
            case SLEEPS -> Pose.SLEEPS;
            case STIRS -> Pose.STIRS;
            case SWEEPS -> Pose.SWEEPS;
            case MENDS -> Pose.MENDS;
            case WRITES -> Pose.WRITES;
            case LEANS -> Pose.LEANS;
            case LOOKS_OUT -> Pose.LOOKS_OUT;
            case HAMMERS -> Pose.HAMMERS;
            case SCRAPES -> Pose.SCRAPES;
            case READS -> Pose.READS;
            default -> Pose.STANDS;
        });
        self.carries(switch (post.task()) {
            case SWEEPS -> Kind.BROOM;
            case STIRS -> Kind.SPOON;
            case HAMMERS -> Kind.HAMMER;
            default -> null;
        });
    }

    private void walk(float dt) {
        goes += dt;
        self.carries(null);
        Person p = self.person();
        double d = Math.hypot(post.x() - p.x(), post.z() - p.z());
        if (d < (bed(post) || seat(post) ? 1.3 : 0.45) && Math.abs(post.y() - p.y()) < 1.6) {
            arrives();
            return;
        }
        if (goes > 25 || legs.how() == Legs.How.LOST && goes > 4) {
            // Nobody wonders how somebody got to the next room whom they didn't see go there.
            if (!looksAt()) {
                self.puts(post.x(), post.y(), post.z(), yaw(post));
                arrives();
            } else {
                stops(dt);
            }
            return;
        }
        heads(post.x(), post.y(), post.z(), bed(post) || seat(post) ? 1 : 0.3, false, dt);
    }

    private void arrives() {
        there = true;
        at = 0;
        legs.stop();
        walks = false;
    }

    /** Whether the player looks their way. */
    private boolean looksAt() {
        Person p = self.person();
        double dx = p.x() - play.player.x;
        double dz = p.z() - play.player.z;
        double off = Math.abs(Math.IEEEremainder(Math.atan2(dz, dx) - Math.toRadians(play.player.yaw), 2 * Math.PI));
        return Math.hypot(dx, dz) < 3 || off < 1.1 && Math.hypot(dx, dz) < 45 && play.town.folk.sees(p.x(), p.y() + 1.5, p.z(), play.player.x, play.player.y + 1.5, play.player.z);
    }

    private void heads(double x, double y, double z, double near, boolean hurries, float dt) {
        if (!walks) {
            Person p = self.person();
            double[] s = Legs.stand(play.world, p.x(), p.y() + 0.2, p.z());
            if (s != null && Math.hypot(s[0] - p.x(), s[2] - p.z()) < 2.5) {
                legs.at(s[0], s[1], s[2], p.yaw());
            } else {
                legs.at(p.x(), p.y(), p.z(), p.yaw());
            }
            walks = true;
            looked = 9;
        }
        looked += dt;
        if (!legs.looking() && !legs.committed() && looked > (hurries ? 0.8f : 4)) {
            looked = 0;
            double[] to = Legs.stand(play.world, x, y, z);
            legs.sends(to == null ? x : to[0], to == null ? y : to[1], to == null ? z : to[2], near);
        }
        self.stands(Pose.STANDS);
        legs.tick(dt, hurries && self.lame() > 0.8);
        self.led(legs.body);
    }

    /** They stay where they are. */
    private void stops(float dt) {
        if (walks && legs.body.onGround) {
            legs.stop();
            walks = false;
            self.lands();
        } else if (walks) {
            legs.tick(dt, false);
            self.led(legs.body);
        }
    }

    // ------------------------------------------------------------------ while somebody is there

    void tick(float dt) {
        Person p = self.person();
        if (p.dead()) {
            if (!left) {
                left = true;
                play.keepers.died(this, slain);
            }
            return;
        }
        if (self.fights()) {
            fought = true;
            walks = false;
            Visitor v = self.at();
            if (v == null || v.down() || off(v) > 26 || !robbed && v == play.town && off(v) > 9) {
                self.stops();
            }
        } else if (self.flees() || p.yields()) {
            fought = true;
            walks = false;
        }
        mends(dt);
        if (rings > 0 && (rings -= dt) <= 0) {
            bell();
        }
    }

    private boolean slain;

    private double off(Visitor v) {
        Person p = self.person();
        return Math.hypot(Math.hypot(v.x() - p.x(), v.z() - p.z()), v.y() - p.y());
    }

    @Override
    public void goes(float dt) {
        double d = away();
        blade -= dt;
        faces -= dt;
        if (fought) {
            fought = false;
            self.draws(null);
            there = false;
            goes = 0;
            legs.at(self.person().x(), self.person().y(), self.person().z(), self.person().yaw());
        }
        if (self.person().talking()) {
            stops(dt);
            self.carries(null);
            self.stands(there && post != null && seat(post) ? Pose.SITS_TALKING : self.speaks() ? Pose.TALKS : Pose.LISTENS);
            if (!(there && post != null && seat(post))) {
                self.faces(play.player.x, play.player.z, dt);
            }
            return;
        }
        if (robbed) {
            pursues(d, dt);
            return;
        }
        notices(d, dt);
        if (faces > 0 && !(there && post != null && (seat(post) || bed(post)))) {
            stops(dt);
            self.stands(self.speaks() ? Pose.TALKS : Pose.STANDS);
            self.faces(play.player.x, play.player.z, dt);
            there = false;
            goes = 0;
            return;
        }
        if (guards(d, dt)) {
            return;
        }
        home(dt);
    }

    /** What they make of whoever is there. */
    private void notices(double d, float dt) {
        if (woken > 0) {
            woken -= dt;
        }
        boolean in = place != null && play.ruins.refuge(play.player.x, play.player.y, play.player.z) == place || d < GREETS;
        if (self.person().asleep()) {
            // Whoever keeps a lamp sleeps lightly: steps on the boards, and they are up.
            if (nr == 0 && d < 7 && play.town.steps() > d * 0.8 && in) {
                woken = 90;
                says(pick("Who's that? ...Come in, then. Come in.", "Mm? A lamp. Somebody with a lamp. Sit."));
                greeted = true;
            }
            return;
        }
        if (d > 40) {
            greeted = false;
            return;
        }
        if (!in || !self.sees(play.town) || play.down()) {
            return;
        }
        if (play.keepers.carried(house) == null && house.gone && place != null && !past.dead) {
            robbed();
            return;
        }
        if (play.town.armed() && blade <= 0 && play.town.talk == null) {
            blade = 45;
            greeted = true;
            says(house.of.camp() ? pick("Not in here. Put it away.", "Whatever that's for, it isn't in here.") : loud(pick("Put that away. Nobody draws one in this light.", "Not here. Out there you can do what you like.")));
        } else if (!greeted && (nr == 0 || dice.nextInt(400) == 0)) {
            greeted = true;
            says(greets());
        }
    }

    /** What the wind has done to their hearing one can hear in what they say. */
    private String loud(String s) {
        return house.of.layer() == Layer.THE_THROAT ? s.toUpperCase(java.util.Locale.ROOT).replace('.', '!') : house.of.layer() == Layer.CLOUD_FLOOR ? s.toLowerCase(java.util.Locale.ROOT) : s;
    }

    /** Somebody reaches for their relic: first they say so, then they stand before it. Whether they do. */
    private boolean guards(double d, float dt) {
        Device r = house.of.relic() && place != null ? play.keepers.relic(house) : null;
        if (r == null || d > 14 || self.person().asleep()) {
            return false;
        }
        boolean now = play.aim != null && play.aim.of() == r;
        if (now && !reaches && self.sees(play.town)) {
            reached++;
            says(reached == 1 ? loud(pick("Not that one.", "Not that one. The rest you can look at.")) : loud(pick("I said no.", "No. Look at me. No.")));
        }
        reaches = now;
        if (reached < 2 || Math.hypot(r.x - play.player.x, r.z - play.player.z) > 5) {
            return false;
        }
        double ux = play.player.x - r.x;
        double uz = play.player.z - r.z;
        double n = Math.max(0.1, Math.hypot(ux, uz));
        double x = r.x + ux / n * 0.95;
        double z = r.z + uz / n * 0.95;
        there = false;
        goes = 0;
        if (Math.hypot(x - self.person().x(), z - self.person().z()) > 0.5) {
            heads(x, r.y, z, 0.3, true, dt);
        } else {
            stops(dt);
            self.stands(Pose.STANDS);
            self.faces(play.player.x, play.player.z, dt);
        }
        return true;
    }

    /** The player's blood is in it, before their eyes. */
    void finds(String says) {
        house.furious = true;
        self.says(loud(says));
        faces = 6;
    }

    /** What is theirs is gone, and they know who has it. */
    void robbed() {
        if (robbed) {
            return;
        }
        house.wronged = true;
        robbed = true;
        hunts = 0;
        woken = 300;
        self.says(loud(stolen != null ? pick("You. Did you think it wouldn't remember me?", "There you are. And there it is.") : pick("Put. It. Back.", "Thief! That's my life you've got there!")));
        if (stolen == null) {
            play.keepers.tells();
        }
    }

    /** After whoever has it, as far as they can still see where they went. */
    private void pursues(double d, float dt) {
        hunts += dt;
        self.carries(null);
        if (stolen == null && !house.gone) {
            robbed = false; // it is back where it was
            says(loud("...Good. That's good. Now go away for a while."));
            return;
        }
        if (play.down() && d < 60) {
            if (d > 2) {
                heads(play.player.x, play.player.y, play.player.z, 1, true, dt);
                return;
            }
            Item theirs = play.keepers.carried(house);
            if (stolen != null || theirs != null && play.own.lose(theirs)) {
                robbed = false;
                Device d0 = stolen;
                stolen = null;
                play.devices.remove(d0);
                home(theirs != null ? theirs : d0.item);
                self.says(loud("Mine."));
                play.relay();
            }
            return;
        }
        if (d > 60 || stolen == null && hunts > 40) {
            robbed = false;
            there = false;
            goes = 0;
            greeted = true;
            return;
        }
        if (d < 3.4 && self.sees(play.town) && hunts > 1.6f) {
            stops(dt);
            self.lands();
            self.fights(play.town, arms());
            return;
        }
        self.draws(arms());
        heads(play.player.x, play.player.y, play.player.z, 2, true, dt);
    }

    @Override
    public void struck(Visitor by, boolean dead) {
        walks = false;
        self.lands();
        if (by == play.town) {
            slain = dead;
            house.wronged = true;
            if (play.town.talk != null && play.town.talk.who == self.person()) {
                play.town.leave();
            }
        }
        if (dead || by == null || self.person().yields()) {
            return;
        }
        if (self.beaten() && !robbed) {
            self.yields(by);
        } else if (!self.fights()) {
            if (by == play.town) {
                self.says(loud(pick("In my own house!", "What's the matter with you?")));
                play.keepers.near.stream().filter(k -> k != this && k.house == house && k.sees() && k.able()).forEach(k -> k.helps(by));
            }
            self.fights(by, arms());
        }
    }

    private boolean able() {
        return !self.person().dead() && !self.fights() && !self.flees() && !self.person().yields();
    }

    private void helps(Visitor by) {
        walks = false;
        self.lands();
        self.fights(by, arms());
    }

    @Override
    public void swung(Swing s) {
    }

    @Override
    public Item seen(Kind held) {
        return self.person().hooks().stream().filter(i -> i.kind() == held).findFirst().orElse(null);
    }

    // ------------------------------------------------------------------ talking

    String greets() {
        past.met = true;
        if (who == null) {
            return pick("It was dark, so I lit it. That's all it takes, as it turns out.", "You. I thought I might as well be useful.", "Come in. It's not mine, but I keep it.");
        }
        if (house.slain) {
            return loud("I know what you did. Say what you want, and then I want you gone.");
        }
        if (play.keepers.carried(house) != null) {
            return loud("You've got it with you. I can feel it from here. Give it back.");
        }
        if (house.furious) {
            return loud("You bled on it. Behind my back. Now you'll be walking out of my wall till I'm dead, and I don't get dead.");
        }
        if (house.wronged) {
            return loud("I haven't forgotten.");
        }
        if (!house.of.camp() && play.keepers.shunned()) {
            return loud("I've heard about you. Word gets down here too, only slower.");
        }
        return who.greets()[dice.nextInt(who.greets().length)];
    }

    private void choice(Town.Talk t, String label, Runnable act) {
        t.choices.add(new Town.Choice(label, act));
    }

    /** They answer, and there is more to ask. */
    private void answers(String what) {
        play.town.menu();
        play.town.says(loud(what));
    }

    boolean menu(Town.Talk t) {
        t.choices.clear();
        Item theirs = play.keepers.carried(house);
        if (theirs != null) {
            choice(t, "Here. It's yours. (Blood relic)", () -> returns(theirs));
        }
        if (who == null) {
            choice(t, "Where's the next lamp?", () -> answers(ahead()));
        } else if (play.keepers.welcome(house)) {
            if (house.of.camp()) {
                camp(t);
            } else {
                lamp(t);
            }
            choice(t, past.told == 0 ? "What's it like, living here?" : "Go on.", () -> answers(who.tells()[past.told++ % who.tells().length]));
            if (nr == 0 || house.of.layer() == Layer.THE_SPLINTERS) {
                choice(t, house.of.camp() ? "What's below here?" : "Where's the next lamp?", () -> answers(ahead()));
            }
            gifts(t);
        } else if (house.furious && !house.wronged) {
            gifts(t); // that can be made good
        }
        choice(t, "Go safely.", () -> {
            says(loud(pick("Lamp up, eyes down.", "And you.", "Come back this way, if you come back.")));
            play.town.leave();
        });
        return true;
    }

    /** They have it back. It isn't forgotten, but it is mended; unless they had to die for it. */
    private void returns(Item relic) {
        if (!play.own.lose(relic) || house.relic == null) {
            return;
        }
        play.keepers.brings(house, relic, house.relic[0], house.relic[1], house.relic[2], house.relic[3]);
        robbed = false;
        if (!house.slain) {
            house.wronged = false;
        }
        play.relay();
        answers(house.slain ? "Yes. It's mine. It doesn't make us even. There isn't an even for that." : "...You came back with it. Nobody does that. Sit down. No, sit. I'll be angry tomorrow.");
    }

    /** What the town's camps do: they sell, buy finds, and send them up. */
    private void camp(Town.Talk t) {
        boolean low = house.of.layer() == Layer.FOREST_DEPTHS;
        if (nr == 0) {
            choice(t, "What have you got?", () -> play.town.shop(self.person(), false));
            choice(t, "I've something from below. What do you give?", () -> play.town.shop(self.person(), true));
            choice(t, "Any news from up there?", () -> answers(play.keepers.supplied(self.person()) < 1 ? "None. Nobody's come down. That's the news."
                    : play.town.folk.news(self.person(), play.town, play.town.dice())));
        }
        if (low && nr == 3) {
            Item hand = play.own.hand;
            if (house.owed > 0 && now() > house.back) {
                choice(t, "What did they pay?", () -> {
                    int coins = house.owed;
                    house.owed = 0;
                    play.own.bag.put(Item.coins(coins));
                    play.relay();
                    answers(coins + ". That's with Biscuit's share off. The scribe counted it twice, and so did I.");
                });
            } else if (house.owed > 0) {
                choice(t, "Is it up there yet?", () -> answers("Give a mule time. It's two days, there and back, and the hall has to look at it from all sides."));
            }
            int pays = hand == null || hand.stolen() || !hand.kind().artifact() && hand.kind().sort != Kind.Sort.CURIO ? 0 : play.dealings.hall(hand, play.own.knows(hand.kind()));
            if (pays > 0 && house.owed == 0) {
                choice(t, "Take this up to the hall for me. (" + hand.kind().name(play.own.knows(hand.kind())) + ")", () -> {
                    if (play.own.hand != hand) {
                        return;
                    }
                    play.own.hand = null;
                    play.dealings.toHall(hand, Play.ME);
                    house.owed = Math.max(1, (int) (pays * Keepers.MULE));
                    house.back = now() + Keepers.TRIP * 24 * Day.HOUR;
                    play.relay();
                    answers("On Biscuit it goes. Two days. If I'm not back, the money isn't either, so don't you wish me ill.");
                });
            }
        }
    }

    /** What whoever keeps a lamp does for somebody who comes by. */
    private void lamp(Town.Talk t) {
        switch (house.of.layer()) {
            case HANGING_GARDENS -> choice(t, "Which of these hold?", () -> {
                boolean gives = days(now() - house.gave) > GIVES;
                if (gives) {
                    house.gave = now();
                    gives(new Item(Kind.COIL));
                }
                answers("What has roots in it holds. What's only broken off gives under you, and then it's somewhere else." + (gives ? " And take a rope. I plait them, there's nothing else to do with vine." : ""));
            });
            case THE_THROAT -> choice(t, "When does it turn?", () -> answers(breath()));
            case CLOUD_FLOOR -> choice(t, "Can you draw them off while I cross?", () -> {
                rings = 14;
                play.town.leave();
                says("there's a bell on a long rope. count to ten. then go, and go softly.");
            });
            case THE_SPLINTERS -> {
                if (play.keepers.took != null) {
                    choice(t, "My " + play.keepers.took.label.toLowerCase(java.util.Locale.ROOT) + " is gone.", () -> {
                        play.keepers.took = null;
                        answers(pick("Is it? Things fall through the boards here. You could see whether Tansy has one like it.", "Terrible. I'd look down. A long way down. Or ask Tansy what's come in."));
                    });
                }
            }
            case UPSIDE_DOWN_FOREST -> {
                if (play.own.injuries.any()) {
                    choice(t, "Can you mend this?", () -> {
                        mends = 1;
                        play.town.leave();
                        says("Give it here. Now don't move, and don't look at my hands, look at the lamp.");
                    });
                }
            }
            case OCEANIA -> choice(t, "How long has there been somebody here?", () -> answers("Count them. I make it twenty-six, on the wall. The first marks aren't letters. We don't know what they are. We put ours under them all the same."));
            case THE_DRAIN -> choice(t, "How long have we got?", () -> {
                int s = Math.round(Breath.untilEruption((float) play.air.time()));
                answers(s < 45 ? "None. Stay in. Hold on." : s < 120 ? "A minute, and a bit of another. I wouldn't." : "It's just been. You've " + (s / 60) + " minutes, near enough. Be inside something by then.");
            });
            case THE_BOILER -> {
                Item water = play.own.all().stream().filter(i -> i.kind() == Kind.PAIL).findFirst().orElse(null);
                choice(t, water == null ? "What do you need down here?" : "I've brought you water. (Pail)", () -> {
                    if (water == null) {
                        answers("Water. For the domes. They crack if they're dry. One pail. Nobody carries a pail to the bottom of the world. ...One did.");
                    } else if (play.own.part(water, 1) != null) {
                        house.fond += 3;
                        Item back = new Item(Fill.artifact(new Random(Day.dayOf(now()) * 7919 + house.fond), 2));
                        gives(back);
                        answers("Hear that? That's the dome drinking. Take this. It grew on somebody I liked.");
                    }
                });
                choice(t, "I'm going on down.", () -> answers("Yes. They all said it like that. If somebody there says your name, don't say theirs."));
            }
            default -> {
            }
        }
        swap(t);
    }

    private static double days(double seconds) {
        return seconds / (24 * Day.HOUR);
    }

    private String breath() {
        float t = (float) play.air.time();
        float p = Breath.phase(t);
        return switch (Breath.stage(t)) {
            case ERUPTION, OUT_BREATH -> "it's blowing up now. " + minutes((0.40f - p) * Breath.PERIOD) + ", then it holds still, then it pulls down and the door shuts. go up on this one, or wait for the next.";
            case LULL -> "it's holding still. now! this is when you go. half a minute, not more.";
            case IN_BREATH -> "it's pulling down. the door's shut. " + minutes((0.86f - p) * Breath.PERIOD) + " and it lets go.";
            case WARNING -> "it's making up its mind. it'll blow up in " + minutes((1 - p) * Breath.PERIOD) + ". don't be on a rope.";
        };
    }

    private static String minutes(float seconds) {
        return seconds < 50 ? "less than a minute" : seconds < 100 ? "a minute, a bit more" : "two minutes";
    }

    /** They give the player something, or lay it before their feet. */
    private void gives(Item i) {
        if (!play.own.take(i)) {
            play.lying.drop(i, play.player.x, play.player.y + 0.6, play.player.z, 0, 0, 0.4f, 0, play.air.age());
        }
        play.relay();
    }

    /** What nobody has down there: bread, cloth, a rope, and what is new. */
    private void gifts(Town.Talk t) {
        for (Kind k : new Kind[]{Kind.BREAD, Kind.CLOTH, Kind.COIL}) {
            Item i = house.of.camp() && k != Kind.BREAD ? null : play.own.all().stream().filter(o -> o.kind() == k).findFirst().orElse(null);
            if (i == null) {
                continue;
            }
            choice(t, "I brought you something. (" + k.label + ")", () -> {
                if (play.own.part(i, 1) == null) {
                    return;
                }
                house.fond++;
                if (house.fond > 2) {
                    house.furious = false;
                }
                play.relay();
                answers(k == Kind.BREAD ? who.bread() : k == Kind.CLOTH ? "Cloth. Real cloth, with a straight edge. I'd forgotten edges." : "Good rope. That's a year of not worrying about one thing.");
            });
        }
        if (!house.of.camp() && days(now() - house.news) > 3) {
            choice(t, "Do you want to hear what's new up there?", () -> {
                house.news = now();
                house.fond++;
                answers(pick("Tell me. No, slowly. Tell me what the weather was.", "Somebody died, somebody's married, and the hall pays less. ...It's always the same. Tell me anyway."));
            });
        }
    }

    // ------------------------------------------------------------------ swapping

    /** Fills their bag with what there is where they live, and now and then something they were given for a bed. */
    private void stocks() {
        if (past.bag != null && days(now() - past.filled) < RESTOCKS) {
            return;
        }
        Bag b = new Bag(Numbers.BAG_WIDE, Numbers.BAG_HIGH, true);
        if (past.bag != null && house.of.layer() == Layer.THE_SPLINTERS) {
            past.bag.items().stream().filter(i -> !i.kind().artifact()).limit(3).forEach(b::add);
        }
        Random r = new Random((long) (now() / 1000) * 31 + house.of.layer().ordinal() * 7 + nr);
        Kind[] of = switch (house.of.layer()) {
            case HANGING_GARDENS -> new Kind[]{Kind.COIL, Kind.GLOWCAP, Kind.QUICKTHORN};
            case THE_THROAT -> new Kind[]{Kind.SKIPSTONE, Kind.DRESSING, Kind.KNUCKLE};
            case CLOUD_FLOOR -> new Kind[]{Kind.STUMP_FEATHER, Kind.PALE_SKIN, Kind.GLOWCAP};
            case THE_SPLINTERS -> new Kind[]{Kind.COIL, Kind.LAMP, Kind.DRESSING, Kind.KNIFE, Kind.POWDER};
            case UPSIDE_DOWN_FOREST -> new Kind[]{Kind.MENDING_THREAD, Kind.DRESSING, Kind.DRESSING};
            case OCEANIA -> new Kind[]{Kind.NET, Kind.SHED_GLASS, Kind.GLOWCAP};
            default -> new Kind[]{Kind.SHED_GLASS, Kind.GLOWCAP};
        };
        for (Kind k : of) {
            Item i = new Item(k);
            b.add(i.times(Math.max(1, i.count())));
        }
        for (int i = 0; i < (house.of.layer() == Layer.THE_SPLINTERS ? 2 : 1); i++) {
            b.add(new Item(Fill.artifact(r, i)));
        }
        past.bag = b;
        past.filled = now();
        self.bag(b);
    }

    /** Thing for thing: what they would give for what the player holds. The partners give more than anybody, and one asks oneself why. */
    private void swap(Town.Talk t) {
        stocks();
        Item hand = play.own.hand;
        if (hand == null || hand.kind() == Kind.COINS || hand.kind() == Kind.BLOOD_RELIC) {
            return;
        }
        double worth = Numbers.worth(hand.kind()) * hand.count() * (house.of.layer() == Layer.THE_SPLINTERS ? 1.5 : house.fond > 2 ? 1.3 : 1.1);
        self.bag().items().stream().filter(i -> i.kind() != Kind.COINS && i.kind() != hand.kind() && Numbers.worth(i.kind()) * i.count() <= worth)
                .sorted(Comparator.comparingDouble((Item i) -> -Numbers.worth(i.kind()) * i.count())).limit(2).toList()
                .forEach(i -> choice(t, "Swap: your " + i.kind().name(play.own.knows(i.kind())) + " for my " + hand.kind().name(play.own.knows(hand.kind())) + "?", () -> {
                    if (play.own.hand == hand && self.bag().remove(i)) {
                        play.own.hand = i;
                        self.bag().add(hand);
                        past.bag = self.bag();
                        play.relay();
                        answers(house.of.layer() == Layer.THE_SPLINTERS ? pick("A pleasure. No, no going back on it.", "Done, and done. Don't show it to anybody from around here.") : pick("That'll do. It'll do well.", "Fair."));
                    }
                }));
    }

    // ------------------------------------------------------------------ what they do with their hands for somebody

    /** Under the mender's hands what is worst gets better, for as long as whoever it is stays there. */
    private void mends(float dt) {
        if (mends <= 0) {
            return;
        }
        if (!play.own.injuries.any() || away() > 4 || self.fights() || play.down()) {
            mends = 0;
            says(play.own.injuries.any() ? "Then not. It'll keep hurting, but that's yours to say." : "There. Go and break something else.");
            return;
        }
        Injuries.Part worst = null;
        for (Injuries.Part p : Injuries.Part.values()) {
            if (play.own.injuries.of(p).ordinal() > 0 && (worst == null || play.own.injuries.of(p).ordinal() > play.own.injuries.of(worst).ordinal())) {
                worst = p;
            }
        }
        if (worst != null) {
            play.own.injuries.heal(worst, dt / MENDS);
        }
        self.faces(play.player.x, play.player.z, dt);
        faces = 1;
        self.stands(Pose.MENDS);
    }

    /** A bell a long way off, on the far side of whatever is between it and the player: what hunts by ear goes there. */
    private void bell() {
        Person p = self.person();
        double a = Math.atan2(p.z() - play.player.z, p.x() - play.player.x);
        double x = p.x() + Math.cos(a) * 70;
        double z = p.z() + Math.sin(a) * 70;
        play.heard(Sound.TOWN_BELL, x, p.y() + 4, z, 0.5f, 0.8f);
    }

    // ------------------------------------------------------------------ what they know of the way on

    private String ahead() {
        if (house.of.layer() == Layer.FOREST_DEPTHS || house.of.layer() == Layer.THE_EDGE || house.of.next() != null) {
            Household next = house.of.next();
            Place p = play.keepers.where(next.layer());
            if (p == null) {
                return "Let me think. ...Ask me again in a moment.";
            }
            Person me = self.person();
            long down = Math.max(1, Math.round((me.y() - p.y) / 100));
            String far = down < 2 ? "A hundred blocks" : down * 100 + " blocks";
            play.book.signed(next.layer().name(), self.person().name(), 1, note(next, p));
            return cap(next.lamp()) + ". " + far + " down from here, over on " + Keepers.side(p.x - me.x(), p.z - me.z()).replace("where", "the side where") + ". " + hint(next.layer());
        }
        return "There isn't one. After this there's no lamp. There's something, but it isn't a lamp.";
    }

    /** What is written in the book of it. */
    static String note(Household next, Place p) {
        String s = cap(next.lamp()) + ": " + Math.round(-p.y / 10) * 10 + " down, on " + Keepers.side(p.x, p.z).replace("where", "the side where") + ".";
        return s.length() > com.example.abyss.item.Journal.NOTE ? s.substring(0, com.example.abyss.item.Journal.NOTE) : s;
    }

    private static String cap(String s) {
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private static String hint(Layer l) {
        return switch (l) {
            case FOREST_DEPTHS -> "There's poles, and a lamp over the path.";
            case HANGING_GARDENS -> "It's a house on a rope. If it isn't there, wait, it swings.";
            case THE_THROAT -> "A round stone in the wall. Knock when the wind stops.";
            case CLOUD_FLOOR -> "Listen for rain on slate. And don't call out.";
            case THE_SPLINTERS -> "You'll see the lanterns. Count your things before and after.";
            case UPSIDE_DOWN_FOREST -> "It hangs under a limb, and it's grown, not built. Say you're hurt, if you are.";
            case OCEANIA -> "At the water line. Go in at the ebb.";
            case THE_DRAIN -> "An iron bell, with a hole to get in by. Get in when it rings.";
            default -> "Black glass, and a light in it. Somebody lives there. Be polite.";
        };
    }
}
