package com.example.abyss.core;

import com.example.abyss.core.ClipRecorder.Clip;
import com.example.abyss.core.ClipRecorder.Step;
import com.example.abyss.entity.Player;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.life.Footing;
import com.example.abyss.mob.Pit;
import com.example.abyss.play.Play;
import com.example.abyss.sound.Noises;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import java.util.List;
import java.util.Optional;

/** Clips of what lives on the ledges and of somebody who meets it ({@link ClipRecorder}): how each moves, a hunt, hiding from one, losing one, and a fight. */
final class WildClips {

    static final List<String> NAMES = List.of("wild-goats", "wild-terns", "wild-snuffer", "wild-pack", "wild-ox", "wild-cat", "wild-stump", "wild-follower", "wild-fight");

    private static final List<String> DAY = List.of("goats", "terns", "pack", "ox");

    private WildClips() {
    }

    private static Step run(double seconds) {
        return new Step((float) seconds, 1, 0, false, true, 0);
    }

    private static Step back(double seconds) {
        return new Step((float) seconds, -1, 0, false, false, 0);
    }

    private static Step aside(double seconds) {
        return new Step((float) seconds, 0, 1, false, true, 0);
    }

    static Optional<Clip> of(String name) {
        return switch (name) {
            case "wild-goats" -> at(name, List.of(Step.stand(4), Step.walk(0.5f), Step.stand(1.5f), run(0.8), Step.stand(3)));
            case "wild-terns" -> at(name, List.of(Step.stand(1), Step.walk(1.6f), Step.stand(6), back(4), Step.stand(1)));
            case "wild-snuffer" -> at(name, List.of(Step.stand(13)));
            case "wild-pack" -> at(name, List.of(Step.stand(1), Step.walk(1.05f), Step.stand(11)));
            case "wild-ox" -> at(name, List.of(Step.stand(2), Step.walk(0.9f), Step.stand(2.4f), aside(1.1), Step.stand(6)));
            case "wild-cat" -> at(name, List.of(Step.stand(1), Step.walk(1.6f), Step.stand(3.5f), Step.look(1.2f, 170, 0), Step.stand(3), Step.look(1, 170, 0), Step.stand(5)));
            case "wild-stump" -> at(name, List.of(Step.stand(2), Step.stand(1), Step.walk(0.7f), Step.stand(0.6f), Step.walk(0.4f), Step.stand(9)));
            case "wild-follower" -> at(name, List.of(Step.walk(5.5f), Step.stand(3), Step.look(1.2f, 150, 0), Step.stand(5), run(2.5), Step.walk(3), Step.stand(3)));
            case "wild-fight" -> at(name, List.of(Step.stand(16)));
            default -> Optional.empty();
        };
    }

    /** Where some of a kind live. */
    private static Optional<Clip> at(String name, List<Step> script) {
        Pit.Seen h = WildScenes.find(new Pit(AbyssGame.SEED, new Noises()), kind(name.substring(5)));
        return Optional.of(Clip.at(name, script, (float) h.x(), (float) h.y() + 1.5f, (float) h.z(), 0, -8, 1).fromBehind());
    }

    private static String kind(String what) {
        return switch (what) {
            case "goats" -> "GOATS";
            case "terns" -> "TERNS";
            case "snuffer" -> "SNUFFER";
            case "pack" -> "PACKWEARER";
            case "ox" -> "OXEN";
            case "cat" -> "CAT";
            case "stump" -> "STUMP";
            default -> "FOLLOWER";
        };
    }

    /** How far before them it is. */
    private static int off(String what) {
        return switch (what) {
            case "goats" -> 8;
            case "pack" -> 7;
            case "cat" -> 8;
            case "stump" -> 9;
            case "ox" -> 8;
            case "follower" -> -20;
            case "fight" -> 18;
            default -> 11;
        };
    }

    /** Stands the player where the way before them is levellest, looking along it. */
    private static void begins(Player player, World world, int from, int to) {
        double best = 1e9;
        double[] at = {player.x, player.y, player.z, 0};
        for (int dx = -24; dx <= 24; dx += 3) {
            for (int dz = -24; dz <= 24; dz += 3) {
                double x = player.x + dx;
                double z = player.z + dz;
                double start = Footing.ground(world, x, player.y, z, 5, 8);
                for (int d = 0; d < 360 && !Double.isNaN(start); d += 15) {
                    double a = Math.toRadians(d);
                    double rough = Math.hypot(dx, dz) * 0.02;
                    for (int way = -1; way <= 1; way += 2) {
                        double g = start;
                        for (int s = 1; s <= (way > 0 ? to : -from) && rough < best; s++) {
                            for (int side = -1; side <= 1; side++) {
                                double n = Footing.ground(world, x + Math.cos(a) * s * way - Math.sin(a) * side, g, z + Math.sin(a) * s * way + Math.cos(a) * side, 1, 2);
                                rough += Double.isNaN(n) ? 10 : Math.abs(n - g);
                                g = side == 0 && !Double.isNaN(n) ? n : g;
                            }
                        }
                    }
                    if (rough < best) {
                        best = rough;
                        at = new double[]{x, start, z, d};
                    }
                }
            }
        }
        player.teleport(at[0], at[1] + 0.05, at[2]);
        player.yaw = (float) at[3];
    }

    /** What happens in one besides the script, before frame {@code frame} of it: -1 while the place loads. */
    static void act(Clip clip, int frame, Play play, Player player, Air air, World world) {
        if (!clip.name().startsWith("wild-")) {
            return;
        }
        Pit pit = play.pit();
        String what = clip.name().substring(5);
        air.day.hold(switch (what) {
            case "snuffer", "cat", "follower", "fight" -> 22;
            case "stump" -> 23;
            default -> 14;
        }, what.equals("stump"));
        if (frame < 0) {
            pit.empty();
            play.own.hand = null;
            return;
        }
        if (frame == 1) {
            int off = off(what);
            begins(player, world, Math.min(-3, off), Math.max(off, what.equals("follower") ? 30 : 8));
            double a = Math.toRadians(player.yaw);
            double x = player.x + Math.cos(a) * off;
            double z = player.z + Math.sin(a) * off;
            double g = Footing.ground(world, x, player.y, z, 8, 14);
            pit.put(kind(what), x, Double.isNaN(g) ? player.y : g, z, a + Math.PI / 2, 5);
            if (!what.equals("fight") && !DAY.contains(what)) {
                play.lit("lamp");
            }
            if (what.equals("fight")) {
                play.own.bag.put(new Item(Kind.LAMP));
                play.lit("torch");
                play.own.hooks.clear();
                play.own.hooks.add(new Item(Kind.LAMP));
                play.own.hand = new Item(Kind.JOINT_PICK);
            }
        }
        if (pit.all().isEmpty()) {
            return;
        }
        Pit.Seen it = nearest(pit, player);
        if (what.equals("cat") && frame == 3) { // it has found itself a limb: they are to go by under it
            double best = 1e9;
            for (int d = 0; d < 360; d += 10) {
                double r = Math.toRadians(d);
                double start = Footing.ground(world, it.x() - Math.cos(r) * 6, player.y, it.z() - Math.sin(r) * 6, 5, 5);
                double rough = Double.isNaN(start) ? 1e9 : 0;
                double g = start;
                for (int s = 1; s <= 10 && rough < best; s++) { // three abreast: no trunk to walk into, nor roots
                    double before = g;
                    for (int side = -1; side <= 1; side++) {
                        double n = Footing.ground(world, it.x() + Math.cos(r) * (s - 6) - Math.sin(r) * side, before, it.z() + Math.sin(r) * (s - 6) + Math.cos(r) * side, 1, 2);
                        rough += Double.isNaN(n) ? 10 : Math.abs(n - before);
                        g = side == 0 && !Double.isNaN(n) ? n : g;
                    }
                }
                if (rough < best) {
                    best = rough;
                    player.teleport(it.x() - Math.cos(r) * 6, start + 0.05, it.z() - Math.sin(r) * 6);
                    player.yaw = d;
                }
            }
        }
        double away = Math.hypot(it.x() - player.x, it.z() - player.z);
        switch (what) {
            case "goats", "terns", "snuffer", "pack", "fight" -> track(player, it, 5);
            case "ox" -> track(player, it, 3);
            case "stump" -> {
                track(player, it, 2);
                if (frame == 60 || frame == 175 || frame == 260 || frame == 330) {
                    play.cover();
                }
            }
            case "follower" -> {
                if (frame == 470) {
                    play.lying.drop(new Item(Kind.MEAT), player.x, player.y + 0.6, player.z, 0, 0, 1, 0, air.age());
                }
            }
            default -> {
            }
        }
        if (what.equals("pack") && frame == 110) {
            pit.hurt(0, 1, 0.1, 0, null);
        }
        if (what.equals("fight")) {
            if (away < 3 && frame % 24 == 0) {
                play.strike();
            }
            if (frame == 250) {
                play.own.hand = new Item(Kind.QUICKTHORN);
            }
            if (frame == 290) {
                float yaw = (float) Math.toRadians(player.yaw);
                play.use(true, true, player.x, player.y + Player.EYE_HEIGHT, player.z, (float) Math.cos(yaw), -0.1f, (float) Math.sin(yaw), 1 / 60f);
            }
            if (frame == 330) {
                play.own.hand = new Item(Kind.JOINT_PICK);
            }
        }
    }

    private static Pit.Seen nearest(Pit pit, Player p) {
        return pit.all().stream().min((m, n) -> Double.compare(Math.hypot(m.x() - p.x, m.z() - p.z), Math.hypot(n.x() - p.x, n.z() - p.z))).orElseThrow();
    }

    /** They look at it, as quickly as somebody does. */
    private static void track(Player p, Pit.Seen s, float quick) {
        double want = Math.toDegrees(Math.atan2(s.z() - p.z, s.x() - p.x));
        double turn = Math.IEEEremainder(want - p.yaw, 360);
        p.yaw += (float) Math.clamp(turn, -quick, quick);
        double up = Math.toDegrees(Math.atan2(s.y() + 0.8 - p.y - Player.EYE_HEIGHT, Math.max(1, Math.hypot(s.x() - p.x, s.z() - p.z))));
        p.pitch += (float) Math.clamp(Math.clamp(up, -35, 8) - p.pitch, -quick * 0.5, quick * 0.5);
    }
}
