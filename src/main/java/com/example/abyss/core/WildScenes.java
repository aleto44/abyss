package com.example.abyss.core;

import com.example.abyss.core.ViewCapture.View;
import com.example.abyss.entity.Body;
import com.example.abyss.entity.Player;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.life.Footing;
import com.example.abyss.mob.Pit;
import com.example.abyss.play.Play;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.gen.island.IslandShape;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Pictures of what lives on the ledges (views called wild-something): one home of a kind where the seed has one, somebody near it, and time goes on as it
 * does in the game until it does what the picture is of.
 */
final class WildScenes implements Scenes {

    private static final float TICK = 1 / 60f;
    private static final int EDGE = 6;
    private static final int FOREST = 13;

    /** Name, hour. */
    private static final List<String> NAMES = List.of("goats@10", "goats-near@16", "goats-flee@10", "goats-lie@23", "terns@11", "terns-dive@11", "snuffer@22", "snuffer-near@22", "snuffer-gapes@22n",
            "pack@15", "pack-near@15", "pack-up@15", "glims@22n", "glims-near@12", "oxen@10", "oxen-near@15", "ox-warns@15", "ox-charges@15", "cat-hangs@14", "cat-hangs@22", "cat-behind@22", "cat-stalks@22",
            "cat-pounces@22", "moths@22n", "moths-near@22n", "stump@14", "stump-lamp@23n", "stump-gapes@23n", "follower@23n", "follower-near@22", "follower-rears@22", "follower-eats@22", "thorns@15",
            "bone@15", "eyes@23n");

    static List<View> views() {
        List<View> out = new ArrayList<>();
        for (String name : NAMES) {
            out.add(new View("wild-" + name, 0, 0, 0, 0, 0, ViewCapture.Kind.MEET, 700));
        }
        return out;
    }

    private final World world;
    private final Air air;
    private final Player player;
    private final Play play;
    private final Pit pit;
    private final com.example.abyss.sound.Noises noises;
    private Pit.Seen home;
    /** Where the player stands while somebody else looks on: x, y, z, yaw; null if it is seen with their eyes. */
    private double[] feet;

    WildScenes(World world, Air air, Player player, Play play, com.example.abyss.sound.Noises noises) {
        this.noises = noises;
        this.world = world;
        this.air = air;
        this.player = player;
        this.play = play;
        pit = play.pit();
    }

    @Override
    public boolean behind() {
        return feet != null;
    }

    @Override
    public double[] films() {
        return feet;
    }

    private static String what(View v) {
        String s = v.place().substring("wild-".length());
        return s.contains("-") ? s.substring(0, s.indexOf('-')) : s;
    }

    private static String how(View v) {
        String s = v.place();
        return s.indexOf('-', 5) < 0 ? "" : s.substring(s.indexOf('-', 5) + 1);
    }

    private static String kind(String what) {
        return switch (what) {
            case "goats" -> "GOATS";
            case "terns" -> "TERNS";
            case "snuffer" -> "SNUFFER";
            case "pack" -> "PACKWEARER";
            case "glims" -> "GLIMS";
            case "oxen", "ox", "thorns", "bone" -> "OXEN";
            case "moths" -> "MOTHS";
            case "stump" -> "STUMP";
            case "follower", "eyes" -> "FOLLOWER";
            default -> "CAT";
        };
    }

    @Override
    public View approach(View v) {
        play.close();
        play.own.hand = null;
        play.own.injuries.clear();
        pit.empty();
        feet = null;
        home = find(pit, kind(what(v)));
        return new View(v.name(), (float) home.x(), (float) home.y() + 3, (float) home.z(), 0, 0, v.kind(), v.time());
    }

    /** Where some of a kind live on a broad stretch of ledge. */
    static Pit.Seen find(Pit pit, String kind) {
        int level = switch (kind) {
            case "GOATS", "TERNS", "SNUFFER", "PACKWEARER" -> EDGE;
            default -> FOREST;
        };
        IslandShape shape = new IslandShape(AbyssGame.SEED);
        float[] ledge = new float[2];
        Pit.Seen best = null;
        double broad = 0;
        for (double a = 0; a < 2 * Math.PI; a += 0.07) {
            float dx = (float) Math.cos(a);
            float dz = (float) Math.sin(a);
            float p = shape.pitRadius(dx, dz);
            shape.ledge(level, (float) a, dx, dz, p, ledge);
            if (ledge[0] < (kind.equals("GLIMS") ? 1 : 20)) {
                continue;
            }
            double r = IslandShape.wallRadius((int) ledge[1], p) - ledge[0] / 2;
            for (Pit.Seen h : pit.homes(dx * r, ledge[1], dz * r, kind.equals("GLIMS") ? 130 : 70, 25)) {
                if (h.kind().equals(kind) && ledge[0] > broad) {
                    broad = ledge[0];
                    best = h;
                }
            }
        }
        if (best == null) {
            throw new IllegalStateException("Nowhere lives a " + kind);
        }
        return best;
    }

    @Override
    public View play(View v) {
        play.own.shed(); // or what grew into them in a picture before stings whoever comes
        String how = how(v);
        double g = Footing.ground(world, home.x(), home.y(), home.z(), 9, 22);
        double y = Double.isNaN(g) ? home.y() : g;
        player.teleport(home.x(), y + 60, home.z());
        pit.put(home.kind(), home.x(), y, home.z(), home.yaw(), 3);
        pass(2);
        Pit.Seen it = first();
        return switch (what(v)) {
            case "goats" -> switch (how) {
                case "near" -> {
                    until(6, s -> s.does().equals("GRAZE"));
                    yield at(v, first(), 2.6, 1.1);
                }
                case "flee" -> {
                    stand(it.x(), it.y(), it.z(), 6);
                    pass(0.3);
                    pit.hurt(0, 1, player.x > it.x() ? -1 : 1, 0, null);
                    pass(0.9);
                    yield at(v, first(), 4, 1.3);
                }
                default -> {
                    pass(how.equals("lie") ? 20 : 4);
                    yield at(v, first(), 7, 2.4);
                }
            };
            case "terns" -> {
                if (how.equals("dive")) {
                    stand(it.x(), it.y(), it.z(), 5);
                    until(14, s -> s.does().equals("DIVES"));
                    pass(0.35);
                    yield film(v, player.x, player.y + 2, player.z, 6, 0.6);
                }
                yield at(v, it, 5, 1.6);
            }
            case "snuffer" -> {
                play.lit("lamp");
                if (how.equals("near")) {
                    yield at(v, it, 2.6, 0.9);
                }
                stand(it.x(), it.y(), it.z(), 10);
                until(20, s -> how.equals("gapes") ? s.does().equals("GAPES") : s.does().equals("COMES") && away(s) < 6);
                pass(how.equals("gapes") ? 0.9 : 0.2);
                yield how.equals("gapes") ? film(v, first().x(), first().y() + 0.8, first().z(), 3.6, 0.8) : eyes(v, first(), 0.4);
            }
            case "pack" -> {
                if (how.equals("up")) {
                    stand(it.x(), it.y(), it.z(), 2);
                    pit.hurt(0, 2, 0.1, 0, null);
                    pass(1.1);
                    yield at(v, first(), 2.8, 0.9);
                }
                yield how.equals("near") ? at(v, it, 2, 0.8) : at(v, it, 6, 1.6);
            }
            case "glims" -> at(v, shines(), how.equals("near") ? 2 : 7, how.equals("near") ? 0.4 : 1);
            case "oxen" -> at(v, it, how.equals("near") ? 4.5 : 14, how.equals("near") ? 1.6 : 3.5);
            case "ox" -> {
                stand(it.x(), it.y(), it.z(), 5.5);
                until(20, s -> s.does().equals("WARN"));
                if (how.equals("warns")) {
                    pass(0.8);
                    stand(first().x(), first().y(), first().z(), 5);
                    yield eyes(v, first(), 1.4);
                }
                until(6, s -> s.does().equals("CHARGE"));
                pass(0.45);
                yield film(v, first().x(), first().y() + 1.2, first().z(), 7.5, 1.6);
            }
            case "cat" -> cat(v, how);
            case "moths" -> {
                play.lit("lamp");
                stand(it.x(), it.y() - 2, it.z(), 3);
                pass(14);
                yield how.equals("near") ? film(v, player.x, player.y + 1.4, player.z, 2.6, 0.5) : film(v, player.x, player.y + 1.3, player.z, 6, 1);
            }
            case "stump" -> switch (how) {
                case "lamp" -> {
                    play.lit("lamp");
                    stand(it.x(), it.y(), it.z(), 5);
                    pass(1);
                    yield film(v, it.x(), it.y() + 1, it.z(), 8, 1.6);
                }
                case "gapes" -> {
                    stand(it.x(), it.y(), it.z(), 7);
                    for (int i = 0; i < 40 && !first().does().equals("GAPES"); i++) {
                        noises.add(com.example.abyss.sound.Sound.STEP_RUBBLE, player.x, player.y, player.z, 1, air.age());
                        pass(0.3);
                    }
                    pass(0.5);
                    play.lit("torch");
                    pass(1 / 60.0);
                    yield film(v, first().x(), first().y() + 1.2, first().z(), 3.6, 0.8);
                }
                default -> at(v, it, 5, 1.6);
            };
            case "follower" -> {
                play.lit("lamp");
                if (how.equals("eats")) {
                    play.lying.drop(new Item(Kind.MEAT), it.x() + 4, it.y() + 0.5, it.z(), 0, 0, 0, 0, air.age());
                }
                trail(it, 19);
                String want = how.equals("rears") ? "REARS" : how.equals("eats") ? "EATS" : "TRACKS";
                until(45, s -> s.does().equals(want) && (!how.isEmpty() || away(s) < 10));
                pass(how.equals("rears") ? 0.55 : how.equals("eats") ? 3 : 0.1);
                yield how.isEmpty() ? eyes(v, first(), 1) : film(v, first().x(), first().y() + 1, first().z(), 4.5, 1.1);
            }
            case "eyes" -> {
                play.lit("lamp");
                trail(it, 26);
                until(20, s -> away(s) < 19);
                yield eyes(v, first(), 1);
            }
            case "thorns" -> {
                stand(it.x(), it.y(), it.z(), 6);
                pit.thrown(play.lying.drop(new Item(Kind.QUICKTHORN), (player.x + it.x()) / 2, it.y() + 1, (player.z + it.z()) / 2, 0, 0, 0, 0, air.age()), null);
                pass(4);
                yield film(v, (player.x + it.x()) / 2, it.y() + 0.8, (player.z + it.z()) / 2, 5, 1.3);
            }
            case "bone" -> {
                play.lying.drop(new Item(Kind.BONE_OF_CONTENTION), it.x() + 1.5, it.y() + 0.5, it.z() + 1, 0, 0, 0, 0, air.age());
                pass(4);
                yield film(v, it.x() + 1.5, it.y() + 0.8, it.z() + 1, 5.5, 1.4);
            }
            default -> throw new IllegalArgumentException(v.name());
        };
    }

    private View cat(View v, String how) {
        Pit.Seen it = first();
        switch (how) {
            case "hangs" -> {
                return at(v, it, 6, -0.6);
            }
            case "behind" -> { // over somebody who doesn't look up
                double g = Footing.ground(world, it.x(), it.y() - 2, it.z(), 2, 14);
                play.lit("lamp");
                player.teleport(it.x() + 5, g, it.z());
                pass(0.2);
                return film(v, it.x() + 2.5, g + 2, it.z(), 8, 1);
            }
            default -> {
                // Under it, with their back to it.
                play.lit("lamp");
                double g = Footing.ground(world, it.x(), it.y() - 2, it.z(), 2, 14);
                player.teleport(it.x() + 1, g, it.z());
                player.flying = player.noclip = false;
                boolean leaps = how.equals("pounces");
                for (int i = 0; i < 1200 && !(first().does().equals(leaps ? "POUNCE" : "STALK") && away(first()) < 9); i++) {
                    Pit.Seen s = first();
                    player.yaw = (float) Math.toDegrees(Math.atan2(player.z - s.z(), player.x - s.x()));
                    pass(TICK);
                }
                pass(leaps ? 0.25 : 0.5);
                return film(v, first().x(), first().y() + 0.7, first().z(), 4.4, 0.9);
            }
        }
    }

    /** One of them, once they have opened again after whoever came. */
    private Pit.Seen shines() {
        until(45, s -> s.does().equals("SHINES"));
        pass(3);
        return first();
    }

    private Pit.Seen first() {
        return pit.all().getFirst();
    }

    private double away(Pit.Seen s) {
        return Math.hypot(s.x() - player.x, s.z() - player.z);
    }

    /** They walk off from there, so many blocks, and stand. */
    private void trail(Pit.Seen it, double far) {
        stand(it.x(), it.y(), it.z(), 3);
        double a = Math.atan2(player.z - it.z(), player.x - it.x());
        for (double d = 0; d < far; d += 4 * TICK) {
            double nx = player.x + Math.cos(a) * 4 * TICK;
            double nz = player.z + Math.sin(a) * 4 * TICK;
            double g = Footing.ground(world, nx, player.y, nz, 1, 3);
            if (Double.isNaN(g) || Body.overlapsSolid(world, nx - 0.3, g + 0.3, nz - 0.3, nx + 0.3, g + 1.8, nz + 0.3)) {
                a += 0.4;
                continue;
            }
            player.teleport(nx, g, nz);
            player.vx = (float) Math.cos(a) * 4;
            player.vz = (float) Math.sin(a) * 4;
            player.onGround = true;
            pass(TICK);
        }
        player.vx = player.vz = 0;
    }

    private void until(double seconds, Predicate<Pit.Seen> is) {
        for (int i = 0; i < seconds * 60 && !is.test(first()); i++) {
            pass(TICK);
        }
    }

    private void pass(double seconds) {
        for (int i = 0; i < Math.max(1, Math.round(seconds * 60)); i++) {
            air.tick(TICK);
            play.own.injuries.clear();
            play.tick(TICK);
        }
    }

    /** Stands them so far from a place, on the ground, with nothing between. */
    private void stand(double x, double y, double z, double off) {
        for (double d : new double[]{off, off * 0.8, off * 1.2, off * 0.6}) {
            for (int k = 0; k < 24; k++) {
                double a = first().yaw() + (k + 1) / 2 * (k % 2 == 0 ? 1 : -1) * Math.PI / 12; // before it, if there is room
                double px = x + Math.cos(a) * d;
                double pz = z + Math.sin(a) * d;
                double g = Footing.ground(world, px, y, pz, 3, 4);
                if (!Double.isNaN(g) && !Body.overlapsSolid(world, px - 0.3, g + 0.02, pz - 0.3, px + 0.3, g + 1.8, pz + 0.3) && sees(px, g + Player.EYE_HEIGHT, pz, x, y + 1.2, z)) {
                    player.teleport(px, g, pz);
                    player.onGround = true;
                    player.flying = player.noclip = false;
                    turn(x, y + 1, z);
                    return;
                }
            }
        }
        System.out.println("[capture] no room to stand near a " + home.kind());
        player.teleport(x + off, y, z);
    }

    private void turn(double x, double y, double z) {
        double dy = y - player.y - Player.EYE_HEIGHT;
        player.yaw = (float) Math.toDegrees(Math.atan2(z - player.z, x - player.x));
        player.pitch = (float) Math.toDegrees(Math.atan2(dy, Math.hypot(x - player.x, z - player.z)));
    }

    /** With their eyes. */
    private View eyes(View v, Pit.Seen s, double up) {
        feet = null;
        turn(s.x(), s.y() + up, s.z());
        return new View(v.name(), (float) player.x, (float) player.y, (float) player.z, player.yaw, player.pitch, v.kind(), v.time());
    }

    /** One of them alone, from so far off and so high: aside of where it looks. */
    private View at(View v, Pit.Seen s, double off, double up) {
        player.teleport(home.x(), home.y() + 60, home.z());
        return film(v, s.x(), s.y() + 0.7, s.z(), off, up, s.yaw() + 0.8);
    }

    /** From aside, with whoever stands there in the picture. */
    private View film(View v, double x, double y, double z, double off, double up) {
        return film(v, x, y, z, off, up, Math.atan2(player.z - z, player.x - x) + 1.25);
    }

    private View film(View v, double x, double y, double z, double off, double up, double from) {
        feet = new double[]{player.x, player.y, player.z, player.yaw, player.pitch};
        for (double d : new double[]{off, off * 0.75, off * 0.5}) {
            for (int k = 0; k < 24; k++) {
                double a = from + (k + 1) / 2 * (k % 2 == 0 ? 1 : -1) * Math.PI / 12;
                for (double more : new double[]{0, 0.8, -0.5, 1.8}) {
                    double cx = x + Math.cos(a) * d;
                    double cz = z + Math.sin(a) * d;
                    double cy = y + up + more;
                    if (!Body.overlapsSolid(world, cx - 0.4, cy - 0.4, cz - 0.4, cx + 0.4, cy + 0.4, cz + 0.4) && sees(cx, cy, cz, x, y, z)) {
                        return new View(v.name(), (float) cx, (float) (cy - Player.EYE_HEIGHT), (float) cz, (float) Math.toDegrees(Math.atan2(z - cz, x - cx)),
                                (float) Math.toDegrees(Math.atan2(y - cy, d)), v.kind(), v.time());
                    }
                }
            }
        }
        System.out.println("[capture] no room for a camera at " + v.name());
        return new View(v.name(), (float) (x + off), (float) (y + up), (float) z, 180, -10, v.kind(), v.time());
    }

    private boolean sees(double ax, double ay, double az, double bx, double by, double bz) {
        for (double t = 0.05; t < 0.94; t += 0.03) {
            double x = ax + (bx - ax) * t;
            double y = ay + (by - ay) * t;
            double z = az + (bz - az) * t;
            if (Body.overlapsSolid(world, x - 0.05, y - 0.05, z - 0.05, x + 0.05, y + 0.05, z + 0.05)) {
                return false;
            }
        }
        return true;
    }
}
