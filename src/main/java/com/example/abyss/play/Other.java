package com.example.abyss.play;

import com.example.abyss.delve.Legs;
import com.example.abyss.delve.Who;
import com.example.abyss.entity.Gifts;
import com.example.abyss.item.Device;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Loose;
import com.example.abyss.item.Numbers;
import com.example.abyss.life.Person;
import com.example.abyss.life.Stranger;
import com.example.abyss.life.Stranger.Pose;
import com.example.abyss.life.Visitor;
import com.example.abyss.mob.Quarry;
import com.example.abyss.mob.Wild;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.air.Day;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.gen.places.Place;
import com.example.abyss.world.gen.places.Places;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.CompletableFuture;

/**
 * One of the other delvers while somebody is near: what they make of whoever comes by, and what they do about it. Nothing here holds the player or takes anything from
 * them by itself: whoever wants their bag says so and comes for it with a blade, and what comes of that is a fight like any other.
 */
final class Other implements Stranger.Mind {

    /** What they are about. */
    enum Does {
        /** By themselves: a few steps, a look round. */
        ABOUT,
        /** They have seen somebody, and show themselves; and then wait for them, or keep a hand on something because of what is in theirs. */
        HAILS, WAITS, GUARDS,
        /** They go after somebody and don't want to be seen at it; stand still because they are; and come up from behind. */
        FOLLOWS, FREEZES, CLOSES,
        /** They have seen somebody first, and look them over from behind something ({@link Scout}). */
        HIDES,
        /** Before them, with what they want. */
        DEMANDS,
        /** They look at somebody from where they are, and haven't made up their mind. */
        MEASURES,
        /** They go along with somebody for a while. */
        ALONG,
        /** After somebody they fight who isn't within an arm's reach, by whatever way there is. */
        PURSUES,
        /** Off, away from here. */
        LEAVES
    }

    /** From how far they see somebody by day, and from how near on they talk. */
    /** How far from where something bit them it is no more, in blocks. */
    private static final double CLEAR = 13;
    private static final double SEES = 30;
    private static final double TALKS = 5;
    /** From how far off they see light move among trees and rocks, whatever stands between. */
    private static final double GLOWS = 26;
    /** How much further than somebody of the town they hear steps: they have lived by that for a while. */
    private static final double EARS = 2.2;
    /** How far behind somebody they stay, and how far off they stand when they have come for what they want. */
    private static final double BEHIND = 11;
    private static final double BEFORE = 3.1;

    private final Play play;
    final Who who;
    /** Whose life this is a part of; null for somebody who was asked for. */
    com.example.abyss.delve.Life life;
    /** Whether the player killed them; and what was between them already when they came. */
    boolean slain;
    final boolean helpedBefore;
    final boolean unaskedBefore;
    final Others.Past past;
    final Stranger self;
    final Legs legs;
    final Craft craft;
    final Hunted hunted;
    final Scout scout;
    final Heed heed;
    /** They have made up their mind to strike without a word. */
    private boolean ambush;
    private boolean drew;
    private final Random dice;
    private double[] home;
    private Does does = Does.ABOUT;
    /** Seconds at that; until they do the next thing; and since they last looked for a way. */
    private float at;
    private float next = 4;
    private float looked = 9;
    private boolean walks;
    /** Which way they look while nothing is going on, and for how long yet. */
    private double glance;
    private float glances;
    private double toX;
    private double toY;
    private double toZ;
    /** Seconds somebody has looked their way, and not looked. */
    private float watched;
    private float unwatched;
    private int said;
    /** How much of what they have heard they have told already. */
    private int told;
    private boolean fought;
    private CompletableFuture<List<Place>> places;
    /** Whether somebody false has shown what they are. */
    private boolean turned;
    private boolean lamp;
    /** Whether they would show a light if nothing were against it, and how soon they open it again. */
    private boolean shows;
    private float shades;
    /** Whom they are after, or were a moment ago; and for how long already without getting there. */
    private Visitor foe;
    private float apart;
    private float tame;
    private float chased;
    /** Whom or what they run from. */
    private Visitor feared;
    /** Seconds until they look about for danger again. */
    private float wary;
    /** When they last called out about it. */
    private double warned = -99;
    /** How long somebody has stood still before them, with nothing in their hands. */
    private float calm;
    /** A rope of theirs that hangs for somebody else, and for how long yet; and where whoever goes along with them last stood. */
    private Device rope;
    private float ropes;
    private final double[] stood = new double[3];
    private float along;
    private float strayed;
    /** Something bit them that can't be got at: where, for how long they still mind it, how often on this way, and the dry ground they make for. */
    private double[] bite;
    private double[] bank;
    private float sought;
    private float dry;
    private int bitten;
    private int alongIn;
    private float binds;
    private float fetched;
    private boolean hunting;
    /** Their footwork; from when on they have the breath for it again; and whether they have seen the blow that comes. */
    final Spry spry;
    private double quick;
    private boolean saw;
    private double slipped = -9;
    private boolean slips;
    /** What they wore when they came, by bits. */
    private final int wore;

    Other(Play play, Who who, Others.Past past, Stranger.Made looks, double[] at) {
        this.play = play;
        this.who = who;
        this.past = past;
        helpedBefore = past.helped;
        unaskedBefore = past.unasked;
        home = at;
        dice = new Random(who.dice() * 31L + Double.hashCode(play.air.age()));
        self = play.town.folk.comes(who.id(), looks, at[0], at[1], at[2], at.length > 3 ? at[3] : dice.nextDouble() * 6.28, this);
        if (past.bag != null) {
            self.bag(past.bag);
        }
        if (past.hooks != null) {
            self.person().hooks().clear();
            self.person().hooks().addAll(past.hooks);
        }
        for (Kind.Part part : Kind.Part.values()) {
            if ((past.bare >> part.ordinal() & 1) != 0) {
                self.person().strips(part);
            }
        }
        wore = worn();
        turned = who.temper() == Who.Temper.FALSE && past.over; // they have shown what they are
        craft = new Craft(play, self, who.rank());
        spry = new Spry(play, self, craft.self());
        scout = new Scout(play, this, self, who);
        heed = new Heed(play, this, self);
        hunted = new Hunted(play, this, self);
        legs = new Legs(play.world, self::grown, gear());
        legs.patient = play.town.folk.patient;
        legs.feels(play.air);
        legs.at(at[0], at[1], at[2], self.person().yaw());
        lights(!bad() && who.temper() != Who.Temper.WARY);
        if (who.temper() == Who.Temper.NEEDY && !past.helped) {
            self.hurt(0.4f);
        }
        if (past.dead) {
            self.lies();
            lights(false);
        } else if (play.prey != null) {
            play.prey.pit.joins(hunted);
            hunting = true;
        }
    }

    /** Whether they go with their light open though they are of those who hide it from people: they don't know of anybody yet. */
    private boolean careless;

    /** They were on their way with their light open when somebody came near. */
    void careless() {
        careless = bad() || who.temper() == Who.Temper.WARY;
        lights(true);
    }

    private void lights(boolean open) {
        shows = open;
        shades = 0;
        shutter(!hides());
    }

    private void shutter(boolean open) {
        lamp = shows && open && craft.has(Kind.LAMP);
        self.lamp(lamp);
    }

    /** Whether they cover whatever light they would show: something has their ear or comes for lights, they are on the run, or whoever they are with goes in the dark. */
    private boolean hides() {
        return heed != null && heed.covers() || does == Does.LEAVES || does == Does.ALONG && (play.glow.shaded() || play.player.soft) && Day.light(play.air.now()) < 0.35f && away() < 16;
    }

    /** Covers their lamp and opens it again, as they have reason to. */
    private void shades(float dt) {
        shades -= dt;
        boolean open = shows && craft.has(Kind.LAMP) && !hides();
        if (open != lamp && (!open || shades < 0)) {
            shades = 2.5f;
            shutter(open);
            Person p = self.person();
            play.heard(Sound.SHUTTER, p.x(), p.y() + 1, p.z(), 0.6f, open ? 1.1f : 0.95f);
        }
    }

    /** Whether they set their feet down softly, for as long as nothing hurries them. */
    private boolean soft() {
        if (does == Does.LEAVES || does == Does.PURSUES || does == Does.DEMANDS) {
            return false;
        }
        double d = away();
        boolean slow = Math.hypot(play.player.vx, play.player.vz) < 2.6;
        return switch (does) {
            case HIDES -> watched <= 0 && d < 16;
            case FOLLOWS -> slow && d < 18;
            case CLOSES -> slow && watched <= 0 && d < 8;
            case ALONG -> (play.player.soft || heed.hushed()) && d < 12;
            default -> heed.on() || heed.hushed();
        };
    }

    /** Whether they go softly just now. */
    boolean softly() {
        return walks && legs.body.soft;
    }

    /** One of these, for whoever speaks for them. */
    String says(String... of) {
        return pick(of);
    }

    boolean lamp() {
        return lamp;
    }

    /** Something takes their light off them. Whether there was any. */
    boolean unlit() {
        boolean was = lamp;
        if (was) {
            craft.takes(Kind.LAMP);
            lights(false);
        }
        return was;
    }

    Quarry.Way way() {
        return !walks ? Quarry.Way.GROUND : legs.body.submerged > 0.3f ? Quarry.Way.WATER : legs.body.gifts.way == Gifts.Way.CLIMB ? Quarry.Way.ROPE
                : legs.body.onGround ? Quarry.Way.GROUND : Quarry.Way.AIR;
    }

    /** Whether they are after what somebody has, and don't hide it any more. */
    boolean bad() {
        return who.temper() == Who.Temper.ROBBER || turned;
    }

    /** Whether they go along with the player. */
    boolean along() {
        return does == Does.ALONG;
    }

    /** Whether they are off, away from somebody. */
    boolean runs() {
        return does == Does.LEAVES;
    }

    /** Which parts of them have something over them, by bits. */
    private int worn() {
        int on = 0;
        for (Kind.Part part : Kind.Part.values()) {
            on |= self.person().worn(part) == null ? 0 : 1 << part.ordinal();
        }
        return on;
    }

    /** What they fight with. */
    private Kind arms() {
        return craft.arms();
    }

    /** What they have to get about with, off their own hooks. */
    private Legs.Gear gear() {
        return new Legs.Gear() {
            @Override
            public int has(Kind k) {
                return self.person().hooks().stream().filter(i -> i.kind() == k).mapToInt(Item::count).sum();
            }

            @Override
            public Device hang(Kind k, double x, double y, double z) {
                Item i = craft.takes(k);
                Device d = i == null ? null : play.hangs(i, x, y, z);
                if (d == null) {
                    if (i != null) {
                        self.person().hooks().add(i);
                    }
                    return null;
                }
                play.heard(Sound.ROPE_RUNS, x, y, z, 0.8f, 1);
                rope = k == Kind.ENDLESS_ROPE ? d : rope;
                ropes = 45;
                return d;
            }

            @Override
            public void takes(Device d) {
                if (does != Does.ALONG || play.player.y < self.person().y() + 4) {
                    pulls();
                }
            }

            @Override
            public Device pours(double x, double y, double z) {
                Item i = craft.takes(Kind.UPWARD_BUCKET);
                Device d = i == null ? null : play.pours(i, x, y, z);
                if (d == null && i != null) {
                    self.person().hooks().add(i);
                }
                return d;
            }

            @Override
            public Gifts.Climbs climbs() {
                return play.player.gifts.climbs;
            }

            @Override
            public List<double[]> lines() {
                Person p = self.person();
                return play.devices.stream().filter(d -> d.rope() && Math.hypot(d.x - p.x(), d.z - p.z()) < 60)
                        .map(d -> new double[]{d.x, d.z, d.y, d.extent}).toList();
            }
        };
    }

    /** Their rope comes down to them, or up, if nobody has taken it meanwhile. */
    private void pulls() {
        if (rope != null && play.devices.remove(rope)) {
            self.person().hooks().add(rope.item);
            play.heard(Sound.ROPE_RUNS, self.person().x(), self.person().y() + 1, self.person().z(), 0.6f, 1.2f);
        }
        rope = null;
    }

    double away() {
        Person p = self.person();
        double dx = p.x() - play.player.x;
        double dy = p.y() - play.player.y;
        double dz = p.z() - play.player.z;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /** Nobody is near any more: what is remembered of them. */
    void leaves() {
        Person p = self.person();
        if (p.dead() && !past.dead) {
            died();
        }
        past.at = !p.dead() && legs.committed() ? home : new double[]{p.x(), p.y(), p.z()};
        past.hooks = new ArrayList<>(p.hooks());
        past.bare |= wore & ~worn();
        if (past.met || past.wronged || past.dead) {
            past.bag = self.bag();
        }
    }

    /** They go, and what they had out in the world with them. */
    void ends() {
        pulls();
        craft.ends();
        leaves();
        if (hunting && play.prey != null) {
            play.prey.pit.leaves(hunted);
            hunting = false;
        }
        if (past.wronged && !past.dead) {
            play.others.told(this); // they live, and they talk
        }
    }

    private void died() {
        past.dead = true;
        past.grows = play.air.age();
        past.met = true;
    }

    String state() {
        Person p = self.person();
        return String.format(Locale.ROOT, "%s, %s, rank %d: %s%s at %.1f %.1f %.1f, %.0f away, legs %s", p.name(), who.temper(), who.rank(), does,
                p.dead() ? " dead" : self.fights() ? " fighting" : self.flees() ? " running" : p.yields() ? " gave up" : "", p.x(), p.y(), p.z(), away(), legs.how());
    }

    // ------------------------------------------------------------------ what happens to them

    /** A tick, whatever they are in the middle of. */
    void tick(float dt) {
        Person p = self.person();
        if (p.dead()) {
            if (!past.dead) {
                died();
                pulls();
                craft.ends();
            }
            if (hunting && play.prey != null) {
                play.prey.pit.leaves(hunted);
                hunting = false;
            }
            lights(false);
            return;
        }
        hunted.tick(dt);
        heed.tick(dt);
        if (careless && notices(away())) {
            careless = false;
            lights(false); // that is all there is to be seen of it from afar: a light that goes out
            play.heard(Sound.SHUTTER, p.x(), p.y() + 1, p.z(), 0.6f, 0.95f);
        }
        shades(dt);
        craft.tick(dt);
        boolean eyes = looksAt();
        watched = eyes ? watched + dt : 0;
        unwatched = eyes ? 0 : unwatched + dt;
        if (rope != null && (ropes -= dt) < 0) {
            pulls();
        }
        if (self.fights()) {
            fight(dt);
        } else if (self.flees()) {
            // They know ways out of here that the town's people don't.
            feared = self.at();
            self.stops();
            fought = true;
            turned |= foe == play.town && who.temper() == Who.Temper.FALSE;
        } else if (p.yields()) {
            fought = true;
            walks = false;
        } else if (does != Does.PURSUES) {
            craft.rests();
            if ((wary -= dt) < 0) {
                wary = 0.3f;
                looksOut();
            }
        }
    }

    /** In the middle of a fight: what they have besides their arm; and whether it goes on like this. */
    private void fight(float dt) {
        fought = true;
        walks = false;
        foe = self.at();
        double d = off(foe);
        if (spry.on()) {
            spry.follows(foe.x(), foe.y(), foe.z());
            spry.tick(dt);
            return;
        }
        if (hadEnough()) {
            feared = foe;
            self.stops();
            return;
        }
        boolean clear = clear(foe);
        craft.fights(foe, clear && !(foe == play.town && play.hidden()), dt);
        if (darts(d, clear)) {
            return;
        }
        if (!bad() && d > 9 && foe != play.town && foe instanceof Foe f && f.goes() || !bad() && foe == play.town && d > 14) {
            self.stops(); // whoever runs from them may run
            return;
        }
        // Something that lives there and has had enough of them may go.
        tame = foe.beast() && !foe.armed() && d > 2.6 ? tame + dt : 0;
        if (foe.down() || d > 40 || tame > 2) {
            tame = 0;
            self.stops();
            return;
        }
        // Up on something, or across a gap: nobody gets there on foot, and they have more than feet.
        boolean near = d < 7 && Math.abs(foe.y() - self.person().y()) < 1.8 && clear;
        apart = near ? 0 : apart + dt;
        if (apart > 1.4f && self.able()) {
            self.stops();
            fought = false;
            chased = 0;
            go(Does.PURSUES);
            return;
        }
        if (foe == play.town && (wary -= dt) < 0) {
            wary = 0.3f;
            Foe b = beast(5);
            if (b != null && off(b) < d) {
                foe = b; // that is nearer, and has more teeth
                self.fights(b, craft.arms());
            }
        }
    }

    /** Whether they would rather live than win this: before it is so bad that nobody would let them go. One in five never does. */
    private boolean hadEnough() {
        if (Math.floorMod(who.dice() / 3, 5) == 0 || !self.able() || self.lame() < 0.7 || craft.busy() || foe.down()) {
            return false;
        }
        boolean winning = foe == play.town && play.own.injuries.legs(com.example.abyss.item.Injuries.State.BROKEN) > 0;
        return self.person().health() < (winning ? 0.25f : bad() ? 0.42f : 0.5f);
    }

    /** Out of the way of a blow, or across to somebody: the further they have come, the quicker they are at it, and the sooner again. */
    private boolean darts(double d, boolean clear) {
        boolean comes = foe.strikes() && d < 3.6;
        boolean first = comes && !saw;
        saw = comes;
        if (who.rank() < 1 || play.air.age() < quick || !clear || craft.busy() || !self.steady() || self.swings()) {
            return false;
        }
        boolean goes = first && dice.nextInt(100) < 20 + 14 * who.rank() ? spry.hops(foe.x(), foe.z())
                : craft.near() && d > 5 && d < 16 && spry.begins(Spry.Wants.NEAR, foe.x(), foe.y(), foe.z());
        if (goes || d > 5) {
            quick = play.air.age() + (goes ? 3.4 - 0.5 * who.rank() : 0.5);
        }
        return goes;
    }

    @Override
    public boolean slips(Visitor from) {
        if (play.air.age() > slipped + 0.5) {
            slipped = play.air.age();
            slips = self.lame() >= 0.7 && self.able() && dice.nextInt(10) < 5 + who.rank();
        }
        return slips;
    }

    private double off(Visitor v) {
        Person p = self.person();
        return Math.hypot(v.x() - p.x(), v.z() - p.z());
    }

    private boolean clear(Visitor v) {
        Person p = self.person();
        return play.town.folk.sees(p.x(), p.y() + 1.5, p.z(), v.x(), v.y() + v.height() * 0.6, v.z());
    }

    /** What is out to hurt somebody nearest to them, or null. */
    private Foe beast(double within) {
        if (play.prey == null) {
            return null;
        }
        Person p = self.person();
        Wild best = null;
        double least = within;
        for (Wild m : play.prey.pit.around(p.x(), p.y() + 1, p.z(), within)) {
            double d = Math.hypot(m.x() - p.x(), m.z() - p.z()) - m.wide();
            if (m.means() && m.weight() < 100 && d < least && Math.abs(m.y() - p.y()) < 6) {
                least = d;
                best = m;
            }
        }
        return best == null ? null : Foe.beast(play, best, p, hunted);
    }

    /** What stands there and has just hit them. */
    Foe beastAt(double x, double z) {
        if (play.prey == null) {
            return null;
        }
        Wild best = null;
        double least = 4;
        for (Wild m : play.prey.pit.around(x, self.person().y() + 1, z, 4)) {
            double d = Math.hypot(m.x() - x, m.z() - z);
            if (!m.dead() && d < least) {
                least = d;
                best = m;
            }
        }
        return best == null ? null : Foe.beast(play, best, self.person(), hunted);
    }

    /** Whether they would stand up to that: whoever has been down here for longer stands up to more. */
    private boolean dares(Visitor v) {
        boolean up = v instanceof Foe f && f.self() instanceof Person q ? q.delver() <= who.rank() + 1 : v.might() <= 9 + 9 * who.rank();
        return up && self.person().health() > 0.35f && !self.person().out() && self.able();
    }

    /** Looks about for what means harm: to them, or to whoever they are with. */
    private void looksOut() {
        if (!self.free() || legs.committed() || self.person().talking()) {
            return;
        }
        boolean fond = !bad() && !past.wronged && past.met;
        Foe b = beast(bad() ? 9 : 14);
        if (b != null) {
            if (dares(b)) {
                if (off(b) < 8 || fond && Math.hypot(b.x() - play.player.x, b.z() - play.player.z) < 8) {
                    if (fond && away() < 14 && play.air.age() > warned + 20) {
                        warned = play.air.age();
                        self.says(pick("Behind you! Mine's the left side!", "Up! It's coming!", "Stay off its front!"));
                    }
                    attacks(b);
                }
            } else if (off(b) < 11 && does != Does.LEAVES) {
                if (away() < 16 && !bad() && play.air.age() > warned + 20) {
                    warned = play.air.age();
                    self.says(pick("Run! Not that way. Run!", "That's too big for us. Move!", "Leave it! Go!"));
                }
                runsFrom(b);
            }
            return;
        }
        // Whoever goes for somebody they like, or goes for one of theirs.
        for (Other o : play.others.near) {
            if (o == this || o.self.person().dead() || !o.self.fights() || Math.hypot(o.self.person().x() - self.person().x(), o.self.person().z() - self.person().z()) > 20) {
                continue;
            }
            if (!bad() && o.bad() && (o.foe == play.town && !past.wronged && play.others.liked() > -3 || o.foe instanceof Foe f && f.self() instanceof Person) && dares(play.others.between(this, o))
                    && clear(play.others.between(this, o))) {
                self.says(pick("Leave them be!", "Hey! Try it with two of us!", "Not here you don't!"));
                attacks(play.others.between(this, o));
                return;
            }
        }
    }

    private void attacks(Visitor v) {
        foe = v;
        apart = 0;
        spry.stops();
        lands();
        self.fights(v, arms());
    }

    private void runsFrom(Visitor v) {
        feared = v;
        self.draws(null);
        looked = 9;
        go(Does.LEAVES);
    }

    /** Their feet are on the ground and their own again, whatever they were on the way to. */
    private void lands() {
        if (walks) {
            legs.stop();
            walks = false;
            self.lands();
        }
    }

    @Override
    public void swung(com.example.abyss.life.Swing s) {
        craft.swung(s);
    }

    @Override
    public Item seen(Kind held) {
        return craft.seen(held);
    }

    @Override
    public void struck(Visitor by, boolean dead) {
        lands();
        if (dead) {
            spry.stops();
            if (!past.dead) {
                died();
                pulls();
                craft.ends();
            }
            if (by == play.town) {
                play.others.killed(this);
            }
            return;
        }
        if (by == null) {
            // Whatever it was, it is out of reach in the water or in its hole: away from there.
            dry = 60;
            bitten++;
            bite = new double[]{self.person().x(), self.person().y(), self.person().z()};
            sought = 0;
            return;
        }
        boolean mine = by == play.town;
        if (mine) {
            if (!past.wronged && !bad() && does != Does.GUARDS) {
                past.unasked = true; // nobody had given them a reason
            }
            past.wronged = true;
            past.met = true;
        }
        if (self.person().yields() || self.person().out()) {
            return;
        }
        if (self.beaten()) {
            if (!by.beast() && off(by) < 3 && !slips(by) && dice.nextInt(3) > 0) {
                spry.stops();
                self.yields(by);
            } else {
                runsFrom(by);
            }
        } else if (self.fights()) {
            if (by != foe && (foe == null || off(by) < off(foe) - 0.5 || dice.nextInt(3) == 0)) {
                attacks(by);
            }
        } else if (dares(by) || !by.beast()) {
            if (mine && !bad()) {
                self.says(pick("What are you doing?", "Stop! What did I do?", "All right. All right, then."));
            }
            attacks(by);
        } else {
            runsFrom(by);
        }
    }

    /** Whether the player looks their way, and could see them there. */
    private boolean looksAt() {
        Person p = self.person();
        double dx = p.x() - play.player.x;
        double dz = p.z() - play.player.z;
        double d = Math.hypot(dx, dz);
        double off = Math.abs(Math.IEEEremainder(Math.atan2(dz, dx) - Math.toRadians(play.player.yaw), 2 * Math.PI));
        return off < 0.75 && d < 40 && play.town.folk.sees(p.x(), p.y() + 1.5, p.z(), play.player.x, play.player.y + 1.5, play.player.z);
    }

    /** Whether they know that somebody is there: they see them, or their light, or hear them. */
    private boolean notices(double d) {
        return self.sees(play.town) || d < 1.5 * SEES && play.glare() > d * 0.6 && looksClear() || play.glare() > 0 && d < GLOWS || d < EARS * play.town.steps();
    }

    /** They have seen the player, and begin to look them over. For clips. */
    void spots() {
        scout.begins();
        go(Does.HIDES);
    }

    private boolean looksClear() {
        Person p = self.person();
        return play.town.folk.sees(p.x(), p.y() + 1.6, p.z(), play.player.x, play.player.y + 1.2, play.player.z);
    }

    // ------------------------------------------------------------------ what they do

    private void go(Does d) {
        does = d;
        at = 0;
        said = 0;
    }

    @Override
    public void goes(float dt) {
        at += dt;
        looked += dt;
        dry -= dt;
        double d = away();
        if (spry.on() && does != Does.LEAVES && does != Does.PURSUES) {
            spry.tick(dt);
            return;
        }
        if (does == Does.PURSUES) {
            pursues(dt);
            return;
        }
        if (fought) {
            fought = false;
            self.draws(null);
            legs.at(self.person().x(), self.person().y(), self.person().z(), self.person().yaw());
            after(d);
        }
        if (feared != null && does == Does.LEAVES) {
            craft.flees(feared.x(), feared.y(), feared.z(), feared.beast());
        }
        if (binds(dt) || fetches(dt)) {
            return;
        }
        if (bad()) {
            hunts(d, dt);
        } else {
            welcomes(d, dt);
        }
    }

    /** It is over. Whoever had enough goes; whoever won takes what they came for, if there is anybody left to take it from. */
    private void after(double d) {
        Visitor was = foe;
        foe = null;
        if (feared != null) {
            go(Does.LEAVES);
            if (feared == play.town) {
                past.over = true;
            }
        } else if (was == play.town || was == null) {
            if (play.down() && bad()) {
                go(Does.DEMANDS); // it lies there
            } else {
                past.over = true;
                go(self.beaten() || bad() ? Does.LEAVES : Does.WAITS);
            }
        } else {
            if (was.down() && !bad() && d < 14 && past.met) {
                self.says(was.beast() ? pick("Down. Are you whole?", "That's that. Breathe.", "Hah! Did you see that?") : pick("They won't be back. Are you whole?", "That's one less in the dark."));
            }
            go(bad() ? Does.ABOUT : along > 0 ? Does.ALONG : past.met ? Does.WAITS : Does.ABOUT);
        }
    }

    /** After somebody, over whatever is between them. */
    private void pursues(float dt) {
        chased += dt;
        if (foe == null || foe.down() || off(foe) > 45 || chased > 16 || !bad() && off(foe) > 14 || foe instanceof Foe f && f.goes() || foe.beast() && !foe.armed()) {
            lands();
            self.draws(null);
            go(Does.ABOUT);
            if (foe != null) {
                after(away());
            }
            return;
        }
        if (spry.on()) {
            spry.aims(Spry.Wants.NEAR, foe.x(), foe.y(), foe.z());
            spry.tick(dt);
            return;
        }
        boolean clear = clear(foe);
        craft.fights(foe, clear && !(foe == play.town && play.hidden()), dt);
        if (clear && spry.gifted() && off(foe) > 6 && off(foe) < 30 && play.air.age() > quick && !legs.committed() && !craft.busy()) {
            quick = play.air.age() + 1.2;
            if (darting(Spry.Wants.NEAR, foe)) {
                return;
            }
        }
        if (off(foe) < 5.5 && Math.abs(foe.y() - self.person().y()) < 1.4 && clear && !legs.committed() && (legs.body.onGround || !walks)) {
            attacks(foe);
            return;
        }
        walk(foe.x(), foe == play.town && play.player.onGround || foe != play.town ? foe.y() : stood[1], foe.z(), 2, true, dt);
        if (!walks || legs.how() == Legs.How.LOST && legs.body.onGround) {
            self.faces(foe.x(), foe.z(), dt);
        }
    }

    /** Nobody leaves a blade like that lying: they go and get it. */
    private boolean fetches(float dt) {
        Loose l = does == Does.LEAVES || does == Does.DEMANDS || self.person().talking() ? null : craft.misses();
        if (l == null || fetched > 25) {
            fetched = l == null ? 0 : fetched;
            return false;
        }
        fetched += dt;
        walk(l.x, l.y, l.z, 0.8, false, dt);
        return true;
    }

    /** Sees to what is hurt, once nobody is after them. */
    private boolean binds(float dt) {
        if (binds <= 0 && self.person().health() < 0.6f && does != Does.LEAVES && does != Does.DEMANDS && does != Does.CLOSES && who.temper() != Who.Temper.NEEDY
                && (craft.has(Kind.DRESSING) || craft.has(Kind.MENDING_THREAD)) && !self.person().talking()) {
            if (craft.takes(Kind.DRESSING) == null) {
                craft.takes(Kind.MENDING_THREAD);
            }
            binds = 4;
        }
        if (binds <= 0) {
            return false;
        }
        binds -= dt;
        stands(dt);
        self.stands(Pose.CROUCHES);
        self.mends(0.11f * dt);
        return true;
    }

    // ------------------------------------------------------------------ somebody who is glad of company

    private void welcomes(double d, float dt) {
        boolean there = !play.down();
        boolean armed = play.town.armed();
        if (invited && does == Does.ABOUT && there) {
            comesTo(d, dt);
            return;
        }
        if (play.player.onGround) {
            stood[0] = play.player.x;
            stood[1] = play.player.y;
            stood[2] = play.player.z;
        }
        boolean shuns = past.wronged || play.others.liked() < -5;
        calm = there && d < 16 && !armed && Math.hypot(play.player.vx, play.player.vz) < 0.8 ? calm + dt : 0;
        if (shuns && there && d < 16 && notices(d) && does != Does.LEAVES) {
            self.says(past.wronged ? pick("You. Stay away from me.", "Not another step.", "I remember you.")
                    : pick("I know what you did. We all do. Stay there.", "It's you they talk about. Don't come near me."));
            self.draws(arms());
            feared = play.town;
            go(Does.LEAVES);
        }
        if (does != Does.LEAVES && !shuns && fireside(d, armed, there, dt)) {
            return;
        }
        switch (does) {
            case ABOUT -> {
                about(dt);
                if (there && d < 28 && notices(d) && (legs.how() != Legs.How.GOING || !legs.committed())) {
                    go(shy() ? Does.MEASURES : Does.HAILS);
                }
            }
            case HAILS -> {
                boolean lame = needs();
                if (!lame && said == 0 && at < 12 && !looksClear()) {
                    walk(play.player.x, play.player.y, play.player.z, 5, false, dt); // out from behind whatever stands between
                    if (looksClear()) {
                        at = 0;
                    }
                    return;
                }
                stands(dt);
                self.faces(play.player.x, play.player.z, dt);
                self.stands(at < 2.6f && !heed.hushed() ? Pose.WAVES : lame || heed.hushed() ? Pose.CROUCHES : Pose.STANDS);
                if (said == 0 && at > 0.35f) {
                    said++;
                    remembers();
                    self.says(heed.hushed() ? pick("Shh. Softly. Something's listening.", "Not a sound. Come here, slowly.") : lame ? pick("Over here! Please. I can't get up.", "Is that a light? Here! I'm hurt.", "Don't go past. Please don't go past.")
                            : !past.met && play.others.liked() > 4 ? pick("You're the one they tell of! Come here, come here.", "It's you! I heard about you, two camps up.") : past.met ? pick("You again! Still in one piece.", "Hey! It's me.", "There you are. Come over.")
                            : pick("Hey! You there. I'm coming down slow, see? Both hands.", "Hello! Somebody with a light! Come over, I don't bite.", "Ho! A delver? Over here!"));
                    past.met = true;
                }
                if (at > 3) {
                    go(Does.WAITS);
                }
            }
            case WAITS -> {
                boolean talks = self.person().talking();
                boolean lame = needs();
                if (!lame && !talks && d > (walks ? 3.4 : TALKS) && d < 26 && at > 2 && at < 40) {
                    walk(play.player.x, play.player.y, play.player.z, 4, false, dt); // a few steps to meet them
                } else {
                    stands(dt);
                    self.faces(play.player.x, play.player.z, dt);
                    self.stands(lame ? Pose.CROUCHES : self.speaks() ? Pose.TALKS : Pose.STANDS);
                }
                if (betrays(d, talks, there)) {
                    return;
                }
                if (armed && d < 6.5 && !talks && there) {
                    go(Does.GUARDS);
                } else if (d > 30 || at > 60 && !talks && d > 6) {
                    go(Does.ABOUT);
                }
            }
            case GUARDS -> {
                // Whoever comes up with a blade out may mean it. A step back, and a hand on their own.
                stands(dt);
                self.faces(play.player.x, play.player.z, dt);
                self.stands(at > 0.5f ? Pose.THREATENS : Pose.STANDS);
                if (said == 0) {
                    said++;
                    self.says(pick("Put that away, and we can talk.", "What's that for? Put it away.", "Easy. That goes on your hook, or this stays in my hand."));
                }
                if (at > 0.5f) {
                    self.draws(arms());
                }
                if (d < 3.6) {
                    back(1.9, dt);
                }
                if (!armed && at > 1) {
                    self.draws(null);
                    self.says(pick("Better. You never know, down here.", "Thanks. Last one didn't.", "Good. Now I can hear myself think."));
                    go(Does.WAITS);
                    at = 6;
                } else if (d > 14) {
                    self.draws(null);
                    go(Does.WAITS);
                }
            }
            case MEASURES -> measures(d, armed, there, dt);
            case ALONG -> along(d, there, dt);
            case LEAVES -> off(dt);
            default -> go(Does.ABOUT);
        }
    }

    /** The light of somebody's fire has drawn them: they are on their way to it. */
    private boolean invited;

    /** They have seen a light that stays where it is, and come to look who sits there. */
    void invited() {
        invited = true;
    }

    private void comesTo(double d, float dt) {
        if (d > 8 && at < 60) {
            walk(play.player.x, play.player.y, play.player.z, 5, false, dt);
            return;
        }
        invited = false;
        if (d > 16) {
            return; // there is no way there
        }
        past.met = true;
        remembers();
        self.says(pick("Saw your light. Is there room for one more?", "I thought it was a lamp somebody lost. May I?", "You've got a fire. I've got nothing, but I'm quiet."));
        go(Does.WAITS);
    }

    /** By a fire of their own they stay sitting, whoever comes; and say something to whoever does. Whether they are at that. */
    private boolean fireside(double d, boolean armed, boolean there, float dt) {
        if (does != Does.ABOUT && does != Does.WAITS && does != Does.HAILS || needs() || !play.fires.by(this) || armed && d < 6.5 && there || shy() && there && d < 17) {
            return false;
        }
        if (!play.fires.sits(this, d, dt)) {
            return false;
        }
        if (hailed && d > 40) {
            hailed = false;
        } else if (!hailed && there && d < 13 && !self.person().talking() && notices(d)) {
            hailed = true;
            remembers();
            self.says(who.temper() == Who.Temper.FALSE ? pick("Come in, come in! Sit! It's warm. Put your bag down.", "Company! Sit here. No, here, by me.")
                    : past.met ? pick("You. Sit down, it's still going.", "I hoped that was you. There's a stone free.") : pick("There's room. Mind the kettle, there isn't one.", "Sit, if you like. It's not much of a fire.", "I heard you a while ago. Come and get warm."));
            past.met = true;
        }
        does = Does.WAITS;
        return true;
    }

    private boolean hailed;

    /** Whether it is over between them, one way or the other. */
    boolean over() {
        return past.over;
    }

    /** They have what they were after out of the bag of somebody who sleeps, and are on their way with it. */
    void robs(List<Item> what) {
        takes(what);
        turned = true;
        past.over = true;
        lights(false);
        for (int k = 0; k < 40; k++) {
            double a = dice.nextDouble() * 6.28;
            double far = 14 + dice.nextDouble() * 16;
            double[] to = Legs.stand(play.world, play.player.x + Math.cos(a) * far, play.player.y, play.player.z + Math.sin(a) * far);
            if (to != null && Math.abs(to[1] - play.player.y) < 8) {
                self.puts(to[0], to[1], to[2], a);
                legs.at(to[0], to[1], to[2], a);
                break;
            }
        }
        feared = play.town;
        go(Does.LEAVES);
    }

    /** Whether they keep to themselves until they know what somebody is about: so do others, when they have heard nothing good of them. */
    private boolean shy() {
        return !past.trusts && (who.temper() == Who.Temper.WARY || who.temper() == Who.Temper.FRIEND && play.others.liked() < -2);
    }

    /** Whether they are in no state to get up. */
    private boolean needs() {
        return who.temper() == Who.Temper.NEEDY && !past.helped;
    }

    /** They stand where they are, in the dark, and wait what somebody does: who stands still with empty hands is all right. */
    private void measures(double d, boolean armed, boolean there, float dt) {
        stands(dt);
        self.faces(play.player.x, play.player.z, dt);
        self.stands(Pose.STANDS);
        if (d > 34 || !there) {
            go(Does.ABOUT);
            return;
        }
        if (said == 0 && d < 17) {
            said = 1;
            calm = 0;
            past.met = true;
            self.says(armed ? pick("That's near enough, with that in your hand.", "Put it away first. Then stand still.") : pick("That's near enough. Stand still a moment.", "Stop there. Let me look at you."));
        }
        if (said > 0 && d < 5.5 && calm < 2.5f) {
            // Whoever comes on all the same wants something.
            self.says(pick("I said stand still. No. No, I'm going.", "No. I've seen how this goes."));
            feared = play.town;
            go(Does.LEAVES);
        } else if (said > 0 && calm > 3) {
            past.trusts = true;
            remembers();
            lights(true);
            self.says(pick("...All right. Come on, then. Slowly.", "Good. The other kind never manages that.", "Fine. You'll do."));
            go(Does.WAITS);
        } else if (said == 1 && at > 14 && d < 17) {
            said = 2;
            self.says(pick("Hands empty, feet still. It's not hard.", "I'm waiting."));
        }
    }

    /** Whoever is false waits until somebody has their back to them, and near. */
    private boolean betrays(double d, boolean talks, boolean there) {
        if (who.temper() != Who.Temper.FALSE || play.fires.by(this) || truce() || talks || !there || past.over || at < 8 || unwatched < 1.8f || d > 6) {
            return false;
        }
        turned = true;
        lights(false);
        self.draws(arms());
        play.heard(Sound.CHISEL, self.person().x(), self.person().y() + 1.1, self.person().z(), 0.35f, 1.7f); // it comes off its hook
        go(Does.CLOSES);
        return true;
    }

    /** They come along: a few steps behind, over whatever the way goes, and with a rope where there is none. */
    /** Whether a rope of theirs hangs somewhere for whoever they go along with. */
    boolean waits() {
        return rope != null;
    }

    private void along(double d, boolean there, float dt) {
        along += dt;
        double down = self.person().y() - stood[1];
        if (betrays(d, self.person().talking(), there)) {
            along = 0;
            return;
        }
        if (Layer.forY((int) stood[1]).ordinal() != alongIn || along > 600) {
            along = 0;
            home = new double[]{self.person().x(), self.person().y(), self.person().z()};
            self.says(pick("This is as far as I go. Mind your feet.", "Not down there. Not again. Luck to you.", "Here's where I turn round. It was good, having somebody."));
            go(Does.WAITS);
            return;
        }
        if (bitten >= 3 && !minds()) {
            along = 0;
            bitten = 0;
            home = new double[]{self.person().x(), self.person().y(), self.person().z()};
            self.says(pick("Something bites in there. I'm not going back!", "It bites! Go on without me!"));
            go(Does.WAITS);
            return;
        }
        if (!there || minds() || shuns(stood[0], stood[2])) {
            stands(dt);
            self.stands(Pose.CROUCHES);
            return;
        }
        if (rope != null && down < -4) {
            // It hangs there for whoever comes after.
            stands(dt);
            self.faces(play.player.x, play.player.z, dt);
            self.stands(Pose.LOOKS_OUT);
            if (said != 7) {
                said = 7;
                self.says(pick("It holds! Come down, I'll wait.", "Rope's good! Your turn."));
            }
            return;
        }
        if (heed.on() && d < 8 && !legs.committed()) {
            stands(dt);
            self.stands(Pose.CROUCHES);
            self.faces(heed.at()[0], heed.at()[2], dt);
        } else if (d > 5.5 || walks && d > 3.4) {
            walk(stood[0], stood[1], stood[2], 2.4, d > 9, dt);
            strayed = legs.how() == Legs.How.LOST || d > 26 ? strayed + dt : 0;
        } else {
            if (rope != null && Math.abs(down) < 3) {
                pulls();
            }
            strayed = 0;
            stands(dt);
            if (!walks) {
                self.stands(Pose.STANDS);
                self.faces(play.player.x, play.player.z, dt);
            }
        }
        if (strayed > 24) {
            along = 0;
            strayed = 0;
            home = new double[]{self.person().x(), self.person().y(), self.person().z()};
            self.says(pick("I can't get over there! Go on without me!", "No way round for me! Go on!"));
            go(Does.WAITS);
        }
    }

    // ------------------------------------------------------------------ somebody who is after a bag

    /** Whether they or whoever they are after are in the light of somebody who keeps a lamp: nobody draws anything there, for there is no other door to knock on. */
    private boolean truce() {
        return play.keepers.truce(play.player.x, play.player.y, play.player.z) || play.keepers.truce(self.person().x(), self.person().y(), self.person().z());
    }

    private void hunts(double d, float dt) {
        boolean there = !play.down();
        if (there && does != Does.LEAVES && truce()) {
            self.draws(null);
            if (does != Does.ABOUT) {
                go(Does.ABOUT);
            }
            about(dt);
            return;
        }
        if (!there && does != Does.ABOUT && does != Does.LEAVES) {
            loots(d, dt);
            return;
        }
        switch (does) {
            case ABOUT -> {
                about(dt);
                if (there && !past.over && d < 45 && notices(d)) {
                    if (past.shied > 0 && scout.theirs() > past.shied * 0.85f) {
                        go(Does.LEAVES); // they know who that is, and nothing about them has got weaker
                    } else {
                        scout.begins();
                        go(Does.HIDES);
                    }
                }
            }
            case HIDES -> {
                if (d > 70) {
                    go(Does.ABOUT);
                    return;
                }
                switch (scout.tick(d, watched, dt)) {
                    case GOES -> {
                        past.shied = scout.theirs();
                        go(Does.LEAVES);
                    }
                    case ASKS -> {
                        ambush = false;
                        go(Does.FOLLOWS);
                    }
                    case STRIKES -> {
                        ambush = true;
                        drew = false;
                        go(Does.FOLLOWS);
                    }
                    default -> {
                    }
                }
            }
            case FOLLOWS -> {
                // Behind them, as far as steps are heard, and never while they look.
                double yaw = Math.toRadians(play.player.yaw);
                double bx = play.player.x - Math.cos(yaw) * BEHIND;
                double bz = play.player.z - Math.sin(yaw) * BEHIND;
                if (watched > 0.25f && d < 26) {
                    go(Does.FREEZES);
                } else if (d < BEHIND + 4 && unwatched > 3.5f && at > 3) {
                    go(Does.CLOSES);
                } else if (d > BEHIND + 2) {
                    walk(d > 24 ? play.player.x : bx, play.player.y, d > 24 ? play.player.z : bz, 3, d > 20, dt);
                } else {
                    stands(dt);
                    self.stands(Pose.CROUCHES);
                    self.faces(play.player.x, play.player.z, dt);
                }
                if (d > 70) {
                    go(Does.ABOUT);
                }
            }
            case FREEZES -> {
                stands(dt);
                self.stands(d > 12 ? Pose.CROUCHES : Pose.STANDS);
                self.faces(play.player.x, play.player.z, dt);
                if (d < 7 || watched > 3 && d < 15) {
                    go(ambush ? Does.CLOSES : Does.DEMANDS); // there is no use in it any more
                } else if (unwatched > 1.2f) {
                    go(Does.FOLLOWS);
                    at = 2;
                }
            }
            case CLOSES -> {
                walk(play.player.x, play.player.y, play.player.z, ambush ? 1.2 : 2, watched > 0.25f || Math.hypot(play.player.vx, play.player.vz) > 3, dt); // who runs is heard
                if (ambush && d < 7 && !drew) {
                    drew = true;
                    self.draws(arms());
                    play.heard(Sound.CHISEL, self.person().x(), self.person().y() + 1.1, self.person().z(), 0.35f, 1.7f); // the only warning there is
                } else if (ambush && (d < 3 || watched > 0.35f && d < 9) && looksClear()) {
                    past.met = true;
                    attacks(play.town);
                } else if (ambush && d < 5.2) {
                    return; // nearly there
                } else if (d < 5.2 || watched > 0.7f && d < 9) {
                    go(Does.DEMANDS);
                } else if (d > 22 || at > 14) {
                    go(Does.FOLLOWS);
                }
            }
            case DEMANDS -> demands(d, dt);
            case LEAVES -> off(dt);
            default -> go(Does.ABOUT);
        }
    }

    private void demands(double d, float dt) {
        if (turned) {
            // They have eaten at the same fire. There is nothing more to say, and hardly time for that.
            stands(dt);
            self.draws(arms());
            self.stands(Pose.THREATENS);
            self.faces(play.player.x, play.player.z, dt);
            if (scout.silent(false)) {
                attacks(play.town);
            } else if (said == 0) {
                said++;
                self.says(pick("It's nothing to do with you.", "You should have looked round.", "Sorry. No, I'm not."));
            } else if (at > 0.9f) {
                attacks(play.town);
            }
            return;
        }
        past.met = true;
        self.draws(arms());
        boolean talks = self.person().talking();
        if (d > 5.5 && d < 14 && said < 3) {
            walk(play.player.x, play.player.y, play.player.z, 3, true, dt);
        } else {
            stands(dt);
            self.faces(play.player.x, play.player.z, dt);
            self.stands(Pose.THREATENS);
            if (!walks && d > BEFORE + 0.7) {
                forth(1.7, dt);
            } else if (!walks && d < BEFORE - 1) {
                back(1.6, dt);
            }
        }
        if (said == 0 && d < 9) {
            said++;
            self.says(pick("That's far enough.", "Don't turn round so fast.", "No further."));
        } else if (said == 1 && at > 2.4f) {
            said++;
            self.says(pick("The bag. Put it down, and you walk.", "Your bag. I'll not ask what's in it.", "Bag on the ground. Nobody has to bleed for it."));
        } else if (said == 2 && at > 5 && fears()) {
            self.says(pick("...No. No, my mistake. I took you for somebody else.", "All right. All right, I never saw you."));
            self.draws(null);
            past.over = true;
            feared = play.town;
            go(Does.LEAVES);
        } else if (said == 2 && at > 11 && !talks) {
            said++;
            self.says(pick("Last time I say it.", "You're thinking. Don't."));
        } else if (said >= 1 && d > 13 || said == 3 && at > 15.5f && !talks) {
            strikes();
        }
    }

    /** Whether they think better of it: somebody with a blade up and more behind it than they have. */
    private boolean fears() {
        return play.town.armed() && play.town.might() + (play.others.liked() < -5 ? 14 : 0) > 24 + 14 * who.rank();
    }

    private void strikes() {
        if (play.town.talk != null && play.town.talk.who == self.person()) {
            play.town.leave();
        }
        self.says(pick("Have it your way.", "Then I'll take it off you.", "Stupid. Stupid!"));
        attacks(play.town);
    }

    /** Whoever they were after lies there: they take what they came for, and go. */
    private void loots(double d, float dt) {
        if (d > 2) {
            walk(play.player.x, play.player.y, play.player.z, 1, false, dt);
            return;
        }
        stands(dt);
        self.stands(Pose.CROUCHES);
        if (at > 3 && !past.over) {
            past.over = true;
            if (!play.body.away()) { // the dead keep theirs where they fell
                takes(play.own.bag.empty());
            }
            go(Does.LEAVES);
        }
    }

    private void takes(List<Item> what) {
        for (Item i : what) {
            if (!self.bag().add(i)) {
                play.lying.drop(i, self.person().x(), self.person().y() + 0.6, self.person().z(), 0, 0, 0.4f, 0, play.air.age());
            }
        }
        past.bag = self.bag();
        play.relay();
    }

    // ------------------------------------------------------------------ getting about

    private void about(float dt) {
        if (minds()) {
            stands(dt);
            home = new double[]{self.person().x(), self.person().y(), self.person().z()};
            return;
        }
        if (heed.on()) {
            heed.attends(dt);
            return;
        }
        if (!needs() && play.fires.sits(this, away(), dt)) {
            return;
        }
        next -= dt;
        if (next <= 0 && !legs.looking()) {
            next = 14 + dice.nextFloat() * 22;
            double a = dice.nextDouble() * 6.28;
            double r = 3 + dice.nextDouble() * 9;
            double[] to = Legs.stand(play.world, home[0] + Math.cos(a) * r, home[1], home[2] + Math.sin(a) * r);
            if (to != null) {
                toX = to[0];
                toY = to[1];
                toZ = to[2];
                begins();
                legs.sends(toX, toY, toZ, 1);
            }
        }
        if (walks && (legs.how() == Legs.How.GOING || legs.looking() || legs.committed())) {
            moves(false, dt);
        } else {
            stands(dt);
            self.stands((int) (at / 9) % 3 == 1 ? Pose.LOOKS_OUT : Pose.STANDS);
            glances -= dt;
            if (glances < 0) {
                // Nobody down here looks the same way for long.
                glances = 2.5f + dice.nextFloat() * 4;
                glance += (dice.nextBoolean() ? 1 : -1) * (1 + dice.nextDouble() * 1.6);
            }
            self.faces(self.person().x() + Math.cos(glance), self.person().z() + Math.sin(glance), dt * 0.5f);
        }
    }

    /** Off, and not in anybody's sight any more: down, if that is what they have the means for. */
    private void off(float dt) {
        Visitor from = feared == null ? play.town : feared;
        double d = from.down() ? 99 : off(from);
        if (d > (from.beast() ? 26 : 40) || at > 75) {
            stands(dt);
            if (walks) {
                return;
            }
            self.draws(null);
            self.stands(Pose.STANDS);
            if (at > (from.beast() ? 8 : 60)) {
                home = new double[]{self.person().x(), self.person().y(), self.person().z()};
                feared = null;
                go(along > 0 ? Does.ALONG : Does.ABOUT);
            }
            return;
        }
        if (spry.on()) {
            spry.aims(Spry.Wants.AWAY, from.x(), from.y(), from.z());
            spry.tick(dt);
            return;
        }
        // Whoever has somebody at their heels doesn't stand and think. Who can go over an edge goes for one, once they are out of reach.
        boolean ways = legs.flies() && !spry.gifted();
        if (feared != null && d < (ways ? 4.5 : 18) && play.air.age() > quick - 1 && !legs.committed() && !(ways && legs.how() == Legs.How.GOING)) {
            if (darting(Spry.Wants.AWAY, from)) {
                return;
            }
            quick = play.air.age() + 1.6;
        }
        if ((looked > 3 || looked > 0.5 && legs.how() != Legs.How.GOING) && !legs.looking() && !legs.committed()) {
            Person p = self.person();
            double best = -1e9;
            boolean air = legs.flies();
            for (int k = 0; k < (air ? 6 : 3); k++) {
                double a = Math.atan2(p.z() - from.z(), p.x() - from.x()) + (dice.nextDouble() - 0.5) * (at > 8 || k > 1 ? 3 : 1.2);
                double far = 24 + dice.nextDouble() * 10;
                double down = air && k > 1 ? 12 + dice.nextDouble() * 34 : 0;
                double[] to = Legs.stand(play.world, p.x() + Math.cos(a) * far, p.y() - down, p.z() + Math.sin(a) * far);
                double worth = to == null ? -1e9 : Math.hypot(to[0] - from.x(), to[2] - from.z()) + (p.y() - to[1]) * 0.8;
                if (worth > best) {
                    best = worth;
                    toX = to[0];
                    toY = to[1];
                    toZ = to[2];
                }
            }
        }
        walk(toX, toY, toZ, 3, true, dt);
    }

    /** Off they go, with no way looked for. */
    private boolean darting(Spry.Wants wants, Visitor v) {
        if (!self.steady()) {
            return false;
        }
        lands();
        return spry.begins(wants, v.x(), v.y(), v.z());
    }

    private void begins() {
        if (!walks) {
            Person p = self.person();
            legs.at(p.x(), p.y(), p.z(), p.yaw());
            walks = true;
        }
    }

    /** Goes somewhere that may move, looking for a new way every so often. */
    void walk(double x, double y, double z, double near, boolean hurries, float dt) {
        if (minds() || shuns(x, z)) {
            stands(dt); // not past that again
            return;
        }
        heads(x, y, z, near, hurries, dt);
    }

    private void heads(double x, double y, double z, double near, boolean hurries, float dt) {
        begins();
        double moved = Math.hypot(x - toX, z - toZ);
        if (!legs.looking() && !legs.committed() && looked > 0.7f && (moved > 2 || legs.how() != Legs.How.GOING) || looked > 4) {
            looked = 0;
            toX = x;
            toY = y;
            toZ = z;
            legs.sends(x, y, z, near);
        }
        moves(hurries, dt);
    }

    private void moves(boolean hurries, float dt) {
        boolean soft = soft();
        self.stands(soft ? Pose.CROUCHES : Pose.STANDS);
        legs.softly(soft);
        legs.tick(dt, hurries && !soft && self.lame() > 0.8);
        self.led(legs.body);
        if (legs.body.gifts.way == Gifts.Way.CLIMB) {
            play.hung.grips(legs.body.x, legs.body.y, legs.body.z, play.air.age());
        }
    }

    boolean wet() {
        Person p = self.person();
        return Legs.wet(play.world, p.x(), p.y(), p.z());
    }

    /** Whether they are still where something got at them. */
    private boolean minds() {
        return shuns(self.person().x(), self.person().z()) || dry > 50 && bite != null && wet();
    }

    /** Whether they wouldn't go there now, because of what bit them. */
    private boolean shuns(double x, double z) {
        return dry > 0 && bite != null && Math.hypot(x - bite[0], z - bite[2]) < CLEAR;
    }

    /** Dry ground: the nearest, or if something bit them, as near as it can be and out of its reach. */
    private double[] bank() {
        Person p = self.person();
        if (dry <= 0 || bite == null) {
            return Legs.bank(play.world, p.x(), p.y(), p.z());
        }
        double[] best = null;
        double least = 1e9;
        for (int i = 0; i < 10; i++) {
            double a = i * Math.PI / 5;
            double[] s = Legs.stand(play.world, bite[0] + Math.cos(a) * (CLEAR + 4), p.y(), bite[2] + Math.sin(a) * (CLEAR + 4));
            if (s != null && Math.hypot(s[0] - bite[0], s[2] - bite[2]) > CLEAR) {
                double d = Math.hypot(s[0] - p.x(), s[2] - p.z()) + 2 * Math.abs(s[1] - p.y());
                if (d < least) {
                    least = d;
                    best = s;
                }
            }
        }
        return best != null ? best : Legs.bank(play.world, p.x(), p.y(), p.z());
    }

    /** Nobody stays in the water who has no business there, nor where they were bitten. */
    private void ashore(float dt) {
        sought -= dt;
        if (legs.how() != Legs.How.GOING && !legs.looking() && sought < 0) {
            bank = bank();
            sought = 4;
        }
        if (bank == null) {
            moves(false, dt);
        } else {
            heads(bank[0], bank[1], bank[2], 1, true, dt);
        }
    }

    /** They stay where they are, once their feet are on something. */
    void stands(float dt) {
        if (minds() || walks && !legs.committed() && !legs.body.onGround && legs.body.submerged > 0.2f) {
            ashore(dt);
            return;
        }
        if (!walks) {
            return;
        }
        if (legs.committed() || !legs.body.onGround) {
            moves(false, dt);
            return;
        }
        legs.stop();
        walks = false;
        self.lands();
    }

    private void back(double speed, float dt) {
        double[] u = from();
        self.steps(u[0], u[1], speed, dt);
    }

    private void forth(double speed, float dt) {
        double[] u = from();
        self.steps(-u[0], -u[1], speed, dt);
    }

    private double[] from() {
        double dx = self.person().x() - play.player.x;
        double dz = self.person().z() - play.player.z;
        double n = Math.max(0.1, Math.hypot(dx, dz));
        return new double[]{dx / n, dz / n};
    }

    // ------------------------------------------------------------------ talking

    private String pick(String... of) {
        return of[dice.nextInt(of.length)];
    }

    String greets() {
        if (bad()) {
            return does == Does.DEMANDS ? "The bag. I won't say it again." : truce() ? "Not here. Nobody does it here. Out there's something else." : "...";
        }
        if (past.wronged) {
            return "I've nothing to say to you.";
        }
        if (needs()) {
            return "It's the leg. And the side. I can't look at the side. Have you anything? Anything clean?";
        }
        if (does == Does.ALONG) {
            return pick("What is it?", "Still behind you.", "Go on, I'm listening.");
        }
        if (play.own.injuries.any() && !past.gave) {
            return "You're hurt. Sit, sit. Let me see.";
        }
        return pick("Good to hear a voice that isn't mine.", self.person().name() + ". And you've come from up there. How's the sky?", "Mind the edge. Go on, what is it?");
    }

    boolean menu(Town.Talk t) {
        Town town = play.town;
        t.choices.clear();
        if (bad()) {
            if (does == Does.DEMANDS) {
                t.choices.add(new Town.Choice("Take it. (your bag, and all that is in it)", () -> {
                    takes(play.own.bag.empty());
                    pays("Clever. Now stand there till you can't hear me.");
                }));
                Item hand = play.own.hand;
                if (hand != null) {
                    t.choices.add(new Town.Choice("Take this, and go. (" + hand.kind().label + ")", () -> offers(hand)));
                }
                t.choices.add(new Town.Choice("No.", this::strikes));
            } else {
                t.choices.add(new Town.Choice("Never mind.", town::leave));
            }
            return true;
        }
        if (!past.wronged) {
            if (needs()) {
                Kind has = has(Kind.DRESSING) ? Kind.DRESSING : has(Kind.MENDING_THREAD) ? Kind.MENDING_THREAD : null;
                if (has != null) {
                    t.choices.add(new Town.Choice("Here. Hold still. (" + has.label + ")", () -> helped(has)));
                }
            } else if (play.own.injuries.any() && !past.gave) {
                t.choices.add(new Town.Choice("Have you anything for this?", () -> {
                    past.gave = true;
                    Item i = new Item(Kind.DRESSING);
                    if (!play.own.take(i)) {
                        play.lying.drop(i, play.player.x, play.player.y + 0.6, play.player.z, 0, 0, 0.4f, 0, play.air.age());
                    }
                    play.relay();
                    town.menu();
                    town.says("Here. Tight, but not so tight it goes white. No, keep it. Somebody did it for me once.");
                }));
            }
            if (play.fires.by(this)) {
                t.choices.add(new Town.Choice("Would you keep watch while I sleep?", () -> {
                    play.fires.watches(this);
                    town.leave();
                    self.says(who.temper() == Who.Temper.FALSE ? pick("Of course. Sleep. I'll look after everything.", "I'm not tired at all. You put your head down.") : pick("Go on. I'll wake you if it's anything.", "I'll sit up. You'd do it for me.", "That side of the fire. I'll watch the dark one."));
                    play.sleep.lie();
                }));
            }
            t.choices.add(new Town.Choice("What's ahead of me?", () -> town.says(ahead())));
            if (life != null && !needs()) {
                t.choices.add(new Town.Choice(told == 0 ? "Seen anybody down here?" : "Anything else?", () -> {
                    String news = play.others.news(this, told);
                    told = news == null ? 0 : told + 1;
                    town.menu();
                    town.says(news != null ? news : pick("Not a soul. Suits me.", "Nobody. You're the first in days.", "No. If there's anybody, they keep to themselves."));
                }));
            }
            if (who.temper() == Who.Temper.FALSE && past.lamps < 2) {
                t.choices.add(new Town.Choice(past.lamps == 0 ? "Whose lamps are those?" : "Where are they now?", () -> {
                    past.lamps++;
                    town.menu();
                    town.says(past.lamps == 1 ? "These? Found them. People put things down, and don't come back." : "...Down. Everybody goes down, here. You first, I'm slow.");
                }));
            }
            if (does != Does.ALONG && !needs() && (who.rank() > 0 || who.temper() == Who.Temper.FALSE) && !play.own.injuries.any()) {
                t.choices.add(new Town.Choice("Come with me for a while?", this::comes));
            } else if (does == Does.ALONG) {
                t.choices.add(new Town.Choice("I'll go on alone from here.", () -> {
                    along = 0;
                    pulls();
                    home = new double[]{self.person().x(), self.person().y(), self.person().z()};
                    town.leave();
                    self.says(pick("As you like. I'll be about here.", "Then I'll sit down a while. Mind the edge."));
                    go(Does.WAITS);
                }));
            }
            Keepers.Kept dark = past.helped && life != null ? play.keepers.orphan() : null;
            if (dark != null) {
                t.choices.add(new Town.Choice("There's a house standing dark: " + dark.of.lamp() + ". Nobody keeps it.", () -> {
                    play.keepers.takesUp(dark, self.person().name());
                    play.others.careers().stays(life, dark.of.lamp());
                    town.leave();
                    self.says("Dark? No. No, that won't do. ...I wasn't going to be a delver much longer anyway. I'll light it.");
                    feared = null;
                    go(Does.LEAVES);
                }));
            }
            Item hand = play.own.hand;
            Item for0 = hand == null ? null : swaps(hand);
            if (for0 != null) {
                t.choices.add(new Town.Choice("Swap: your " + for0.kind().label + " for my " + hand.kind().label + "?", () -> {
                    if (play.own.hand == hand && self.bag().remove(for0)) {
                        play.own.hand = for0;
                        self.bag().add(hand);
                        past.bag = self.bag();
                        play.relay();
                        if (!past.dealt) {
                            past.dealt = true;
                            play.others.speaks(0.5f);
                        }
                        town.menu();
                        town.says(pick("Done. Don't tell me what it's worth.", "Fair's fair.", "I was tired of carrying that."));
                    }
                }));
            }
        }
        t.choices.add(new Town.Choice("Go safely.", () -> {
            self.says(pick("You too. Lamp up, eyes down.", "And you. I'll be about.", "Come back this way, if you come back."));
            town.leave();
        }));
        return true;
    }

    private boolean has(Kind k) {
        return play.own.all().stream().anyMatch(i -> i.kind() == k);
    }

    /** Somebody gives them what they need, and they are on their feet again. They don't forget it, and they don't keep it to themselves. */
    private void helped(Kind k) {
        Item i = play.own.all().stream().filter(o -> o.kind() == k).findFirst().orElse(null);
        if (i == null || play.own.part(i, 1) == null) {
            return;
        }
        past.helped = true;
        self.mends(0.6f);
        play.others.speaks(2);
        // What they have that is worth most to somebody who goes on down.
        Item best = self.person().hooks().stream().filter(o -> o.kind() != Kind.LAMP && o.kind() != arms()).max(Comparator.comparingDouble(o -> Numbers.worth(o.kind()))).orElse(null);
        if (best != null) {
            craft.takes(best.kind());
            Item one = best.times(1);
            if (!play.own.take(one)) {
                play.lying.drop(one, play.player.x, play.player.y + 0.6, play.player.z, 0, 0, 0.4f, 0, play.air.age());
            }
        }
        play.relay();
        play.town.menu();
        play.town.says(best != null ? "Oh, that's... that's good. Listen. Take this, I'm going up and I'll never want it again." : "Oh, that's... that's good. I'll say your name to whoever I meet.");
    }

    private void comes() {
        play.town.leave();
        goesAlong();
        self.says(who.temper() == Who.Temper.FALSE ? pick("Gladly. After you.", "Why not. You go first, you've the better light.") : pick("Two lamps are better than one. Lead on.", "I could stand some company. Go on, I'm behind you.",
                "As far as this layer goes. Lead on."));
    }

    void goesAlong() {
        along = 0.01f;
        strayed = 0;
        alongIn = Layer.forY((int) self.person().y()).ordinal();
        stood[0] = play.player.x;
        stood[1] = play.player.y;
        stood[2] = play.player.z;
        go(Does.ALONG);
    }

    /** What they would give for something: what is worth no more to them than that. */
    private Item swaps(Item hand) {
        double worth = Numbers.worth(hand.kind()) * hand.count();
        return self.bag().items().stream().filter(i -> i.kind() != Kind.COINS && i.kind() != hand.kind() && i.count() == 1 && Numbers.worth(i.kind()) <= worth * 1.1)
                .max(Comparator.comparingDouble(i -> Numbers.worth(i.kind()))).orElse(null);
    }

    private void offers(Item hand) {
        if (Numbers.worth(hand.kind()) * hand.count() < 40 + 40 * who.rank()) {
            play.town.says("That? That's not even an insult.");
            return;
        }
        play.own.hand = null;
        takes(List.of(hand));
        pays("...That'll do. That'll do nicely.");
    }

    private void pays(String says) {
        past.over = true;
        play.town.leave();
        self.says(says);
        self.draws(null);
        go(Does.LEAVES);
    }

    /** Thinks of what stands about here, before anybody asks. */
    private void remembers() {
        if (places == null) {
            long seed = play.town.seed();
            double x = play.player.x;
            double y = play.player.y;
            double z = play.player.z;
            places = CompletableFuture.supplyAsync(() -> Places.of(seed).near(new ProceduralGenerator(seed), x, y, z, 160));
        }
    }

    /** What they know of the way on, and it is so: what stands near, what lives there, and who goes about. */
    private String ahead() {
        remembers();
        String beast = play.prey == null ? null : play.prey.pit.around(play.player.x, play.player.y, play.player.z, 70).stream().filter(m -> !m.dead() && m.weight() > 0.7f)
                .map(m -> m.kind().toLowerCase(Locale.ROOT).replace('_', ' ')).findFirst().orElse(null);
        Place p = places.isDone() && !places.isCompletedExceptionally() ? places.join().stream()
                .filter(q -> Math.hypot(q.x - play.player.x, q.z - play.player.z) > 20).min(Comparator.comparingDouble(q -> (q.kept() ? 0 : 60) + Math.hypot(q.x - play.player.x, q.z - play.player.z))).orElse(null) : null;
        StringBuilder out = new StringBuilder();
        if (p != null) {
            double dy = p.y - play.player.y;
            out.append(p.kept() ? "There's a shelter, " + p.name + ", " : "Somebody left a " + p.name + ", ").append(side(p.x, p.z)).append(dy < -8 ? " and further down. " : dy > 8 ? " and up. " : ". ");
        }
        if (beast != null) {
            out.append("And I heard ").append("aeiou".indexOf(beast.charAt(0)) >= 0 ? "an " : "a ").append(beast).append(" not long ago. ");
        }
        return out.isEmpty() ? "Let me think. ...Ask me again in a moment." : out.toString().trim();
    }

    private String side(double x, double z) {
        double off = Math.toDegrees(Math.IEEEremainder(Math.atan2(z - play.player.z, x - play.player.x) - Math.toRadians(play.player.yaw), 2 * Math.PI));
        return Math.abs(off) < 45 ? "straight on past me" : Math.abs(off) > 135 ? "behind you" : off > 0 ? "off to your right" : "off to your left";
    }
}
