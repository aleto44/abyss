package com.example.abyss.play;

import com.example.abyss.entity.Player;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Loose;
import com.example.abyss.item.Numbers;
import com.example.abyss.life.Senses;
import com.example.abyss.light.Lights;
import com.example.abyss.world.air.Day;

import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * The light a player has with them, and what they threw ahead: what burns, how long it still does, what is covered, and what puts it out. Which light is good
 * for what is in {@code docs/game/tools.md}. What it all looks like is worked out by {@link Lights}, as for anybody else's.
 */
final class Glow {

    private final Play play;
    /** Whether shutters are down and a hand is before the candle: what they carry then lights only their own feet. */
    boolean covered;
    /** Seconds the torch in their hand still burns. */
    float torch = Numbers.TORCH_BURNS;
    /** Flares that burn, and the world's age at which they are burnt out. */
    final Map<Loose, Double> flares = new IdentityHashMap<>();
    final Charge noon = new Charge(Numbers.NOON_LASTS, Float.POSITIVE_INFINITY);
    boolean dark;
    final Rocksight rocksight;
    private double clock;
    private int ticks;

    Glow(Play play) {
        this.play = play;
        rocksight = new Rocksight(play);
        noon.left = 0; // whoever finds one has to fill it
    }

    /** What was laid about for a picture. */
    private final java.util.List<Loose> shown = new java.util.ArrayList<>();

    void show(String what) {
        shown.forEach(play.lying::take);
        shown.clear();
        flares.clear();
        covered = dark = noon.on = false;
        if (play.own.clothed(Kind.Part.HEAD) != null && play.own.clothed(Kind.Part.HEAD).kind() == Kind.CAP_LAMP) {
            play.own.lose(play.own.clothed(Kind.Part.HEAD));
        }
        if (what.isEmpty()) {
            return;
        }
        play.own.hand = switch (what) {
            case "torch" -> new Item(Kind.TORCH);
            case "candle" -> new Item(Kind.CANDLE);
            case "glowcap" -> new Item(Kind.GLOWCAP);
            case "noon" -> new Item(Kind.BOTTLED_NOON);
            case "shade" -> new Item(Kind.DARK_LANTERN);
            case "lamp", "covered" -> new Item(Kind.LAMP);
            default -> null;
        };
        switch (what) {
            case "covered" -> covered = true;
            case "shade" -> dark = true;
            case "noon" -> {
                noon.left = noon.most * 0.6f;
                noon.on = true;
            }
            case "cap" -> play.own.clothe(new Item(Kind.CAP_LAMP));
            case "flare" -> flares.put(lay(Kind.FLARE, 7, 0), play.air.age() + Numbers.FLARE_BURNS / 2);
            case "laid" -> {
                lay(Kind.TORCH, 4, -2.4);
                lay(Kind.LAMP, 3.2, 0.2);
                lay(Kind.CANDLE, 2.6, 1.7);
                for (int k = 0; k < 4; k++) {
                    lay(Kind.GLOWCAP, 5.5 + k * 2.2, 2.4 + k * 0.9);
                }
            }
            default -> {
            }
        }
    }

    /** Lays something on the ground so far ahead of them and aside. */
    private Loose lay(Kind k, double ahead, double aside) {
        double yaw = Math.toRadians(play.player.yaw);
        double x = play.player.x + Math.cos(yaw) * ahead - Math.sin(yaw) * aside;
        double z = play.player.z + Math.sin(yaw) * ahead + Math.cos(yaw) * aside;
        double y = play.player.y + 2.5;
        while (y > play.player.y - 6 && !com.example.abyss.entity.Body.overlapsSolid(play.world, x - 0.05, y - 0.03, z - 0.05, x + 0.05, y, z + 0.05)) {
            y -= 0.03;
        }
        Loose l = play.lying.drop(new Item(k), x, y, z, (float) (x * 3), 0, 0, 0, play.air.age());
        shown.add(l);
        return l;
    }

    // ------------------------------------------------------------------ what they do with it

    /** Covers what they carry, or uncovers it. */
    void cover() {
        Item hand = play.own.hand;
        if (hand != null && hand.kind() == Kind.TORCH) {
            play.say("There is no covering a torch. Throw it, or put it away.");
            return;
        }
        if (!covered && !any()) {
            play.say("You have no light with you.");
            return;
        }
        covered = !covered;
        cue(Cue.SHUTTER);
        play.say(covered ? "Covered. It lights your own feet, and little else." : "Open.");
    }

    /** Whether they have something in hand, on a hook or on their head that can be covered. */
    private boolean any() {
        Item hand = play.own.hand;
        boolean any = hand != null && shutter(hand.kind()) || play.own.clothed(Kind.Part.HEAD) != null && play.own.clothed(Kind.Part.HEAD).kind() == Kind.CAP_LAMP;
        for (Item i : play.own.working()) {
            any |= shutter(i.kind());
        }
        return any;
    }

    private static boolean shutter(Kind k) {
        return k == Kind.LAMP || k == Kind.ROCKSIGHT_LANTERN || k == Kind.CANDLE || k == Kind.GLOWCAP;
    }

    /** Uses something that gives light, or dark. False if it is none of these. */
    boolean use(Item i, double[] floor) {
        switch (i.kind()) {
            case FLARE -> {
                play.own.use();
                Loose l = play.throwing(i.times(1), 9);
                flares.put(l, play.air.age() + Numbers.FLARE_BURNS);
                play.startles(l.x, l.y, l.z, 34);
                play.hears.heard(Cue.FLARE, l.x, l.y, l.z);
            }
            case GLOWCAP -> {
                play.own.use();
                play.throwing(i.times(1), 8);
            }
            case TORCH, CANDLE -> {
                if (floor == null) {
                    if (i.kind() == Kind.TORCH) {
                        thrown();
                    }
                    return true;
                }
                play.own.use();
                // A torch goes on from where it was; a candle has the whole night.
                play.lying.drop(i.times(1), floor[0], floor[1] + 0.02, floor[2], (float) Math.toRadians(play.player.yaw + 180), 0, 0, 0, burnt());
                torch = Numbers.TORCH_BURNS;
            }
            case BOTTLED_NOON -> {
                if (noon.on) {
                    noon.on = false;
                } else if (noon.set(true)) {
                    play.knows(i.kind());
                    cue(Cue.UNCORKS);
                } else {
                    play.say(play.own.knows(i.kind()) ? "Not enough daylight in it. Hold it in the sun for a while." : "A pale shimmer at the bottom. It warms when the sun falls on it.");
                }
            }
            case DARK_LANTERN -> {
                dark = !dark;
                cue(Cue.DARKENS);
                play.knows(i.kind());
                play.say(dark ? "It is night round you." : "Out.");
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    /** Throws the torch they hold. */
    void thrown() {
        Item i = play.own.hand;
        play.own.use();
        double since = burnt();
        torch = Numbers.TORCH_BURNS;
        play.throwing(i.times(1), 7.5f, since);
    }

    /** When the torch in hand would have been lit, had it been lying there since. */
    /** Takes the brightest light they have open from them, out; or null if they have none. */
    Item lost() {
        Item hand = play.own.hand;
        Item best = hand != null && shines(hand) ? hand : null;
        for (Item i : play.own.working()) {
            if (shines(i) && (best == null || Numbers.lights(i.kind()) > Numbers.lights(best.kind()))) {
                best = i;
            }
        }
        Item head = play.own.clothed(Kind.Part.HEAD);
        if (best == null && head != null && shines(head)) {
            best = head;
        }
        if (best == null) {
            return null;
        }
        if (best.kind() == Kind.TORCH) {
            torch = Numbers.TORCH_BURNS;
        } else if (best.kind() == Kind.BOTTLED_NOON) {
            noon.on = false;
        }
        return play.own.part(best, 1);
    }

    private boolean shines(Item i) {
        return i.kind() == Kind.BOTTLED_NOON ? noon.on : Numbers.lights(i.kind()) > 0;
    }

    /** A blow hits the light they carry: it flies off that way, and burns on where it lies. */
    void struck(double dx, double dz) {
        double burnt = burnt();
        Item i = lost();
        if (i == null) {
            return;
        }
        double d = Math.max(0.1, Math.hypot(dx, dz));
        // Off to the side of whoever hit it, as it was at their hip or in their hand.
        double yaw = Math.atan2(dz, dx) + 0.7;
        play.lying.drop(i, play.player.x + Math.cos(yaw) * 0.4, play.player.y + 0.9, play.player.z + Math.sin(yaw) * 0.4, (float) yaw, (float) Math.cos(yaw) * 3.4f, 2, (float) Math.sin(yaw) * 3.4f,
                i.kind() == Kind.TORCH ? burnt : play.air.age());
        play.heard(com.example.abyss.sound.Sound.ARROW_CLATTERS, play.player.x, play.player.y + 0.9, play.player.z, 0.8f, 0.7f);
        play.say("Your light is struck from you.");
        play.relay();
    }

    double burnt() {
        return play.air.age() - (Numbers.TORCH_BURNS - torch);
    }

    // ------------------------------------------------------------------ time

    void tick(float dt) {
        clock += dt;
        ticks++;
        Player p = play.player;
        Item hand = play.own.hand;
        if (hand != null && hand.kind() == Kind.TORCH) {
            torch -= dt;
            if (p.submerged > 0.62f || torch <= 0) {
                play.say(torch <= 0 ? "The torch has burnt down." : "The torch hisses and goes out.");
                cue(Cue.HISS);
                play.own.use();
                torch = Numbers.TORCH_BURNS;
            }
        }
        if (dark && !has(Kind.DARK_LANTERN)) {
            dark = false;
        }
        if (noon.on && !has(Kind.BOTTLED_NOON)) {
            noon.on = false;
        }
        noon.tick(dt);
        rocksight.tick(dt);
        if (!noon.on && has(Kind.BOTTLED_NOON) && Day.light(play.air.now()) > 0.7f && play.body.sunlit()) {
            boolean full = noon.left >= noon.most;
            noon.left = Math.min(noon.most, noon.left + dt * noon.most / Numbers.NOON_FILLS);
            if (!full && noon.left >= noon.most) {
                play.say("The bottle is full of daylight.");
            }
        }
        double age = play.air.age();
        for (Iterator<Map.Entry<Loose, Double>> it = flares.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Loose, Double> e = it.next();
            if (age > e.getValue()) {
                play.lying.take(e.getKey()); // nothing is left of it but the smell
                it.remove();
            } else if (!play.lying.all().contains(e.getKey())) {
                it.remove();
            }
        }
        if (ticks % 30 == 0) {
            List<Loose> all = play.lying.all();
            for (int i = all.size() - 1; i >= 0; i--) {
                Loose l = all.get(i);
                if (l.item.kind() == Kind.TORCH && (age - l.since > Numbers.TORCH_BURNS || play.wet(l.x, l.y + 0.2, l.z))) {
                    all.remove(i);
                }
            }
        }
    }

    /** Whether it is in their hand or on a hook. */
    boolean has(Kind k) {
        if (play.own.hand != null && play.own.hand.kind() == k) {
            return true;
        }
        for (Item i : play.own.working()) {
            if (i.kind() == k) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ what shines

    /** How far something they carry lights the place now. */
    private float far(Kind k) {
        float far = Numbers.lights(k);
        if (far <= 0 || k == Kind.CANDLE && play.player.submerged > 0.6f || k == Kind.CAP_LAMP && play.player.submerged > 0.95f) {
            return 0;
        }
        return covered && k != Kind.TORCH ? Numbers.COVERED : far;
    }

    /** Says all that a player carries that shines. */
    void lights(Lights to, float alpha) {
        Player player = play.player;
        double yaw = Math.toRadians(player.yaw);
        double c = Math.cos(yaw);
        double s = Math.sin(yaw);
        double x = player.lerpX(alpha);
        double y = player.lerpY(alpha);
        double z = player.lerpZ(alpha);
        if (dark) {
            return; // whatever burns in there, nobody sees it, they least of all
        }
        if (noon.on) {
            float[] n = Numbers.noon();
            float fades = Math.min(1, Math.min(noon.left, (noon.most - noon.left) * 3) + 0.05f);
            to.moving(x - c * 0.2, y + 2.6, z - s * 0.2, n[0] * fades, n[1] * fades, n[2] * fades, Numbers.NOON_FAR, player);
        }
        Item hand = play.own.hand;
        if (hand != null) {
            Kind k = hand.kind();
            shine(to, k, far(k), x + c * 0.42 - s * 0.24, y + (k == Kind.TORCH ? 1.75 : 1.2), z + s * 0.42 + c * 0.24);
        }
        Kind best = null;
        for (Item i : play.own.working()) {
            best = best == null || far(i.kind()) > far(best) ? i.kind() : best;
        }
        if (best != null) {
            shine(to, best, far(best), x + c * 0.28 + s * 0.3, y + 0.95, z + s * 0.28 - c * 0.3);
        }
        Item head = play.own.clothed(Kind.Part.HEAD);
        if (head != null) {
            shine(to, head.kind(), far(head.kind()), x + c * 0.34, y + 1.82, z + s * 0.34);
        }
    }

    /** Whether they carry a light and keep it covered. */
    boolean shaded() {
        return covered && any() && glare() <= 0;
    }

    /** From how far off what they carry shows, in blocks. */
    float glare() {
        if (dark || play.down()) {
            return 0;
        }
        float most = noon.on ? Numbers.NOON_FAR : play.own.hand == null ? 0 : far(play.own.hand.kind());
        for (Item i : play.own.working()) {
            most = Math.max(most, far(i.kind()));
        }
        Item head = play.own.clothed(Kind.Part.HEAD);
        most = Math.max(most, head == null ? 0 : far(head.kind()));
        return most <= Numbers.COVERED ? 0 : Senses.shows(most, Day.light(play.air.now()));
    }

    private void shine(Lights to, Kind k, float far, double x, double y, double z) {
        if (far > 0) {
            float[] rgb = Numbers.shines(k);
            float f = k == Kind.GLOWCAP ? 1 : flickers(k == Kind.TORCH ? 0.13f : 0.045f, 0);
            f *= play.dims();
            to.moving(x, y, z, rgb[0] * f, rgb[1] * f, rgb[2] * f, far, play.player);
        }
    }

    /** A flame is never quite still. */
    private float flickers(float how, int salt) {
        double t = clock * 1.0 + salt * 1.7;
        return 1 + how * (float) (Math.sin(t * 9.1) * 0.5 + Math.sin(t * 14.7 + 1.3) * 0.3 + Math.sin(t * 5.3 + 4) * 0.4);
    }

    /** Says what lies about and shines. */
    void lies(Lights to, Loose l, float alpha) {
        Kind k = l.item.kind();
        double x = l.lerpX(alpha);
        double y = l.lerpY(alpha);
        double z = l.lerpZ(alpha);
        if (k == Kind.FLARE) {
            Double until = flares.get(l);
            if (until != null) {
                double left = until - play.air.age();
                float f = (float) Math.clamp(Math.min(left / 5, (Numbers.FLARE_BURNS - left) * 4), 0.05, 1) * flickers(0.22f, 5);
                float[] rgb = Numbers.shines(k);
                to.moving(x, y + 0.6, z, rgb[0] * f, rgb[1] * f, rgb[2] * f, Numbers.FLARE_FAR, l);
            }
            return;
        }
        float far = Numbers.lights(k);
        if (far <= 0) {
            return;
        }
        float[] rgb = Numbers.shines(k);
        if (k == Kind.TORCH) {
            // The last half minute it sinks.
            float f = flickers(0.13f, l.hashCode() & 63) * (float) Math.clamp((Numbers.TORCH_BURNS - play.air.age() + l.since) / 30, 0.25, 1);
            to.moving(x, y + 0.65, z, rgb[0] * f, rgb[1] * f, rgb[2] * f, far, l);
        } else if (l.rests()) {
            to.still(l, l.x, l.y + 0.35, l.z, rgb[0], rgb[1], rgb[2], far, l);
        } else {
            to.moving(x, y + 0.35, z, rgb[0], rgb[1], rgb[2], far, l);
        }
    }

    void burning(Play.Burns to) {
        Player p = play.player;
        if (play.own.hand != null && play.own.hand.kind() == Kind.TORCH || play.own.held(Kind.TORCH) != null) {
            to.burns(false, 0, p.x, p.y + 1.7, p.z);
        }
        int n = 1;
        for (Loose l : play.lying.all()) {
            boolean flare = burns(l);
            if ((flare || l.item.kind() == Kind.TORCH) && Math.abs(l.x - p.x) + Math.abs(l.y - p.y) + Math.abs(l.z - p.z) < 90 && n < 12) {
                to.burns(flare, n++, l.x, l.y + 0.5, l.z);
            }
        }
    }

    private void cue(Cue c) {
        play.hears.heard(c, play.player.x, play.player.y + 1, play.player.z);
    }

    boolean burns(Loose l) {
        return flares.containsKey(l);
    }

    /** Whether somebody who looks from outside can make them out: not in a dark of their own. */
    boolean hidden() {
        return dark;
    }
}
