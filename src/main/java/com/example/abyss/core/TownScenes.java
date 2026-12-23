package com.example.abyss.core;

import com.example.abyss.core.ViewCapture.View;
import com.example.abyss.entity.Body;
import com.example.abyss.entity.Player;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.life.Folk;
import com.example.abyss.life.Life;
import com.example.abyss.life.Person;
import com.example.abyss.play.Play;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.gen.island.Buildings.Store;
import com.example.abyss.world.gen.island.TownMap.Building;
import com.example.abyss.world.gen.island.TownMap.Fixture;
import com.example.abyss.world.gen.island.TownPlan;
import com.example.abyss.world.power.Powers;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Sets up something that happens between the player and the town for a picture of it (views called meet-something): goes where it is
 * to be, does what a player would do, and lets the town go on until it has come to that. Each begins with a clean slate.
 */
final class TownScenes {

    private static final float TICK = 1 / 60f;

    /** What there is, and when, in seconds of the first day. */
    static List<View> views() {
        List<View> out = new ArrayList<>();
        for (String name : List.of("talk", "shop", "table", "chest", "thief", "hunted", "broken", "mending", "workers", "mended", "feared")) {
            out.add(new View("meet-" + name, 0, 200, 0, 0, 0, ViewCapture.Kind.MEET, 700));
        }
        return out;
    }

    private final World world;
    private final Air air;
    private final Player player;
    private final Play play;
    private final Powers powers;
    private final Life life;
    private Folk folk;
    /** The house that is broken, once it is. */
    private Building broken;

    TownScenes(World world, Air air, Player player, Play play, Powers powers, Life life) {
        this.world = world;
        this.air = air;
        this.player = player;
        this.play = play;
        this.powers = powers;
        this.life = life;
    }

    /** Where to look from while the place loads. */
    View approach(View v) {
        folk = play.folk();
        folk.patient = true;
        if (broken == null) { // the broken house stays as it is from picture to picture
            air.setTime(v.time());
            air.setAge(v.time());
        }
        double[] at = switch (what(v)) {
            case "talk" -> life.whereIs("merchant", 0, folk.time());
            case "shop" -> life.whereIs("smith", 0, folk.time());
            case "thief", "hunted" -> life.whereIs("stallholder", 0, folk.time());
            case "feared" -> life.whereIs("merchant", 0, folk.time());
            case "table" -> middle(table());
            case "chest" -> middle(chest());
            default -> {
                Building b = house();
                yield new double[]{b.x() + b.width() + 6, b.y() + 7, b.z() - 6};
            }
        };
        return new View(v.name(), (float) at[0], (float) at[1], (float) at[2], 0, 0, v.kind(), v.time());
    }

    private static String what(View v) {
        return v.name().substring("meet-".length());
    }

    private static double[] middle(Fixture f) {
        return new double[]{f.x(), f.y0(), f.z(), 0};
    }

    private Fixture table() {
        return folk.map().fixtures.stream().filter(f -> f.what() == Store.TABLE && f.in().kind() == TownPlan.Kind.INN).findFirst().orElseThrow();
    }

    private Fixture chest() {
        return folk.map().fixtures.stream().filter(f -> f.what() == Store.CHEST && f.in().kind() == TownPlan.Kind.HOUSE && Play.holds(AbyssGame.SEED, f) > 2).findFirst().orElseThrow();
    }

    /** Breaks the house, unless a picture before this one did. */
    private void wreck() {
        if (broken != null) {
            return;
        }
        broken = house();
        player.teleport(broken.x() + broken.width() + 6, broken.y() + 7, broken.z() - 6);
        pass(0.3);
        powers.blast(broken.x() + broken.width() - 3, broken.y() + 4, broken.z() + 2, 4);
        pass(14);
    }

    private Building house() {
        return folk.map().all(TownPlan.Kind.HOUSE).getFirst();
    }

    /** Once the place is there: what happens. Returns where to look at it from. */
    View play(View v) {
        play.close();
        play.own.hand = null;
        play.own.health = 100;
        play.clean();
        pass(4.4); // whoever had to do with them goes back
        switch (what(v)) {
            case "talk" -> {
                Person p = by("merchant", 1.9);
                play.interact();
                pass(0.8);
                return eyes(v, p.x(), p.y() + 1.35, p.z());
            }
            case "shop" -> {
                Person p = by("smith", 1.8);
                play.interact();
                play.own.bag.put(Item.coins(60));
                play.choose(0);
                pass(0.8);
                return eyes(v, p.x(), p.y() + 1.35, p.z());
            }
            case "table" -> {
                Fixture f = table();
                stand(f.x(), f.y0(), f.z(), 1.5, 0.8);
                pass(0.6);
                double[] on = play.laid(f.x(), f.z());
                return eyes(v, on[0], on[1], on[2]);
            }
            case "chest" -> {
                Fixture f = chest();
                stand(f.x(), f.y0(), f.z(), 1.6, Math.atan2(f.in().z() + f.in().depth() / 2.0 - f.z(), f.in().x() + f.in().width() / 2.0 - f.x()));
                pass(0.6);
                View w = eyes(v, f.x(), f.y1(), f.z());
                play.interact();
                pass(0.4);
                return new View(w.name(), w.x(), w.y(), w.z(), w.yaw(), -20, w.kind(), w.time());
            }
            case "thief" -> {
                Person p = by("stallholder", 2.2);
                play.rob(p.x(), p.z(), 5);
                for (int i = 0; i < 80 && !play.stopped(); i++) {
                    pass(1);
                }
                pass(0.5);
                Person g = guard();
                return g == null ? v : before(v, g, 2.1);
            }
            case "feared" -> {
                for (Kind k : Kind.values()) {
                    if (k.sort == Kind.Sort.AUGMENT) {
                        play.own.putOn(k, -1e6);
                    }
                }
                play.own.hand = new Item(Kind.SWORD);
                Person p = by("merchant", 3.4);
                folk.crime(play.visitor(), Folk.Crime.HOLD_UP, 0, p.x(), p.y(), p.z(), p);
                pass(2.5);
                Person before = folk.near().stream().filter(q -> q.yields() && q.guard() < 0 && !q.isChild() && Math.hypot(q.x() - player.x, q.z() - player.z) < 14)
                        .max(Comparator.comparingInt(q -> (int) folk.near().stream().filter(o -> o.yields() && Math.hypot(o.x() - q.x(), o.z() - q.z()) < 6).count())).orElse(p);
                return before(v, before, 3.5);
            }
            case "hunted" -> {
                play.own.hand = new Item(Kind.SWORD);
                by("stallholder", 2.4);
                play.wanted();
                Person g = null;
                for (int i = 0; i < 240 && (g == null || Math.hypot(g.x() - player.x, g.z() - player.z) > 4.5); i++) {
                    pass(0.25);
                    g = guard();
                }
                return g == null ? v : before(v, g, 2.8);
            }
            case "broken" -> {
                wreck();
                return eyes(v, broken.x() + 5, broken.y() + 2.5, broken.z() + 4);
            }
            case "mending" -> {
                wreck();
                int all = folk.broken();
                for (int i = 0; i < 900 && folk.broken() > all / 2; i++) {
                    pass(1);
                }
                pass(2);
                return eyes(v, broken.x() + 5, broken.y() + 2.5, broken.z() + 4);
            }
            case "workers" -> {
                wreck();
                Person p = null;
                for (int i = 0; i < 240 && p == null; i++) {
                    pass(0.5);
                    p = folk.near().stream().filter(q -> q.mends() && Math.hypot(q.x() - broken.x() - broken.width() / 2.0, q.z() - broken.z() - broken.depth() / 2.0) < 9).findFirst().orElse(null);
                }
                if (p == null) {
                    return v;
                }
                stand(p.x(), p.y(), p.z(), 4, p.yaw() + 2.2); // over their shoulder
                return eyes(v, p.x(), p.y() + 1.4, p.z());
            }
            case "mended" -> {
                wreck();
                for (int i = 0; i < 1500 && folk.broken() > 0; i++) {
                    pass(1);
                }
                System.out.println("[capture] " + v.name() + ": " + folk.broken() + " blocks still broken");
                return eyes(v, broken.x() + 5, broken.y() + 2.5, broken.z() + 4);
            }
            default -> throw new IllegalArgumentException("No scene called " + v.name());
        }
    }

    private void pass(double seconds) {
        for (int i = 0; i < seconds * 60; i++) {
            air.tick(TICK);
            powers.tick(TICK);
            play.tick(TICK);
        }
    }

    /** The guard nearest to them who is after them. */
    private Person guard() {
        return folk.near().stream().filter(p -> p.guard() >= 0 && p.busy()).min((a, b) -> Double.compare(Math.hypot(a.x() - player.x, a.z() - player.z), Math.hypot(b.x() - player.x, b.z() - player.z))).orElse(null);
    }

    /** Seen from before somebody, wherever they are by now. */
    private View before(View v, Person p, double off) {
        stand(p.x(), p.y(), p.z(), off, p.yaw());
        return eyes(v, p.x(), p.y() + 1.2, p.z());
    }

    /** Goes and stands by somebody, and looks at them. */
    private Person by(String role, double off) {
        Person p = folk.near().stream().filter(q -> q.role().equals(role)).findFirst().orElseThrow(() -> new IllegalStateException("Nobody near is a " + role));
        stand(p.x(), p.y(), p.z(), off, p.yaw());
        pass(0.1);
        aim(p.x(), p.y() + 1.2, p.z());
        return p;
    }

    /** Stands them where there is room, so far from a place and in sight of it. */
    private void stand(double x, double y, double z, double off, double front) {
        for (double d : new double[]{off, off * 0.8, off * 1.3}) {
            for (int k = 0; k < 24; k++) {
                double a = front + (k + 1) / 2 * (k % 2 == 0 ? 1 : -1) * Math.PI / 12; // before them, if there is room
                double px = x + Math.cos(a) * d;
                double pz = z + Math.sin(a) * d;
                for (double up = 1; up >= -1; up -= 0.25) {
                    double py = Math.floor(y * 4) / 4 + up;
                    if (!Body.overlapsSolid(world, px - 0.3, py + 0.02, pz - 0.3, px + 0.3, py + 1.8, pz + 0.3) && Body.overlapsSolid(world, px - 0.3, py - 0.25, pz - 0.3, px + 0.3, py, pz + 0.3) && sees(px, py + Player.EYE_HEIGHT, pz, x, y + 1.2, z)) {
                        player.teleport(px, py + 0.01, pz);
                        return;
                    }
                }
            }
        }
        System.out.printf(Locale.ROOT, "[capture] no room to stand by %.0f %.0f %.0f%n", x, y, z);
        player.teleport(x + off, y, z);
    }

    private boolean sees(double ax, double ay, double az, double bx, double by, double bz) {
        for (double t = 0.05; t < 0.94; t += 0.04) {
            double x = ax + (bx - ax) * t;
            double y = ay + (by - ay) * t;
            double z = az + (bz - az) * t;
            if (Body.overlapsSolid(world, x - 0.05, y - 0.05, z - 0.05, x + 0.05, y + 0.05, z + 0.05)) {
                return false;
            }
        }
        return true;
    }

    private float[] aim(double x, double y, double z) {
        double dx = x - player.x;
        double dy = y - player.y - Player.EYE_HEIGHT;
        double dz = z - player.z;
        double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
        player.yaw = (float) Math.toDegrees(Math.atan2(dz, dx));
        player.pitch = (float) Math.toDegrees(Math.asin(dy / d));
        play.look(player.x, player.y + Player.EYE_HEIGHT, player.z, (float) (dx / d), (float) (dy / d), (float) (dz / d));
        return new float[]{player.yaw, player.pitch};
    }

    /** From where they stand, looking at a place. */
    private View eyes(View v, double x, double y, double z) {
        float[] way = aim(x, y, z);
        return new View(v.name(), (float) player.x, (float) player.y, (float) player.z, way[0], way[1], v.kind(), v.time());
    }
}
