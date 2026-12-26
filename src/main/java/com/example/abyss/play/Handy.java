package com.example.abyss.play;

import com.example.abyss.art.Folds;
import com.example.abyss.art.Gale;
import com.example.abyss.art.Honey;
import com.example.abyss.art.Motes;
import com.example.abyss.art.Rolling;
import com.example.abyss.art.SlowLight;
import com.example.abyss.art.Unfolds;
import com.example.abyss.build.Stair;
import com.example.abyss.build.Work;
import com.example.abyss.entity.Body;
import com.example.abyss.entity.Player;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Loose;
import com.example.abyss.item.Numbers;
import com.example.abyss.life.Effort;
import com.example.abyss.life.Person;
import com.example.abyss.life.RelicsHeld;
import com.example.abyss.life.Senses;
import com.example.abyss.light.Lights;
import com.example.abyss.sound.Noises;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.air.Day;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.island.TownMap;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * What the player does with the artifacts that aren't weapons, and with the small ones: the hook for each button is here, called from {@link Arts}. What goes on in the world
 * then is in {@code art/}; how each of them is used is in {@code docs/game/artifacts.md}.
 */
public final class Handy {

    static final String LIT = "lit";
    /** How far the wind in the bottle has to have come up to be worth letting out, of 100. */
    static final int SOME = 15;
    /** The bottle takes in wind faster than this, in blocks a second, and so much of it in a second for each block a second more. */
    private static final double BREEZE = 2.2;
    private static final double FILLS = 1.1;
    /** What they run or climb at is no wind: only what they fall or glide faster than. */
    private static final double RUSHES = 7;
    /** Seconds a candle lies before it is said again how far it is down. */
    private static final double SAID = 5;
    /** How far a coin flies, and how long it lies before it is missed. */
    private static final float FLICKS = 11;
    private static final double MISSED = 1;
    /** Seconds hands stay warm that held the spoon. */
    static final float WARMED = 60;
    /** How far from a fire one sits by it, how long that takes to make a friend, and how far off one of them answers. */
    private static final double BY_FIRE = 5;
    static final double SITS = 20;
    private static final double ANSWERS = 28;
    private static final float MATCH = 7;

    private final Play play;
    private final Arts arts;
    private double t;

    Handy(Play play, Arts arts) {
        this.play = play;
        this.arts = arts;
    }

    private Item hand() {
        return play.own.hand;
    }

    private boolean holds(Kind k) {
        return hand() != null && hand().kind() == k;
    }

    /** What they hold of a kind, in their own hands or in those that have grown into them; or null. */
    private Item has(Kind k) {
        return holds(k) ? hand() : play.own.held(k);
    }

    private void heard(Sound s, float loud, float pitch) {
        play.heard(s, play.player.x, play.player.y + 1.2, play.player.z, loud, pitch);
    }

    // ------------------------------------------------------------------ the buttons

    /** The left button goes down with this in the hand. Whether that does something else than strike with it. */
    boolean presses(Item i) {
        switch (i.kind()) {
            case UMBRELLA -> {
                if (!play.own.open) {
                    return false; // shut, it is something to strike with
                }
                shuts();
            }
            case SLOW_CANDLE -> lights();
            case BOTTLE_OF_BREATH -> uncorks();
            case ECHO_SHELL -> turns();
            case THICK_AIR -> {
                // It works for as long as the button is down.
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    /** The right button, before it does anything else. Whether that was all. */
    boolean uses(Item i, boolean is, boolean just) {
        switch (i.kind()) {
            case THICK_AIR -> {
                if (is) {
                    raised = t;
                }
                return true;
            }
            case UMBRELLA, SLOW_CANDLE, BOTTLE_OF_BREATH, ECHO_SHELL, FOLDING_STAIR, HOMESICK_COMPASS, WARM_SPOON, DOWNHILL_MARBLE, WET_MATCH, LOYAL_COIN, DRY_SOCK, FRIENDS_WHISTLE -> {
                if (just) {
                    play.player.faceAim(0.6f);
                    click(i);
                }
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    private void click(Item i) {
        switch (i.kind()) {
            case UMBRELLA -> {
                if (play.own.open) {
                    shuts();
                } else {
                    opens();
                }
            }
            case SLOW_CANDLE -> setDown(i);
            case BOTTLE_OF_BREATH -> uncorks();
            case ECHO_SHELL -> {
                if (setDown(leaves(i))) {
                    play.learn(Kind.ECHO_SHELL);
                }
            }
            case FOLDING_STAIR -> heaves();
            case HOMESICK_COMPASS -> settles(i);
            case WARM_SPOON -> {
                play.learn(Kind.WARM_SPOON);
                play.say(play.body.chill.cold > 0.25f ? "Your fingers close round it. They stop hurting." : "It is as warm as if it had just been in the soup.");
            }
            case WET_MATCH -> play.say(burns() ? "It burns in the wet, and doesn't get shorter." : play.own.knows(Kind.WET_MATCH) ? "It is dry, and won't burn." : "You strike it on your boot. Nothing. The head is damp to the touch, though.");
            case DOWNHILL_MARBLE -> rolls(i);
            case LOYAL_COIN -> {
                play.own.hand = null;
                play.throwing(i, FLICKS);
                play.relay();
            }
            case DRY_SOCK -> rubs();
            case FRIENDS_WHISTLE -> whistles();
            default -> {
            }
        }
    }

    /** The key that covers a light. Whether it did something to what they hold. */
    boolean covers() {
        if (holds(Kind.SLOW_CANDLE)) {
            lights();
            return true;
        }
        return false;
    }

    /** What they let go of as it lies there then. */
    Item leaves(Item i) {
        return switch (i.kind()) {
            case ECHO_SHELL -> i.blood().isEmpty() ? i.keeping(Echoes.next(play.own.sounds, "").name()) : i;
            default -> i;
        };
    }

    /** They have something else in their hand. */
    void changes(Item to) {
        if (play.own.open && (to == null || to.kind() != Kind.UMBRELLA) && play.own.held(Kind.UMBRELLA) == null) {
            play.own.open = false;
            play.player.gifts.umbrella = false;
            heard(Sound.MEMBRANE_FILLS, 0.4f, 1.5f);
        }
    }

    /** Sets down what they hold where they look. Whether there was a place for it. */
    private boolean setDown(Item i) {
        double[] at = floor();
        if (at == null) {
            return false;
        }
        play.own.hand = null;
        play.lying.drop(i, at[0], at[1] + 0.02, at[2], (float) Math.toRadians(play.player.yaw + 180), 0, 0, 0, play.air.age());
        play.relay();
        return true;
    }

    private double[] floor() {
        float[] f = arts.ground.me.looks();
        return play.floor(play.player.x, play.player.y + play.player.eyes(), play.player.z, f[0], f[1], f[2]);
    }

    // ------------------------------------------------------------------ how it looks

    /** How what they hold looks in their hand just now. */
    Item seen(Item i) {
        return switch (i.kind()) {
            case UMBRELLA -> play.own.open ? arts.seen(i, 1, "") : i;
            case THICK_AIR -> honey != null ? arts.seen(i, 1, "") : i;
            case WET_MATCH -> burns() ? arts.seen(i, 0, LIT) : i;
            case HOMESICK_COMPASS -> points(i);
            case BOTTLED_NOON -> play.glow.noon.on ? arts.seen(i, 1, "") : i;
            default -> i;
        };
    }

    /** How something looks that other hands of theirs hold; {@code before} is what that was the last time. */
    Item elsewhere(Item i, Item before) {
        boolean up = i != null && (i.kind() == Kind.UMBRELLA && play.own.open && !holds(Kind.UMBRELLA) || i.kind() == Kind.THICK_AIR && honey != null);
        return !up ? i : before != null && before.kind() == i.kind() && before.marks() == 1 ? before : arts.seen(i, 1, "");
    }

    /** How full what they hold a button for is, as {@link Arts#ring}; null for nothing. */
    float[] ring() {
        return null;
    }

    /** What they weigh against a person: under an umbrella the wind has them. */
    double heavy() {
        return play.own.open && !play.player.onGround ? 0.3 : play.own.open ? 0.6 : 1;
    }

    /** How fast their own blows are, of what they are else: thick air is in their own way too. */
    float slowed() {
        return honey == null ? 1 : 0.55f;
    }

    /** Whether they hold something over them that keeps off what comes from above. */
    boolean covered() {
        return play.own.open;
    }

    /** Whether whoever looks at them sees one of their own. */
    boolean disguised() {
        if (t < known) {
            return false;
        }
        Item i = play.own.clothed(Kind.Part.BODY);
        return i != null && i.kind() == Kind.OTHERS_COAT;
    }

    /** Until when whoever they struck knows better than their eyes. */
    private double known = -1;

    /** A blow of theirs has landed on somebody: that isn't what one of their own does. */
    void struck() {
        known = t + 8;
    }

    // ------------------------------------------------------------------ the umbrella

    private void opens() {
        Player p = play.player;
        if (p.submerged > 0.5f || p.rolling()) {
            play.say(p.submerged > 0.5f ? "Not under water." : "");
            return;
        }
        if (!fits()) {
            play.say("There is no room to open it here.");
            return;
        }
        play.own.open = p.gifts.umbrella = true;
        heard(Sound.MEMBRANE_FILLS, 1, 0.9f);
        play.learn(Kind.UMBRELLA);
        arts.art.add(new Motes(0xb9b4a8, 0, p.x, p.y + 2.3, p.z, 12, 0.6, 1.6, 3, 0.6f, 0.02f)); // the dust of who knows how long
    }

    private void shuts() {
        play.own.open = play.player.gifts.umbrella = false;
        heard(Sound.MEMBRANE_FILLS, 0.6f, 1.4f);
    }

    /** Whether there is room over their head for it. */
    private boolean fits() {
        Player p = play.player;
        double y = p.y + p.height;
        return !Body.overlapsSolid(play.world, p.x - 0.35, y + 0.1, p.z - 0.35, p.x + 0.35, y + 0.45, p.z + 0.35);
    }

    /** For how long they have stood on something, with an umbrella in another hand. */
    private float stood;

    private void umbrella() {
        Player p = play.player;
        if (play.own.open && has(Kind.UMBRELLA) == null) {
            play.own.open = false;
        }
        if (!holds(Kind.UMBRELLA) && play.own.held(Kind.UMBRELLA) != null) {
            // Another hand of theirs has it: it is opened when they fall, and folded once they stand.
            stood = p.onGround ? stood + 1 / 60f : 0;
            if (!play.own.open && !p.onGround && p.vy < -6 && p.submerged < 0.3f && !p.flying && !p.noclip && !p.gifts.stone && !play.down() && fits()) {
                opens();
            } else if (play.own.open && stood > 0.8f) {
                shuts();
            }
        }
        if (play.own.open) {
            if (play.down() || p.submerged > 0.5f || p.rolling()) {
                shuts();
            } else if (!fits()) {
                shuts();
                play.say("It catches overhead, and folds.");
            }
        }
        p.gifts.umbrella = play.own.open;
        // Whatever falls on it glances off.
        double[] lid = play.powers.debris().lid;
        lid[0] = p.x;
        lid[1] = p.y + p.height + (p.onGround ? 0.5 : 0.95);
        lid[2] = p.z;
        lid[3] = play.own.open ? CANOPY : 0;
        if (play.own.open) {
            for (Loose l : play.lying.all()) {
                double off = Math.hypot(l.x - p.x, l.z - p.z);
                if (l.vy < -1 && off < CANOPY && l.y < lid[1] + 0.3 && l.y - l.vy * 0.03 > lid[1] - 0.1) {
                    l.vx += (float) ((l.x - p.x) / Math.max(0.1, off) * 2.5);
                    l.vz += (float) ((l.z - p.z) / Math.max(0.1, off) * 2.5);
                    l.vy *= -0.25f;
                    play.heard(Sound.TAKE_CLOTH, l.x, l.y, l.z, 0.8f, 0.7f);
                }
            }
        }
    }

    /** How wide the open umbrella is, from its middle, in blocks. */
    private static final double CANOPY = 0.66;

    /** How far along its way something that comes down meets it, or -1. */
    double lid(double x, double y, double z, double dx, double dy, double dz, double far) {
        double[] lid = play.powers.debris().lid;
        if (lid[3] <= 0 || dy > -0.3) {
            return -1;
        }
        double k = (lid[1] - y) / dy;
        return k >= 0 && k <= far && Math.hypot(x + dx * k - lid[0], z + dz * k - lid[2]) < lid[3] ? k : -1;
    }

    // ------------------------------------------------------------------ the candle

    private float burning;

    /** A candle that lies there and burns. */
    private static final class Lies implements SlowLight.Where {
        Loose l;
        boolean out;

        @Override
        public boolean at(double[] flame) {
            if (out) {
                return false;
            }
            flame[0] = l.x;
            flame[1] = l.y + tall(l.item);
            flame[2] = l.z;
            return true;
        }
    }

    private final List<Lies> lying = new ArrayList<>();
    /** The one that burns in a hand of theirs. */
    private SlowLight held;

    /** How far over its foot a candle's flame is. */
    private static double tall(Item i) {
        return 0.72 - 0.09 * Math.clamp(i.marks() * 6 / Numbers.CANDLE_LASTS, 0, 5);
    }

    /** Lights the candle in their hand, or pinches it out. */
    private void lights() {
        Item i = hand();
        if (i.blood().equals(LIT)) {
            play.becomes(i, i.keeping(""));
            heard(Sound.HISS, 0.25f, 1.7f);
            smokes(arts.ground.me.hand());
        } else if (play.player.submerged > 0.6f) {
            play.say("Not under water.");
        } else {
            play.becomes(i, i.keeping(LIT));
            burning = 0;
            heard(Sound.KINDLE, 0.8f, 1.1f);
            play.learn(Kind.SLOW_CANDLE);
        }
    }

    private void smokes(double[] at) {
        arts.art.add(new Motes(0x9c958c, 0, at[0], at[1] + 0.35, at[2], 9, 0.04, 0.12, -0.8f, 1.3f, 0.02f));
    }

    private boolean lit() {
        Item i = has(Kind.SLOW_CANDLE);
        return i != null && i.blood().equals(LIT) && !play.down();
    }

    private void candles(float dt) {
        for (Item i : play.own.all()) { // nothing burns in a bag
            if (i.kind() == Kind.SLOW_CANDLE && i.blood().equals(LIT) && i != hand() && !play.own.held(i)) {
                play.becomes(i, i.keeping(""));
                heard(Sound.HISS, 0.2f, 1.7f);
            }
        }
        if (lit()) {
            Item i = has(Kind.SLOW_CANDLE);
            burning += dt;
            if (play.player.submerged > (i == hand() ? 0.75f : 0.9f)) {
                play.becomes(i, i.keeping(""));
                heard(Sound.HISS, 0.7f, 1);
            } else if (burning >= 1) {
                burning -= 1;
                Item now = i.keeping(i.marks() + 1);
                if (now.marks() >= Numbers.CANDLE_LASTS) {
                    play.own.lose(i);
                    smokes(arts.ground.me.hand());
                    play.say("The candle has burnt down. There is nothing left of it.");
                    play.relay();
                } else {
                    play.becomes(i, now);
                }
            }
        }
        if (lit() && held == null) {
            held = arts.art.add(new SlowLight(arts.ground, play, flame -> {
                if (!lit()) {
                    return false;
                }
                double[] h = arts.ground.me.hand();
                flame[0] = h[0];
                flame[1] = h[1] + tall(has(Kind.SLOW_CANDLE)) * 0.6;
                flame[2] = h[2];
                return true;
            }));
            arts.art.slows(held, true);
        } else if (!lit() && held != null) {
            arts.art.slows(held, false);
            held = null;
        }
        stand();
    }

    /** Those that were set down burn on. */
    private void stand() {
        List<Loose> all = play.lying.all();
        lying.removeIf(o -> o.out |= all.stream().noneMatch(l -> l == o.l));
        double age = play.air.age();
        for (Loose l : List.copyOf(all)) {
            if (l.item.kind() != Kind.SLOW_CANDLE || !l.item.blood().equals(LIT)) {
                continue;
            }
            int burnt = l.item.marks() + (int) Math.round(age - l.since);
            Lies there = null;
            for (Lies o : lying) {
                there = o.l == l ? o : there;
            }
            boolean wet = play.wet(l.x, l.y + 0.3, l.z);
            if (burnt >= Numbers.CANDLE_LASTS || wet) {
                if (there != null) {
                    there.out = true;
                }
                if (wet) {
                    again(l, l.item.keeping("").keeping(Math.min(burnt, Numbers.CANDLE_LASTS - 1)));
                    play.heard(Sound.HISS, l.x, l.y + 0.3, l.z, 0.7f, 1);
                } else {
                    play.lying.take(l);
                }
                smokes(new double[]{l.x, l.y, l.z});
                continue;
            }
            if (there == null) {
                there = new Lies();
                there.l = l;
                lying.add(there);
                arts.art.slows(arts.art.add(new SlowLight(arts.ground, play, there)), true);
            }
            if (age - l.since > SAID && l.rests()) {
                there.l = again(l, l.item.keeping(burnt));
            }
        }
    }

    /** What lies there is another thing from now on, in the same place. */
    private Loose again(Loose l, Item now) {
        play.lying.take(l);
        return play.lying.drop(now, l.x, l.y, l.z, l.yaw, 0, 0, 0, play.air.age());
    }

    // ------------------------------------------------------------------ thick air

    private Honey honey;
    private double raised = -9;

    private void thickens() {
        boolean up = !play.down() && !play.isOpen() && (holds(Kind.THICK_AIR) && (t - raised < 0.2 || arts.presses()) || play.own.held(Kind.THICK_AIR) != null);
        if (up && honey == null) {
            honey = arts.art.add(new Honey(arts.ground.me));
            arts.art.slows(honey, true);
            heard(Sound.GROWTH_HURRIES, 0.35f, 0.5f);
            play.learn(Kind.THICK_AIR);
        } else if (!up && honey != null) {
            honey.up(false);
            arts.art.slows(honey, false);
            honey = null;
        }
    }

    // ------------------------------------------------------------------ the bottle

    private double filled;
    private final float[] wind = new float[3];
    private final float[] blast = new float[4];

    /** How much wind goes by them, in blocks a second: what blows, and what they rush through. */
    private double wind() {
        Player p = play.player;
        if (p.submerged > 0.5f || p.flying || p.noclip) {
            return 0;
        }
        play.air.wind((float) p.x, (float) p.y + 1, (float) p.z, wind);
        double open = play.body.chill.open();
        double blows = open * Math.sqrt(wind[0] * wind[0] + wind[1] * wind[1] + wind[2] * wind[2]);
        if (play.air.push((float) p.x, (float) p.y + 1, (float) p.z, blast)) {
            blows += blast[3] * Math.sqrt(blast[0] * blast[0] + blast[1] * blast[1] + blast[2] * blast[2]);
        }
        return blows + Math.max(0, Math.sqrt(p.vx * p.vx + p.vy * p.vy + (double) p.vz * p.vz) - RUSHES);
    }

    private void fills(float dt) {
        if (!play.own.ready(Kind.BOTTLE_OF_BREATH) || play.down()) {
            return;
        }
        double more = (wind() - BREEZE) * FILLS;
        if (more <= 0) {
            return;
        }
        filled += Math.min(60, more) * dt;
        if (filled < 1) {
            return;
        }
        int n = (int) filled;
        filled -= n;
        List<Item> all = new ArrayList<>(play.own.working());
        if (hand() != null) {
            all.add(hand());
        }
        for (Item i : all) {
            if (i.kind() == Kind.BOTTLE_OF_BREATH && i.marks() < 100) {
                Item now = i.keeping(Math.min(100, i.marks() + n));
                play.becomes(i, now);
                if (i.marks() / 25 != now.marks() / 25) {
                    heard(Sound.GUST, 0.1f, 1.9f - 0.006f * now.marks());
                }
                if (now.marks() == 100) {
                    play.say("The bottle hums. It holds all the wind it can.");
                }
            }
        }
    }

    private void uncorks() {
        Item i = hand();
        if (i.marks() < SOME) {
            play.say(i.marks() > 0 ? "It sighs, and that is all. It wants more wind." : "There is nothing in it. It wants wind.");
            heard(Sound.GUST, 0.08f, 1.9f);
            return;
        }
        arts.effort.blows(i.marks() / 100f);
        arts.kicks(i.marks() * 0.05f);
        arts.art.add(new Gale(arts.ground, arts.ground.me, i.marks() / 100.0));
        play.becomes(i, i.keeping(0));
        filled = 0;
        play.learn(Kind.BOTTLE_OF_BREATH);
        play.player.faceAim(0.6f);
    }

    // ------------------------------------------------------------------ the shell

    private final Map<Loose, double[]> sounds = new IdentityHashMap<>();
    /** The sounds shells made of late, and when: those aren't heard as anything new. */
    private final Map<Sound, Double> made = new java.util.EnumMap<>(Sound.class);
    /** They have heard something they never had before since they last turned a shell. */
    private boolean fresh;
    private double listened = -1;

    /** What they have heard since the last time: a shell keeps all of it, whether or not they have one yet. */
    private void hears() {
        if (play.prey == null || ticks % 15 != 0) {
            return;
        }
        double now = play.air.age();
        for (Noises.Noise n : play.prey.pit.noises().reaching(play.player.x, play.player.y + 1.5, play.player.z, now)) {
            if (n.at() > listened && Echoes.of(n.sound()) != null && t - made.getOrDefault(n.sound(), -9.0) > 2.5) {
                hears(n.sound());
            }
        }
        listened = now;
    }

    void hears(Sound s) {
        List<String> all = play.own.sounds;
        if (all.isEmpty() || !all.getFirst().equals(s.name())) {
            fresh |= !all.remove(s.name());
            all.addFirst(s.name());
        }
    }

    /** Turns it to the next sound, and it makes that, softly, at their ear. */
    private void turns() {
        Item i = hand();
        Sound s = fresh && !play.own.sounds.getFirst().equals(i.blood()) ? Echoes.named(play.own.sounds.getFirst()) : Echoes.next(play.own.sounds, i.blood());
        fresh = false;
        play.becomes(i, i.keeping(s.name()));
        made.put(s, t);
        heard(s, Math.min(0.3f, 6 / Math.max(1, s.far)), 1);
        heard(Sound.SHUTTER, 0.2f, 0.7f);
        play.say("It sounds like " + Echoes.of(s).name() + ".");
    }

    /** Those that lie there make their sound, over and over. */
    private void shells() {
        List<Loose> all = play.lying.all();
        sounds.keySet().removeIf(l -> all.stream().noneMatch(o -> o == l));
        for (int k = 0; k < all.size(); k++) {
            Loose l = all.get(k);
            Sound s = l.item.kind() == Kind.ECHO_SHELL ? Echoes.named(l.item.blood()) : null;
            if (s == null || Math.abs(l.x - play.player.x) + Math.abs(l.y - play.player.y) + Math.abs(l.z - play.player.z) > 400) {
                continue;
            }
            double[] next = sounds.computeIfAbsent(l, o -> new double[]{t + 0.5, 0});
            if (t < next[0]) {
                continue;
            }
            Echoes.Echo e = Echoes.of(s);
            next[0] = t + e.every() * (0.94 + 0.12 * Math.random());
            next[1]++;
            made.put(s, t);
            play.heard(s, l.x, l.y + 0.15, l.z, 1, 0.97f + 0.06f * (float) Math.random());
            if (play.prey != null) {
                play.prey.pit.echoes(s, l.x, l.y, l.z);
            }
            if (play.town != null) {
                play.town.folk.lured(l, l.x, l.y, l.z, Math.min(45, s.far * 0.95));
            }
            if (Echoes.frightens(s) && next[1] < 4) { // after that they have noticed that nothing comes of it
                play.startles(l.x, l.y, l.z, Math.min(40, s.far * 0.4));
                if (s == Sound.BLAST && play.town != null) {
                    play.town.folk.alarmed(play.town, l.x, l.y, l.z, 24);
                }
            }
            arts.art.add(new Motes(0xf2dcc4, 0.5f, l.x, l.y + 0.2, l.z, 5, 0.08, 0.7, -0.2f, 0.5f, 0.016f));
        }
    }

    // ------------------------------------------------------------------ the stair

    /** Those that are just unfolding, and how many of their steps have been heard. */
    private final Map<Work, Integer> unfolding = new HashMap<>();

    /** Seconds until what they have swung back to throw down leaves their hands; or below 0. */
    private float throwsIt = -1;

    /** They swing it back with both arms, and only then is it thrown. */
    private void heaves() {
        if (throwsIt > 0) {
            return;
        }
        if (Double.isNaN(footing())) {
            play.say("It needs ground to stand on.");
            return;
        }
        throwsIt = Effort.GATHERS;
        arts.effort.begins(Effort.Does.HEAVES);
        heard(Sound.SWISH, 0.4f, 0.6f);
    }

    private void heaved(float dt) {
        if (throwsIt > 0 && (throwsIt -= dt) <= 0) {
            throwsIt = -1;
            if (holds(Kind.FOLDING_STAIR) && !play.down()) {
                unfolds(hand());
            }
        }
    }

    /** How far down a stair that is thrown in a jump still finds the ground, in blocks. */
    private static final double UNDER = 2.6;

    /** The height of the ground they stand on, or have right under them in a jump; or not a number. */
    private double footing() {
        Player p = play.player;
        double down = p.onGround ? 0 : arts.ground.free(p.x, p.y + 0.3, p.z, new float[]{0, -1, 0}, UNDER + 0.3) - 0.3;
        return down < UNDER - 0.01 ? p.y - Math.max(0, down) : Double.NaN;
    }

    private void unfolds(Item i) {
        Player p = play.player;
        double feet = footing();
        if (Double.isNaN(feet)) {
            play.say("It needs ground to stand on.");
            return;
        }
        float[] f = arts.ground.me.looks();
        double ex = p.x;
        double ey = p.y + p.eyes();
        double ez = p.z;
        double far = arts.ground.free(ex, ey, ez, f, 26);
        double[] edge = edge(ex, ey, ez, f, far, feet);
        double[] to;
        if (edge != null) {
            to = edge;
        } else if (far < 26) {
            to = new double[]{ex + f[0] * (far + 0.3), ey + f[1] * far, ez + f[2] * (far + 0.3)};
        } else { // out over nothing, the way they look
            to = new double[]{ex + f[0] * 26, feet + f[1] * 26, ez + f[2] * 26};
        }
        Work w = Stair.towards(play.works, i, p.x, feet, p.z, to[0], to[1], to[2], Math.toRadians(p.aimYaw()), edge != null);
        if (w == null) {
            play.say("There is no room for it to unfold here.");
            return;
        }
        arts.art.add(new Unfolds(arts.ground.me, w));
        play.own.hand = null;
        play.works.add(w);
        Stair.waits(w, Unfolds.FLIES);
        unfolding.put(w, 0);
        play.learn(Kind.FOLDING_STAIR);
        play.relay();
    }

    /** What they look at, or just over, is the edge of something higher that they could stand on: where a stair to it ends, or null. */
    private double[] edge(double x, double y, double z, float[] f, double far, double feet) {
        double[] best = null;
        // What they look at, if there is anything; else the highest there is right under their look.
        for (double s = far < 26 ? far - 0.1 : 1.2; s < Math.min(far + 0.6, 15); s += 0.2) {
            int bx = (int) Math.floor(x + f[0] * s);
            int bz = (int) Math.floor(z + f[2] * s);
            int at = (int) Math.floor(y + f[1] * s);
            for (int by = at + 1; by >= at - 2; by--) {
                if (by + 1 - feet >= 1 && stands(bx, by, bz) && !stands(bx, by + 1, bz) && !stands(bx, by + 2, bz)) {
                    if (best == null || by + 1 > best[1]) {
                        best = new double[]{x + f[0] * s, by + 1, z + f[2] * s};
                    }
                    break;
                }
            }
        }
        return best;
    }

    private boolean stands(int x, int y, int z) {
        return com.example.abyss.world.voxel.VoxelType.isSolid(play.world.getBlock(x, y, z));
    }

    private void steps() {
        unfolding.entrySet().removeIf(e -> {
            Work w = e.getKey();
            int n = Stair.out(w);
            if (n != e.getValue()) {
                double[] at = Stair.at(w, n - 1);
                play.heard(Sound.PLACE_WOOD, at[0], at[1], at[2], 0.9f, 0.9f + 0.025f * n);
                e.setValue(n);
            }
            return play.works.byId(w.id()) != w || !play.works.moves(w);
        });
    }

    /** They pull the last step of one. */
    void folds(Work w) {
        Item i = w.shown;
        if (i == null || !play.room(i)) {
            return;
        }
        int n = Stair.out(w);
        double[][] at = new double[n][];
        double[] first = Stair.at(w, 0);
        double[] last = Stair.at(w, n - 1);
        Player p = play.player;
        boolean near = Math.hypot(first[0] - p.x, first[2] - p.z) + Math.abs(first[1] - p.y) < Math.hypot(last[0] - p.x, last[2] - p.z) + Math.abs(last[1] - p.y);
        for (int k = 0; k < n; k++) {
            at[k] = Stair.at(w, near ? k : n - 1 - k);
        }
        w.shown = null;
        play.works.remove(w);
        unfolding.remove(w);
        arts.art.add(new Folds(arts.ground.me, at, w.yaw));
        play.own.take(i);
        heard(Sound.WOOD_BREAKS, 0.25f, 1.8f);
        heard(Sound.TAKE_WOOD, 1, 0.8f);
        play.relay();
    }

    // ------------------------------------------------------------------ the compass

    private void settles(Item i) {
        double[] at = floor();
        if (at == null) {
            return;
        }
        play.own.hand = null;
        play.lying.drop(i.keeping(String.format(java.util.Locale.ROOT, "%.1f %.1f %.1f", at[0], at[1], at[2])), at[0], at[1] + 0.02, at[2], (float) Math.toRadians(play.player.yaw + 180), 0, 0, 0, play.air.age());
        heard(Sound.HELMET_RING, 0.4f, 1.9f);
        play.say("The needle swings round, and lies still. It will know this place.");
        play.learn(Kind.HOMESICK_COMPASS);
        play.relay();
    }

    /** The compass as it points now. */
    private Item points(Item i) {
        double[] home = home(i);
        if (home == null) {
            return i;
        }
        double dx = home[0] - play.player.x;
        double dz = home[2] - play.player.z;
        if (Math.hypot(dx, dz) < 0.8) {
            return arts.seen(i, 0, i.blood()); // it is here: it turns and turns
        }
        return arts.seen(i, RelicsHeld.POINTS + Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(dz, dx))), 360), i.blood());
    }

    /** The place a compass knows, or null. */
    static double[] home(Item i) {
        String[] p = i.blood().split(" ");
        if (p.length != 3) {
            return null;
        }
        return new double[]{Double.parseDouble(p[0]), Double.parseDouble(p[1]), Double.parseDouble(p[2])};
    }

    // ------------------------------------------------------------------ the small ones

    private float warm;

    /** Whether their hands are warm, however cold the rest of them is. */
    boolean warmHands() {
        return warm > 0;
    }

    private void rolls(Item i) {
        Item one = play.own.part(i, 1);
        if (one == null) {
            return;
        }
        Player p = play.player;
        float[] f = arts.ground.me.looks();
        double flat = Math.max(0.1, Math.hypot(f[0], f[2]));
        double x = p.x + f[0] / flat * 0.5;
        double z = p.z + f[2] / flat * 0.5;
        if (Body.overlapsSolid(play.world, x - 0.07, p.y + 0.25, z - 0.07, x + 0.07, p.y + 0.5, z + 0.07)) {
            x = p.x;
            z = p.z;
        }
        arts.art.add(new Rolling(arts.ground, arts.art, one, x, p.y + 0.4, z, f[0] / flat, f[2] / flat));
        play.learn(Kind.DOWNHILL_MARBLE);
        play.relay();
    }

    /** Coins that are out there: how fast each fell a moment ago, and when it came down. */
    private final Map<Loose, double[]> coins = new IdentityHashMap<>();

    /** A loyal coin is never anywhere else for long. */
    private void coins() {
        List<Loose> all = play.lying.all();
        coins.keySet().removeIf(l -> all.stream().noneMatch(o -> o == l));
        for (Loose l : List.copyOf(all)) {
            if (l.item.kind() != Kind.LOYAL_COIN) {
                continue;
            }
            double[] c = coins.computeIfAbsent(l, o -> new double[]{0, -1, t});
            if (c[1] < 0 && (c[0] < -1 && l.vy > c[0] * 0.5 || l.rests() || play.wet(l.x, l.y, l.z))) {
                c[1] = t;
                play.heard(play.wet(l.x, l.y, l.z) ? Sound.PLOP : Sound.STONE_SKIPS, l.x, l.y, l.z, 1, 1.35f);
            }
            c[0] = l.vy;
            if ((c[1] >= 0 && t - c[1] > MISSED || t - c[2] > 6) && !play.down() && play.own.room(l.item) && play.lying.take(l)) {
                if (hand() == null) {
                    play.own.hand = l.item;
                } else {
                    play.own.take(l.item);
                }
                heard(Sound.COINS, 0.4f, 1.5f);
                play.learn(Kind.LOYAL_COIN);
                play.relay();
                double[] h = arts.ground.me.hand();
                arts.art.add(new Motes(0xf4d26a, 0.8f, l.x, l.y + 0.05, l.z, 5, 0.04, 0.4, -0.6f, 0.5f, 0.016f));
                arts.art.add(new Motes(0xf4d26a, 0.8f, h[0], h[1], h[2], 5, 0.04, 0.4, -0.6f, 0.4f, 0.016f));
            }
        }
    }

    private void rubs() {
        if (play.player.submerged > 0.1f) {
            play.say("Not in the water.");
            return;
        }
        float wet = play.body.chill.wet;
        play.body.chill.wet = 0;
        heard(Sound.TAKE_CLOTH, 1, 0.8f);
        if (wet > 0.05f) {
            Player p = play.player;
            arts.art.add(new Motes(0xa9cfe0, 0.1f, p.x, p.y + 1.1, p.z, 10 + (int) (24 * wet), 0.35, 1.3, 9, 0.7f, 0.024f));
            play.say("Dry, down to the skin. The sock as well.");
            play.learn(Kind.DRY_SOCK);
        } else {
            play.say("There is nothing to dry. It smells of nothing at all.");
        }
    }

    /** Whether the match burns: whenever it is wet. */
    boolean burns() {
        return has(Kind.WET_MATCH) != null && !play.down() && (play.player.submerged > 0.02f || play.body.chill.wet > 0.12f || play.grown.rains());
    }

    private boolean burned;

    private void match() {
        boolean now = burns();
        if (now && !burned) {
            heard(Sound.KINDLE, 0.6f, 1.4f);
            play.learn(Kind.WET_MATCH);
        }
        burned = now;
    }

    // ------------------------------------------------------------------ friends

    /** How long each of those who aren't friends yet has sat by a fire with them. */
    private final Map<String, Double> sat = new HashMap<>();
    /** Who turned round at the whistle just now, and until when. */
    private final Map<Person, Double> turned = new HashMap<>();
    private int ticks;

    private void whistles() {
        Player p = play.player;
        // Nobody else hears it: only their own breath goes through it.
        play.hears.heard(Cue.WHISTLES, p.x, p.y + 1.6, p.z);
        play.learn(Kind.FRIENDS_WHISTLE);
        if (play.own.friends.isEmpty()) {
            play.say("Not a sound. Nobody you ever sat by a fire with is there to hear it.");
            return;
        }
        String from = Layer.forY((int) Math.floor(p.y)).displayName();
        play.own.friends.replaceAll((who, was) -> from);
        called = new double[]{p.x, p.y, p.z, play.air.age()};
        int here = 0;
        if (play.town != null) {
            for (Person o : play.town.folk.around(p.x, p.y, p.z, ANSWERS)) {
                if (play.own.friends.containsKey(o.who()) && !o.dead()) {
                    here++;
                    play.own.friends.put(o.who(), "");
                    play.town.folk.talk(o, play.town, true);
                    play.town.folk.calls(o, "I hear you.");
                    turned.put(o, t + 4);
                }
            }
        }
        play.say(here > 0 ? "" : "Not a sound. But somebody has heard it.");
    }

    /** Where they whistled last, and the world's age then: whoever is a friend and can come knows it. Null if they never did. */
    double[] called;

    /** Whether somebody is a friend of theirs: they have sat by a fire together. */
    boolean friend(Person p) {
        return play.own.friends.containsKey(p.who());
    }

    /** Somebody sits by a fire with them, for so long. */
    void sits(String who, double seconds) {
        if (!play.own.friends.containsKey(who) && sat.merge(who, seconds, Double::sum) >= SITS) {
            sat.remove(who);
            play.own.friends.put(who, "");
        }
    }

    private void friends() {
        if (play.town == null || play.down()) {
            return;
        }
        turned.entrySet().removeIf(e -> {
            if (t < e.getValue()) {
                return false;
            }
            if (play.town.talk == null || play.town.talk.who != e.getKey()) {
                play.town.folk.talk(e.getKey(), play.town, false);
            }
            return true;
        });
        if (ticks % 30 != 0) {
            return;
        }
        Player p = play.player;
        boolean still = Math.hypot(p.vx, p.vz) < 0.6 && fire();
        for (Person o : play.town.folk.around(p.x, p.y, p.z, BY_FIRE)) {
            if (o.dead() || o.asleep()) {
                continue;
            }
            if (still) {
                sits(o.who(), 0.5);
            }
            String from = play.own.friends.get(o.who());
            if (from != null && !from.isEmpty()) {
                play.own.friends.put(o.who(), "");
                play.town.folk.calls(o, "I heard you whistle. From " + from + ", of all places.");
            }
        }
    }

    /** Whether they are by a fire. */
    private boolean fire() {
        Player p = play.player;
        boolean[] any = {play.ruins != null && play.ruins.fire(f -> Math.abs(f.x() - p.x) + Math.abs(f.y() - p.y) + Math.abs(f.z() - p.z) < BY_FIRE ? 1 : 0) > 0
                || play.fires.felt(f -> Math.abs(f[0] - p.x) + Math.abs(f[1] - p.y) + Math.abs(f[2] - p.z) < BY_FIRE ? 1 : 0) > 0};
        if (play.burning() != null) {
            play.burning().around(p.x, p.y + 0.8, p.z, BY_FIRE, (x, y, z, far, strong, by) -> any[0] |= by instanceof TownMap.Flame f && f.what().warms());
        }
        return any[0];
    }

    // ------------------------------------------------------------------ what shines

    /** Says what of all this gives light, but for the candles, which do that themselves. */
    void lights(Lights to, float alpha) {
        if (burns()) {
            double[] h = arts.ground.me.hand();
            shines(to, h[0], h[1] + 0.2, h[2], play.player);
        }
        for (Loose l : play.lying.all()) {
            if (l.item.kind() == Kind.WET_MATCH && play.wet(l.x, l.y + 0.05, l.z)) {
                shines(to, l.x, l.y + 0.25, l.z, l);
            }
        }
    }

    private void shines(Lights to, double x, double y, double z, Object by) {
        float f = 1 + 0.05f * (float) Math.sin(t * 11) + 0.04f * (float) Math.sin(t * 17.3);
        to.moving(x, y, z, 0.85f * f, 0.6f * f, 0.34f * f, MATCH, by);
    }

    /** From how far off what burns in their hand shows. */
    float glare() {
        float far = lit() ? (float) SlowLight.FAR + 2 : burns() ? MATCH : 0;
        return far == 0 || play.down() ? 0 : Senses.shows(far, Day.light(play.air.now()));
    }

    // ------------------------------------------------------------------ time

    void tick(float dt) {
        t += dt;
        heaved(dt);
        umbrella();
        candles(dt);
        thickens();
        fills(dt);
        shells();
        steps();
        coins();
        ticks++;
        hears();
        match();
        friends();
        warm = has(Kind.WARM_SPOON) != null ? Math.min(WARMED, warm + 20 * dt) : Math.max(0, warm - dt);
        if (disguised()) {
            play.learn(Kind.OTHERS_COAT);
        }
    }
}
