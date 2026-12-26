package com.example.abyss.core;

import com.example.abyss.core.ViewCapture.View;
import com.example.abyss.entity.Body;
import com.example.abyss.entity.Player;
import com.example.abyss.item.Injuries;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.life.Doors;
import com.example.abyss.life.Folk;
import com.example.abyss.life.Life;
import com.example.abyss.life.Person;
import com.example.abyss.play.Play;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.gen.island.Buildings;
import com.example.abyss.world.gen.island.Buildings.Store;
import com.example.abyss.world.gen.island.TownMap;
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
final class TownScenes implements Scenes {

    private static final float TICK = 1 / 60f;

    /** What there is, and when, in seconds of the first day. */
    static List<View> views() {
        List<View> out = new ArrayList<>();
        for (String name : List.of("talk", "shop", "table", "chest", "thief", "hunted", "broken", "mending", "workers", "mended", "feared", "hurt", "limping", "heat", "cracked", "relic", "body", "falling", "waking", "settings", "made", "taking",
                "leader", "eating", "swallows", "store", "smuggler", "wares", "friend",
                "house", "begin", "helmet-reached", "helmet-lifted", "helmet-cleaned", "ledger", "writing", "notices-town", "notices-down", "notices-gear", "notices-arch", "glows", "glow-blue", "fire", "arch", "door", "door-opened", "door-within")) {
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
    private boolean behind;

    TownScenes(World world, Air air, Player player, Play play, Powers powers, Life life) {
        this.world = world;
        this.air = air;
        this.player = player;
        this.play = play;
        this.powers = powers;
        this.life = life;
    }

    @Override
    public boolean behind() {
        return behind;
    }

    @Override
    public View approach(View v) {
        folk = play.folk();
        folk.patient = true;
        behind = switch (what(v)) {
            case "limping", "falling", "made" -> true;
            default -> false;
        };
        if (broken == null) { // the broken house stays as it is from picture to picture
            air.setTime(v.time());
            air.setAge(v.time());
        }
        double[] at = switch (what(v)) {
            case "talk" -> life.whereIs("merchant", 0, folk.time());
            case "shop" -> life.whereIs("smith", 0, folk.time());
            case "thief", "hunted" -> life.whereIs("stallholder", 0, folk.time());
            case "feared" -> life.whereIs("merchant", 0, folk.time());
            case "leader", "eating", "swallows" -> life.whereIs("leader", 0, folk.time());
            case "store" -> life.whereIs("scribe", 0, folk.time());
            case "smuggler", "wares" -> life.whereIs(Folk.SMUGGLER, 0, folk.time());
            case "friend" -> life.whereIs(Folk.CONTACT, 0, folk.time());
            case "table" -> middle(table());
            case "hurt", "limping", "heat", "cracked", "relic", "body", "falling", "waking", "settings", "made", "taking" -> play.relic();
            case "chest" -> middle(chest());
            case "door", "door-opened", "door-within" -> new double[]{door().where().x(), door().where().y(), door().where().z(), 0};
            case "house", "begin", "helmet-reached", "helmet-lifted", "helmet-cleaned", "ledger", "writing", "notices-town", "notices-down", "notices-gear", "notices-arch", "glows", "glow-blue", "fire", "arch" -> folk.map().start();
            default -> {
                Building b = house();
                yield new double[]{b.x() + b.width() + 6, b.y() + 7, b.z() - 6};
            }
        };
        return new View(v.name(), (float) at[0], (float) at[1], (float) at[2], 0, 0, v.kind(), v.time());
    }

    private static String what(View v) {
        return v.place().substring("meet-".length());
    }

    /** The door of somebody's house. */
    private Doors.Door door() {
        return folk.doors.all().stream().filter(d -> d.where().in().equals(house())).findFirst().orElseThrow();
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
    @Override
    public View play(View v) {
        play.close();
        if (play.worldBook.isOpen()) {
            play.worldBook.key(com.badlogic.gdx.Input.Keys.ESCAPE);
        }
        play.own.shed();
        play.own.hand = null;
        play.own.injuries.clear();
        play.alive();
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
            case "leader", "eating", "swallows" -> {
                Person p = folk.near().stream().filter(Person::isLeader).findFirst().orElseThrow();
                double c = Math.cos(p.yaw());
                double s = Math.sin(p.yaw());
                player.teleport(p.x() + c * 2.9 - s * 0.5, p.y() - 1, p.z() + s * 2.9 + c * 0.5);
                pass(0.5);
                aim(p.x(), p.y() + 1.6, p.z());
                play.interact();
                pass(0.8);
                if (!what(v).equals("leader")) {
                    Item relic = new Item(Kind.EMBER_HEART);
                    play.own.bag.put(relic);
                    play.sells(p, relic);
                    pass(what(v).equals("eating") ? 2.1 : 5.2);
                }
                return eyes(v, p.x(), p.y() + 1.7, p.z());
            }
            case "store" -> {
                Person p = by("scribe", 1.8);
                play.interact();
                play.own.bag.put(Item.coins(3000));
                play.choose(1);
                pass(0.8);
                return eyes(v, p.x(), p.y() + 1.35, p.z());
            }
            case "smuggler", "wares", "friend" -> {
                Person p = by(what(v).equals("friend") ? Folk.CONTACT : Folk.SMUGGLER, 2.1);
                play.interact();
                if (what(v).equals("wares")) {
                    play.own.bag.put(new Item(Kind.BREATH_ANCHOR));
                    play.choose(0);
                }
                pass(0.8);
                return eyes(v, p.x(), p.y() + 1.2, p.z());
            }
            case "hurt", "limping", "heat", "cracked", "relic", "body", "falling", "waking", "settings", "made", "taking" -> {
                return harmed(v);
            }
            case "door", "door-opened", "door-within" -> {
                // From the path to it, or from inside.
                Doors.Door door = door();
                TownMap.Door w = door.where();
                double out = what(v).equals("door-within") ? -2.6 : 2.6;
                double x = w.x() + w.alongX() * 0.625;
                double z = w.z() + w.alongZ() * 0.625;
                player.teleport(x + w.outX() * out + w.alongX() * 0.7, w.y() + 0.02, z + w.outZ() * out + w.alongZ() * 0.7);
                pass(0.4);
                aim(x, w.y() + 1.2, z);
                if (what(v).equals("door-opened") != door.open()) {
                    play.interact();
                    pass(0.8);
                }
                return eyes(v, x, w.y() + 1.2, z);
            }
            case "house" -> {
                return inHouse(v, 55, 13, 60, 46, 4);
            }
            case "begin" -> {
                return inHouse(v, Buildings.BUNK[0], Buildings.BUNK[1], Buildings.LEDGER[0], Buildings.LEDGER[1], 5);
            }
            case "helmet-reached", "helmet-lifted", "helmet-cleaned" -> {
                // Whoever fits the helmets takes the next one from the table, some way into what they tell.
                play.opening.built = () -> true;
                play.begins(false, folk.map());
                pass(9);
                play.opening.up();
                Building b = folk.map().headquarters();
                double[] at = b.at(74, 50);
                player.teleport(at[0], b.y() + 0.02, at[1]);
                double[] lies = play.opening.spare(b, 1);
                double[] is = lies;
                for (int i = 0; i < 3600 && Math.abs(is[1] - lies[1]) + Math.hypot(is[0] - lies[0], is[2] - lies[2]) < 0.01; i++) {
                    pass(TICK);
                    is = play.opening.spare(b, 1);
                }
                pass(what(v).equals("helmet-reached") ? 0 : what(v).equals("helmet-lifted") ? 0.3 : 2.5);
                return eyes(v, is[0], b.y() + 1.2, is[2]);
            }
            case "ledger" -> {
                return inHouse(v, 56, 34.5, 55.5, 41, 5);
            }
            case "writing" -> {
                inHouse(v, 56, 34.5, 55.5, 41, 5);
                play.interact();
                pass(0.62);
                return inHouse(v, 56, 34.5, 55.5, 41, 5);
            }
            case "notices-town" -> {
                return inHouse(v, 29, 20.5, 29, 10, 7);
            }
            case "notices-down" -> {
                return inHouse(v, 84, 20.5, 84, 10, 7);
            }
            case "notices-gear" -> {
                return inHouse(v, 94, 28.5, 104, 28.5, 7);
            }
            case "notices-arch" -> {
                return inHouse(v, 78.5, 61, 78.5, 70, 7);
            }
            case "glows" -> {
                return inHouse(v, 19, 19, 8, 20, 5);
            }
            case "glow-blue" -> {
                return inHouse(v, 14.5, 13.5, 9.5, 12, 4);
            }
            case "fire" -> {
                return inHouse(v, 40, 26, 14, 44, 3);
            }
            case "arch" -> {
                return inHouse(v, 55.5, 62, 55.5, 86, 7);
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

    /** From one spot in the delvers' house to another: quarter blocks along its front, back, and up. */
    private View inHouse(View v, double u, double z, double tu, double tz, double tup) {
        Building b = folk.map().headquarters();
        double[] at = b.at(u, z);
        double[] to = b.at(tu, tz);
        player.teleport(at[0], b.y() + 0.02, at[1]);
        pass(0.4);
        return eyes(v, to[0], b.y() + tup / 4, to[1]);
    }

    /** What can happen to their body, before the relic. */
    private View harmed(View v) {
        double[] r = play.relic();
        double fx = Math.cos(r[3]);
        double fz = Math.sin(r[3]);
        player.teleport(r[0] + fx * 3.4, r[1] + 0.02, r[2] + fz * 3.4); // at the foot of its steps
        pass(0.4);
        Injuries own = play.own.injuries;
        switch (what(v)) {
            case "hurt" -> {
                own.harm(Injuries.Part.HEAD, 1);
                own.harm(Injuries.Part.LEFT_ARM, 2);
                own.harm(Injuries.Part.RIGHT_LEG, 2);
                own.bind(Injuries.Part.RIGHT_LEG);
                own.harm(Injuries.Part.LEFT_LEG, 1);
                play.own.bag.put(new Item(Kind.DRESSING));
                play.layOut();
                pass(0.2);
            }
            case "limping" -> {
                own.harm(Injuries.Part.LEFT_ARM, 2);
                own.harm(Injuries.Part.RIGHT_LEG, 2);
                own.bind(Injuries.Part.RIGHT_LEG);
                own.harm(Injuries.Part.BODY, 2);
            }
            case "heat" -> play.feels(0.75f, 0);
            case "cracked" -> own.harm(Injuries.Part.HEAD, 2);
            case "relic" -> {
            }
            case "body", "taking" -> {
                dies();
                pass(4);
                play.wake();
                pass(7);
                double[] b = play.fallen(0);
                stand(b[0], b[1], b[2], 2.6, 0.5);
                pass(0.4);
                View w = eyes(v, b[0], b[1] + 0.2, b[2]);
                if (what(v).equals("taking")) {
                    play.interact();
                    pass(0.4);
                }
                return w;
            }
            case "falling" -> {
                dies();
                pass(0.45);
            }
            case "waking", "settings", "made" -> {
                dies();
                for (int y : new int[]{-300, -1100, -2300, -3100, -4700}) {
                    play.own.been(y);
                }
                play.lies(420, -4650, 1300);
                pass(4.6);
                if (what(v).equals("settings")) {
                    play.worldBook.shows(true, 0, false); // in the dark, and held by nobody
                }
                if (what(v).equals("made")) {
                    play.wake();
                    pass(2.9);
                    return new View(v.name(), (float) player.x, (float) player.y, (float) player.z, (float) Math.toDegrees(r[3]) + 150, -6, v.kind(), v.time());
                }
            }
            default -> throw new IllegalArgumentException(v.name());
        }
        return eyes(v, r[0], r[1] + 1.3, r[2]);
    }

    private void dies() {
        play.own.bag.put(new Item(Kind.LAMP));
        play.own.hand = new Item(Kind.JOINT_PICK);
        play.dies();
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
    Person by(String role, double off) {
        folk = play.folk();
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
