package com.example.abyss.core;

import com.example.abyss.core.ViewCapture.View;
import com.example.abyss.entity.Body;
import com.example.abyss.entity.Player;
import com.example.abyss.mob.Pit;
import com.example.abyss.play.Play;
import com.example.abyss.sound.Noises;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.throat.ThroatGenerator;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Pictures of what lives below the forest (also called wild-something): where the seed has them, at an hour of the day and a moment of the breath, and time goes on as
 * it does in the game until they do what the picture is of.
 */
final class DeepScenes extends WildScenes {

    /**
     * One picture.
     *
     * @param kind   whose home it is at, or "" for a place
     * @param breath seconds since the last eruption when it begins
     */
    private record Shot(String name, String kind, String hour, int breath) {
    }

    private static final List<Shot> SHOTS = List.of(
            new Shot("limpets", "LIMPETS", "14", 40), new Shot("limpets-near", "LIMPETS", "14", 40), new Shot("limpets-shut", "LIMPETS", "14", 118), new Shot("gliders", "GLIDERS", "14", 200),
            new Shot("kites", "KITES", "11", 106), new Shot("kites-perch", "KITES", "20.4", 60), new Shot("kites-stoop", "KITES", "13", 104),
            new Shot("gliders-fly", "GLIDERS", "14", 100), new Shot("gliders-swoop", "GLIDERS", "14", 100), new Shot("spinner", "NETSPINNER", "14", 60), new Shot("spinner-near", "NETSPINNER", "11", 60),
            new Shot("spinner-feels", "NETSPINNER", "14", 60), new Shot("throat-dusk", "NETSPINNER", "20.8", 40), new Shot("throat-dusk-down", "", "20.6", 40), new Shot("risers-lamp", "", "20.9", 60),
            new Shot("risers-first", "", "20.1", 60), new Shot("risers-forest", "", "21.5", 100), new Shot("sweeps", "", "13", -9), new Shot("sweeps-ledge", "", "13", -9), new Shot("sweeps-throat", "", "13", 72),
            new Shot("sweeps-roost", "", "13", 200),
            new Shot("flock-throat", "", "12", 130), new Shot("flock-throat-up", "", "10", 130), new Shot("flock-land", "", "12", 60), new Shot("flock-land-near", "", "15", 60), new Shot("flock-sea", "", "12", 60),
            new Shot("flock-old", "", "16", 60), new Shot("flock-asleep", "", "20.6", 60), new Shot("flock-asleep-old", "", "20.6", 60),
            new Shot("hoppers", "ISLEHOPPERS", "10", 60), new Shot("hoppers-near", "ISLEHOPPERS", "15", 60), new Shot("hoppers-leap", "ISLEHOPPERS", "10", 60), new Shot("hoppers-asleep", "ISLEHOPPERS", "23", 60),
            new Shot("tumblers", "TUMBLERS", "10", 60), new Shot("tumblers-drift", "TUMBLERS", "10", 60),
            new Shot("knocker-listens", "KNOCKER", "12", 60), new Shot("knocker-strikes", "KNOCKER", "23", 60), new Shot("knocker-stuck", "KNOCKER", "23", 60), new Shot("knocker-wall", "KNOCKER", "12", 60),
            new Shot("listener", "LISTENER", "12", 60), new Shot("listener-aims", "LISTENER", "12", 60), new Shot("listener-strikes", "LISTENER", "12", 60),
            new Shot("heelers", "HEELERS", "12", 60), new Shot("heelers-ring", "HEELERS", "12", 60), new Shot("heelers-near", "HEELERS", "15", 60), new Shot("heelers-night", "HEELERS", "22", 60),
            new Shot("trundler", "TRUNDLERS", "12", 60), new Shot("trundler-shut", "TRUNDLERS", "12", 60), new Shot("trundler-pushed", "TRUNDLERS", "12", 60),
            new Shot("stilt", "STILTWALKER", "12", 60), new Shot("stilt-back", "STILTWALKER", "12", 60), new Shot("stilt-far", "STILTWALKER", "16", 60),
            new Shot("floaters", "FLOATERS", "12", 60), new Shot("floaters-near", "FLOATERS", "19", 60),
            new Shot("seamsnake-out", "SEAMSNAKE", "12", 60), 
            new Shot("falseshelf", "FALSESHELF", "12", 60), new Shot("falseshelf-night", "FALSESHELF", "23", 60), new Shot("falseshelf-pinches", "FALSESHELF", "12", 60),
            new Shot("borers-through", "BORERS", "12", 60),
            new Shot("swingers", "UNDERSWINGERS", "12", 60), new Shot("swingers-near", "UNDERSWINGERS", "12", 60), new Shot("swingers-chain", "UNDERSWINGERS", "23.5", 60),
            new Shot("podfall", "PODFALL", "12", 60), new Shot("podfall-falls", "PODFALL", "12", 60),
            new Shot("undershadow", "UNDERSHADOW", "12", 60), new Shot("undershadow-rises", "UNDERSHADOW", "12", 60), new Shot("undershadow-above", "UNDERSHADOW", "12", 60),
            new Shot("logback", "LOGBACK", "12", 60), new Shot("logback-back", "LOGBACK", "16", 60), new Shot("logback-dives", "LOGBACK", "12", 268),
            new Shot("leafwhale", "LEAFWHALE", "12", 60), new Shot("leafwhale-rises", "LEAFWHALE", "12", 60), new Shot("leafwhale-lamp", "LEAFWHALE", "23", 60),
            new Shot("eels", "EELS", "12", 60), new Shot("eels-hunt", "EELS", "12", 60),
            new Shot("oldone", "OLDONE", "15", 60), new Shot("oldone-back", "OLDONE", "12", 60), new Shot("oldone-night", "OLDONE", "23.5", 60), new Shot("oldone-wake", "OLDONE", "12", 60), new Shot("oldone-swim", "OLDONE", "12", 60), new Shot("oldone-under", "OLDONE", "12", 60), new Shot("oldone-shore", "OLDONE", "15", 60), new Shot("oldone-wood", "OLDONE", "11", 60), new Shot("oldone-logs", "OLDONE", "12", 60),
            new Shot("lilies", "HOLDFASTS", "12", 60), new Shot("lilies-shut", "HOLDFASTS", "12", 292),
            new Shot("climbers", "CLIMBERS", "12", 60), new Shot("climbers-leap", "CLIMBERS", "12", 60), new Shot("climbers-ride", "CLIMBERS", "12", 60),
            new Shot("ventworms", "VENTWORMS", "12", 60), new Shot("ventworms-in", "VENTWORMS", "12", 60), new Shot("ventworms-blow", "VENTWORMS", "12", 60),
            new Shot("crab", "GLASSCRABS", "12", 60), new Shot("crab-folded", "GLASSCRABS", "12", 60),
            new Shot("kettleback", "KETTLEBACK", "12", 60), new Shot("kettleback-drinks", "KETTLEBACK", "12", 60), new Shot("kettleback-whistles", "KETTLEBACK", "12", 60), new Shot("kettleback-blows", "KETTLEBACK", "12", 60));

    static List<View> views() {
        List<View> out = new ArrayList<>();
        for (Shot s : SHOTS) {
            out.add(new View("wild-" + s.name + "@" + s.hour, 0, 0, 0, 0, 0, ViewCapture.Kind.MEET, 700));
        }
        return out;
    }

    static boolean has(String view) {
        return SHOTS.stream().anyMatch(s -> view.equals("wild-" + s.name) || view.startsWith("wild-" + s.name + "@"));
    }

    DeepScenes(World world, Air air, Player player, Play play, Noises noises) {
        super(world, air, player, play, noises);
    }

    private static Shot of(View v) {
        return SHOTS.stream().filter(s -> v.name().equals("wild-" + s.name) || v.name().startsWith("wild-" + s.name + "@")).findFirst().orElseThrow();
    }

    private double[] spot;
    private final com.example.abyss.life.Stage none = new com.example.abyss.life.Stage();

    @Override
    public View approach(View v) {
        Shot s = of(v);
        play.close();
        play.own.hand = null;
        play.own.injuries.clear();
        pit.empty();
        feet = null;
        air.setAge(300 * 40 + s.breath);
        air.setTime((float) (300 * 4 + s.breath)); // the shaft breathes in step with it
        if (!s.kind.isEmpty()) {
            pit.since(air.age());
            home = lives(pit, s.kind);
            spot = new double[]{home.x(), home.y(), home.z()};
        } else {
            spot = switch (s.name) {
                case "risers-forest" -> new double[]{IN_FOREST, -1180, 0};
                case "sweeps" -> along(1, 0.5);
                case "sweeps-ledge" -> ledge(1);
                case "sweeps-throat" -> along(3, 0.62);
                case "sweeps-roost" -> pit.swarms().sits(3, 300 * 40 + 200, 13 * 100);
                default -> s.name.startsWith("flock") ? pit.swarms().nest(flock(s.name), 300 * 40 + s.breath) : new double[]{0, NET.y() + 60, 0};
            };
        }
        return new View(v.name(), (float) spot[0], (float) spot[1] + 3, (float) spot[2], 0, 0, v.kind(), v.time());
    }

    /** Which of the flocks that stay where they are a picture is of. */
    private static int flock(String name) {
        return name.contains("old") ? 20 : name.contains("lands") || name.contains("blown") ? 24 : name.contains("crag") ? 29 : name.contains("splits") ? 35 : name.contains("throat") ? 22 : name.contains("land") ? 26 : 36;
    }

    private static final double IN_FOREST = 150;
    private static final Pit.Seen NET = lives(new Pit(AbyssGame.SEED, new Noises()), "NETSPINNER");

    private static double[] along(int flock, double part) {
        return com.example.abyss.mob.Swarms.way(AbyssGame.SEED, flock, 40, part);
    }

    /** A ledge they come past. */
    private static double[] ledge(int flock) {
        return along(flock, 0.4);
    }

    /** One of them that lives behind a wall with daylight on it. */
    private static final int KNOCKER = 5;
    /** One of them that lives on open ground without ledges. */
    private static final int HEELERS = 68;

    /** Where some of a kind live. */
    static Pit.Seen lives(Pit pit, String kind) {
        for (Layer l : Layer.values()) {
            // Not where it only comes to for the night.
            if (l.getYStart() > -1500 || l == Layer.THE_SOURCE || l == Layer.THE_THROAT && (kind.equals("LISTENER") || kind.equals("FLOATERS"))) {
                continue;
            }
            // Eels by the mussels, not those that only come when the whales have gone.
            List<Pit.Seen> all = pit.homes(0, (l.getYStart() + l.getYEnd()) / 2.0, 0, 9000, 3000).stream().filter(h -> h.kind().equals(kind) && (!kind.equals("EELS") || h.y() < -9800)).toList();
            if (kind.equals("TRUNDLERS") && !all.isEmpty()) { // by a pack that has a way to the edge
                return all.stream().min(java.util.Comparator.comparingDouble(h -> Math.hypot(h.x() + 2930, h.z() - 269))).orElseThrow();
            }
            if (!all.isEmpty()) {
                return all.get(kind.equals("KNOCKER") ? KNOCKER % all.size() : kind.equals("HEELERS") ? HEELERS % all.size() : all.size() / 2);
            }
        }
        throw new IllegalStateException("Nowhere lives a " + kind);
    }

    /** The first of them that is at a net that isn't done yet. */
    private static Pit.Seen spins(Pit pit) {
        com.example.abyss.world.gen.throat.Weave w = new com.example.abyss.world.gen.throat.ThroatGenerator(AbyssGame.SEED).nets().stream().filter(n -> n.kept && n.spun < 1).findFirst().orElseThrow();
        return pit.homes(0, w.rim, 0, 200, 60).stream().filter(h -> h.kind().equals("NETSPINNER") && Math.abs(h.y() - w.rim) < 1).findFirst().orElseThrow();
    }

    private Pit.Seen one(String kind) {
        return pit.all().stream().filter(s -> s.kind().equals(kind)).findFirst().orElseThrow(() -> new IllegalStateException("No " + kind + " came to " + player.x + " " + player.y + " " + player.z + " at " + air.age() + ", home " + spot[0] + " " + spot[1] + " " + spot[2]
                + ", near " + pit.homes(player.x, player.y, player.z, 700, 400).stream().filter(h -> h.kind().equals(kind)).map(h -> h.kind() + " " + (int) h.x() + " " + (int) h.y() + " " + (int) h.z()).toList() + ", there " + pit.all().stream().map(Pit.Seen::kind).toList()));
    }

    private void until(String kind, double seconds, Predicate<Pit.Seen> is) {
        for (int i = 0; i < seconds * 60 && pit.all().stream().noneMatch(s -> s.kind().equals(kind) && is.test(s)); i++) {
            pass(1 / 60.0);
        }
    }

    private Pit.Seen who(String kind, Predicate<Pit.Seen> is) {
        return pit.all().stream().filter(s -> s.kind().equals(kind) && is.test(s)).findFirst().orElseGet(() -> one(kind));
    }

    /** The player hangs there and does nothing. */
    /** On to where the Old One swims into a crowd of logs. */
    private void logs() {
        double age = pit.logs(air.age()) + 60;
        air.setAge(age);
        air.setTime((float) (1200 + age % 300));
        pit.since(age);
        pass(0.1);
        Pit.Seen it = one("OLDONE");
        double a = it.yaw() + 0.9;
        float_(it.x() + Math.cos(a) * 150, it.y() + 80, it.z() + Math.sin(a) * 150);
        pass(1);
    }

    private void float_(double x, double y, double z) {
        player.teleport(x, y, z);
        player.flying = player.noclip = false;
        player.vx = player.vy = player.vz = 0;
    }

    /** Into the water by the Old One, so far ahead of its middle and to its left. */
    private void beside(Pit.Seen it, double ahead, double left) {
        double c = Math.cos(it.yaw());
        double s = Math.sin(it.yaw());
        float_(it.x() + c * ahead + s * left, it.y() + 36 - 1.2, it.z() + s * ahead - c * left);
    }

    @Override
    public View play(View v) {
        Shot s = of(v);
        pit.natural();
        float_(spot[0], spot[1] - 2, spot[2]);
        air.setAge(300 * 40 + s.breath);
        air.setTime((float) (300 * 4 + s.breath)); // the shaft breathes in step with it
        if (!s.kind.isEmpty()) {
            pass(s.kind.equals("LIMPETS") ? 14 : 3);
        }
        double in = Math.atan2(-spot[2], -spot[0]);
        return switch (s.name) {
            case "limpets" -> {
                Pit.Seen it = big("LIMPETS");
                yield film(v, it.x(), it.y(), it.z(), 7, 1, in + 0.5);
            }
            case "limpets-near" -> {
                Pit.Seen it = big("LIMPETS");
                yield film(v, it.x(), it.y(), it.z(), 1.7, 0.5, in + 0.4);
            }
            case "limpets-shut" -> {
                pass(6);
                yield film(v, spot[0], spot[1], spot[2], 6, 1, in + 0.5);
            }
            case "gliders" -> {
                Pit.Seen it = one("GLIDERS");
                play.lit("lamp");
                float_(it.x() + Math.cos(in) * 2.6, it.y() - 1, it.z() + Math.sin(in) * 2.6);
                pass(0.2);
                yield film(v, it.x() + Math.cos(in) * 0.6, it.y(), it.z() + Math.sin(in) * 0.6, 3.4, 0.2, in + 0.1);
            }
            case "kites" -> {
                away();
                until("KITES", 25, g -> g.does().equals("SOARS"));
                pass(8);
                Pit.Seen it = who("KITES", g -> g.does().equals("SOARS"));
                yield film(v, it.x(), it.y(), it.z(), 5.5, 1.8, it.yaw() + 0.6);
            }
            case "kites-perch" -> {
                pass(3);
                Pit.Seen it = one("KITES");
                yield film(v, it.x(), it.y(), it.z(), 4.5, 1, in + 0.6);
            }
            case "kites-stoop" -> {
                away();
                until("KITES", 90, g -> g.does().equals("STOOPS"));
                pass(1.6);
                Pit.Seen it = who("KITES", g -> g.does().equals("STOOPS"));
                yield film(v, it.x(), it.y(), it.z(), 11, 4, it.yaw() + 2.2);
            }
            case "gliders-fly" -> {
                away();
                until("GLIDERS", 25, g -> g.does().equals("SOARS"));
                pass(6);
                Pit.Seen it = who("GLIDERS", g -> g.does().equals("SOARS"));
                yield film(v, it.x(), it.y(), it.z(), 4.5, 0.8, it.yaw() + 0.7);
            }
            case "gliders-swoop" -> {
                away();
                until("GLIDERS", 25, g -> g.does().equals("SOARS"));
                pass(4);
                float_(spot[0], spot[1] - 12, spot[2]);
                for (int i = 0; i < 40 && pit.all().stream().noneMatch(g -> g.does().equals("SWOOPS")); i++) {
                    noises.add(Sound.LAND_HARD, player.x, player.y, player.z, 1, air.age());
                    pass(0.3);
                }
                for (int i = 0; i < 300 && !(near("SWOOPS") < 4); i++) {
                    pass(1 / 60.0);
                }
                Pit.Seen it = who("GLIDERS", g -> g.does().equals("SWOOPS"));
                yield film(v, it.x(), it.y(), it.z(), 5.5, 0.8, in + 0.8);
            }
            case "spinner" -> {
                Pit.Seen it = one("NETSPINNER");
                yield film(v, it.x(), it.y(), it.z(), 14, 6, it.yaw() + 0.7);
            }
            case "spinner-near" -> {
                Pit.Seen it = one("NETSPINNER");
                yield film(v, it.x(), it.y() + 1, it.z(), 7.5, 2.2, it.yaw() + 0.5);
            }
            case "spinner-feels" -> {
                Pit.Seen it = one("NETSPINNER");
                double nx = it.x() * 0.6;
                double nz = it.z() * 0.6;
                double ny = it.y() - 8;
                while (ny < it.y() && !strand(nx, ny, nz)) {
                    ny += 0.25;
                }
                float_(nx, ny + 0.4, nz);
                until("NETSPINNER", 20, g -> g.does().equals("FEELS"));
                pass(0.8);
                it = one("NETSPINNER");
                double side = Math.atan2(it.z() - nz, it.x() - nx) + Math.PI / 2;
                yield new View(v.name(), (float) ((it.x() + nx) / 2 + Math.cos(side) * 9), (float) ny + 5, (float) ((it.z() + nz) / 2 + Math.sin(side) * 9), (float) Math.toDegrees(side) + 180, -22, v.kind(), v.time());
            }
            case "throat-dusk" -> {
                pass(4);
                yield new View(v.name(), (float) (spot[0] * 0.2), (float) spot[1] + 26, (float) (spot[2] * 0.2), (float) Math.toDegrees(Math.atan2(spot[2], spot[0])), -38, v.kind(), v.time());
            }
            case "throat-dusk-down" -> {
                pass(2);
                yield new View(v.name(), 20, (float) spot[1] + 4, 0, 200, -62, v.kind(), v.time());
            }
            case "risers-first", "risers-lamp" -> {
                pass(1);
                if (s.name.equals("risers-lamp")) {
                    play.lit("lamp");
                }
                float_(44, spot[1], 0);
                pass(1);
                yield film(v, 44, spot[1] + 1.2, 0, 15, 4, Math.PI * 0.8);
            }
            case "risers-forest" -> {
                pass(1);
                yield new View(v.name(), (float) spot[0], (float) spot[1], 0, 180, -18, v.kind(), v.time());
            }
            case "sweeps" -> {
                pass(9 + 38);
                yield among(v, 1, 15);
            }
            case "sweeps-throat" -> {
                pass(38);
                double f = -0.6;
                double cx = spot[0] * f;
                double cz = spot[2] * f;
                yield new View(v.name(), (float) cx, (float) spot[1], (float) cz, (float) Math.toDegrees(Math.atan2(spot[2] - cz, spot[0] - cx)), 4, v.kind(), v.time());
            }
            case "sweeps-ledge" -> {
                pass(9 + 32);
                yield new View(v.name(), (float) (spot[0] + Math.cos(in) * 16), (float) spot[1], (float) (spot[2] + Math.sin(in) * 16), (float) Math.toDegrees(in) + 75, -25, v.kind(), v.time());
            }
            case "flock-throat", "flock-throat-up", "flock-land", "flock-sea", "flock-old", "flock-land-near" -> {
                float_(spot[0], spot[1] + 30, spot[2]);
                pass(1);
                int nr = flock(s.name);
                double[] p = pit.swarms().midst(nr, 0.5);
                double[] nest = pit.swarms().nest(nr, air.age());
                boolean near = s.name.endsWith("near");
                double off = nr == 22 ? 0.9 : near ? 45 : 190;
                double a = Math.atan2(nest[2], nest[0]) + 0.5;
                double cx = nr == 22 ? p[0] * -off : p[0] + Math.cos(a) * off;
                double cz = nr == 22 ? p[2] * -off : p[2] + Math.sin(a) * off;
                double cy = s.name.endsWith("up") ? p[1] - 60 : nr == 22 ? p[1] + 8 : near ? p[1] - 12 : nest[1] + (nr == 20 ? 26 : nr == 26 ? nest[3] + 10 : 16);
                double dx = p[0] - cx;
                double dz = p[2] - cz;
                float_(cx, cy, cz);
                yield new View(v.name(), (float) cx, (float) cy, (float) cz, (float) Math.toDegrees(Math.atan2(dz, dx)), (float) Math.toDegrees(Math.atan2(p[1] - cy, Math.hypot(dx, dz))) * 0.8f, v.kind(), v.time());
            }
            case "flock-asleep", "flock-asleep-old" -> {
                boolean old = s.name.endsWith("old");
                float_(spot[0] + 14, spot[1] + (old ? 44 : 6), spot[2] + 6);
                pass(2);
                double[] nest = pit.swarms().nest(flock(s.name), air.age());
                View w = film(v, nest[0], nest[1] + (old ? 9 : 0.5), nest[2], old ? 30 : 13, old ? 12 : 9, 2.2);
                yield w;
            }
            case "sweeps-roost" -> {
                pass(1);
                for (int i = 0; i < 90; i++) { // each frame finds a few more places
                    pit.frame(spot[0], spot[1], spot[2], none, new java.util.ArrayList<>(), 1, 0);
                }
                yield new View(v.name(), (float) (spot[0] + Math.cos(in) * 13), (float) spot[1] + 1, (float) (spot[2] + Math.sin(in) * 13), (float) Math.toDegrees(in) + 180, 0, v.kind(), v.time());
            }
            case "hoppers" -> {
                aside(26, 6);
                pass(4);
                Pit.Seen it = one("ISLEHOPPERS");
                yield film(v, it.x(), it.y() + 1, it.z(), 11, 4, it.yaw() + 0.9);
            }
            case "hoppers-near", "hoppers-asleep" -> {
                aside(28, 6);
                pass(9);
                Pit.Seen it = big("ISLEHOPPERS");
                View w = film(v, it.x(), it.y() + 1.6, it.z(), 4.6, 0.6, it.yaw() + 0.8);
                yield s.name.equals("hoppers-asleep") ? byLamp(w) : w;
            }
            case "hoppers-leap" -> {
                aside(12, 3);
                pass(1);
                noises.add(Sound.LAND_HARD, player.x, player.y, player.z, 1, air.age());
                until("ISLEHOPPERS", 14, h -> h.does().equals("LEAP"));
                pass(0.4);
                Pit.Seen it = who("ISLEHOPPERS", h -> h.does().equals("LEAP"));
                yield film(v, it.x(), it.y() + 1, it.z(), 8, 0.5, it.yaw() + 1.7);
            }
            case "tumblers", "tumblers-drift" -> {
                aside(20, 5);
                pass(3);
                boolean drifts = s.name.equals("tumblers-drift");
                until("TUMBLERS", drifts ? 160 : 2, h -> h.does().equals(drifts ? "DRIFTS" : "GRAZES"));
                pass(drifts ? 5 : 1);
                Pit.Seen it = who("TUMBLERS", h -> h.does().equals(drifts ? "DRIFTS" : "GRAZES"));
                yield film(v, it.x(), it.y() + 0.4, it.z(), 3.6, 0.7, it.yaw() + 0.6);
            }
            case "knocker-listens", "knocker-strikes", "knocker-stuck", "knocker-wall" -> knocker(v, s.name);
            case "listener", "listener-aims", "listener-strikes" -> {
                aside(16, 2);
                pass(2);
                ground(player.x, player.y, player.z);
                if (!s.name.equals("listener")) {
                    for (int i = 0; i < 60; i++) {
                        noises.add(Sound.LAND_HARD, player.x, player.y, player.z, 1, air.age());
                        pass(0.25);
                        if (is("LISTENER", s.name.equals("listener-aims") ? "AIMS" : "STRIKES") && dist("LISTENER") < (s.name.equals("listener-aims") ? 20 : 6)) {
                            break;
                        }
                    }
                }
                Pit.Seen it = one("LISTENER");
                yield byLamp(film(v, it.x(), it.y(), it.z(), 5, 1, it.yaw() + 0.8));
            }
            case "heelers", "heelers-ring", "heelers-near", "heelers-night" -> {
                if (s.name.equals("heelers")) {
                    aside(60, 30);
                    pass(5);
                } else {
                    ground(spot[0], spot[1], spot[2]);
                    if (s.name.equals("heelers-night")) {
                        play.lit("lamp");
                    }
                    pass(s.name.equals("heelers-night") ? 9 : 17);
                }
                if (s.name.equals("heelers-night")) {
                    Pit.Seen it = pit.all().stream().filter(h -> h.kind().equals("HEELERS") && !h.does().equals("ABROAD")).min(java.util.Comparator.comparingDouble(h -> Math.hypot(h.x() - player.x, h.z() - player.z))).orElseThrow();
                    yield byLamp(film(v, it.x(), it.y() + 1.2, it.z(), 4.5, 0.6, Math.atan2(it.z() - player.z, it.x() - player.x) + 0.7));
                }
                Pit.Seen it = one("HEELERS");
                yield switch (s.name) {
                    case "heelers" -> film(v, it.x(), it.y() + 1, it.z(), 7, 1, it.yaw() + 0.8);
                    case "heelers-near" -> film(v, it.x(), it.y() + 1.4, it.z(), 3.4, 0.3, it.yaw() + 0.5);
                    default -> film(v, player.x, player.y + 1, player.z, 13, 5, Math.toRadians(player.yaw) + 2.5);
                };
            }
            case "trundler", "trundler-shut", "trundler-pushed" -> {
                aside(30, 14);
                pass(2);
                if (!s.name.equals("trundler")) {
                    pit.starve("HEELERS");
                    until("TRUNDLERS", 60, h -> h.does().equals("ROLLS"));
                    pass(s.name.equals("trundler-shut") ? 0.8 : 2.2);
                }
                Pit.Seen it = s.name.equals("trundler") ? one("TRUNDLERS") : who("TRUNDLERS", h -> h.does().equals("ROLLS"));
                yield film(v, it.x(), it.y() + 0.7, it.z(), s.name.equals("trundler-pushed") ? 7 : 4, s.name.equals("trundler-pushed") ? 2.6 : 1, it.yaw() + 0.9);
            }
            case "stilt", "stilt-far", "stilt-back" -> {
                aside(30, 60);
                pass(5);
                Pit.Seen it = one("STILTWALKER");
                if (s.name.equals("stilt-back")) {
                    float_(it.x() + Math.cos(it.yaw()) * -6, it.y() + 100.4, it.z() + Math.sin(it.yaw()) * -6);
                    pass(4);
                    it = one("STILTWALKER");
                    yield film(v, player.x, player.y + 1, player.z, 13, 4, it.yaw() + 2.4);
                }
                double far = s.name.equals("stilt") ? 105 : 330;
                yield film(v, it.x(), it.y() + (s.name.equals("stilt") ? 52 : 45), it.z(), far, s.name.equals("stilt") ? -20 : 25, it.yaw() + 1);
            }
            case "floaters", "floaters-near" -> {
                aside(30, 3);
                pass(4);
                Pit.Seen it = big("FLOATERS");
                yield film(v, it.x(), it.y() + 0.3, it.z(), s.name.equals("floaters") ? 11 : 4, -1, it.yaw() + 0.6);
            }
            case "seamsnake-out", "borers-through" -> {
                // Digging, and knocking on wood: they come to that.
                double c = Math.cos(home.yaw());
                double k = Math.sin(home.yaw());
                boolean wood = s.kind.equals("BORERS");
                if (wood) {
                    float_(spot[0] - c * 24, spot[1], spot[2] - k * 24);
                } else {
                    ground(spot[0], spot[1], spot[2]);
                }
                pass(2);
                for (int i = 0; i < 80 && !is(s.kind, "OUT"); i++) {
                    noises.add(wood ? Sound.PLACE_WOOD : Sound.DIG_STONE, player.x, player.y + 1, player.z, 1, air.age());
                    pass(0.5);
                }
                pass(wood ? 1.6 : 0.5);
                Pit.Seen it = who(s.kind, w -> w.does().equals("OUT"));
                yield byLamp(film(v, it.x(), it.y() + 0.3, it.z(), wood ? 5 : 3.4, 1, it.yaw() + 0.7));
            }
            case "falseshelf-pinches" -> {
                aside(5, 1);
                pass(1);
                Pit.Seen it = one("FALSESHELF");
                float_(it.x() + Math.cos(it.yaw()) * 1.1, it.y() + 0.5, it.z() + Math.sin(it.yaw()) * 1.1);
                pass(1.35);
                yield film(v, it.x() + Math.cos(it.yaw()), it.y() + 0.5, it.z() + Math.sin(it.yaw()), 6, 1.4, it.yaw() + 0.7);
            }
            case "podfall-falls" -> {
                aside(8, -6);
                pass(1);
                Pit.Seen it = one("PODFALL");
                float_(it.x(), it.y() - 9, it.z());
                for (int i = 0; i < 200 && !is("PODFALL", "FALLS"); i++) {
                    float_(it.x(), it.y() - 8, it.z());
                    pass(1 / 60.0);
                }
                pass(0.3);
                it = one("PODFALL");
                yield film(v, it.x(), it.y() - 2, it.z(), 8, -1, it.yaw() + 0.7);
            }
            case "undershadow-rises", "undershadow-above" -> {
                float_(spot[0], spot[1] - 2, spot[2]);
                for (int i = 0; i < 1500 && !(is("UNDERSHADOW", "RISES") && one("UNDERSHADOW").y() > player.y - 13); i++) {
                    float_(spot[0], spot[1] - 2, spot[2]);
                    player.vx = 1.5f;
                    pass(1 / 60.0);
                }
                Pit.Seen it = one("UNDERSHADOW");
                yield s.name.equals("undershadow-above") ? new View(v.name(), (float) player.x + 1, (float) player.y, (float) player.z, (float) Math.toDegrees(it.yaw()), -80, v.kind(), v.time())
                        : film(v, it.x(), it.y() + 4, it.z(), 17, 7, it.yaw() + 2);
            }
            case "logback", "logback-dives" -> {
                aside(40, 12);
                pass(s.name.equals("logback") ? 4 : 18);
                Pit.Seen it = one("LOGBACK");
                yield film(v, it.x(), it.y() + 5, it.z(), 19, 5, it.yaw() + 0.8);
            }
            case "logback-back", "oldone-back" -> {
                pass(2);
                Pit.Seen it = one(s.kind);
                boolean old = s.kind.equals("OLDONE");
                float_(it.x(), it.y() + (old ? 52 : 9), it.z());
                pass(5);
                it = one(s.kind);
                yield film(v, player.x, player.y + 1, player.z, old ? 26 : 9, old ? 9 : 3, it.yaw() + 2.3);
            }
            case "leafwhale", "leafwhale-rises" -> {
                aside(40, 14);
                pass(2);
                if (s.name.equals("leafwhale")) {
                    Pit.Seen it = first("LEAFWHALE");
                    yield film(v, it.x(), it.y(), it.z(), 19, 3, it.yaw() + 0.9);
                }
                until("LEAFWHALE", 160, w -> w.slot() == 0 && w.does().equals("GULPS"));
                pass(0.1);
                Pit.Seen it = first("LEAFWHALE");
                yield film(v, it.x(), spot[1] + 3, it.z(), 20, 5, it.yaw() + 0.8);
            }
            case "leafwhale-lamp" -> {
                play.lit("lamp");
                float_(spot[0], spot[1], spot[2]);
                pass(26);
                yield film(v, player.x, player.y + 0.5, player.z, 13, 6, in + 0.8);
            }
            case "eels", "eels-hunt" -> {
                boolean hunts = s.name.equals("eels-hunt");
                float_(spot[0] + Math.cos(in) * (hunts ? 9 : 60), spot[1] + (hunts ? 0 : 30), spot[2] + Math.sin(in) * (hunts ? 9 : 60));
                pass(hunts ? 1.6 : 5);
                Pit.Seen it = big("EELS");
                yield hunts ? film(v, (it.x() + player.x) / 2, (it.y() + player.y) / 2, (it.z() + player.z) / 2, 8, 2, in + 1.4) : film(v, spot[0], spot[1] + 1, spot[2], 9, 3, in + 0.4);
            }
            case "oldone", "oldone-night", "oldone-under" -> {
                boolean under = s.name.equals("oldone-under");
                Pit.Seen it = one("OLDONE");
                double a = it.yaw() + (under ? 0.7 : 1.1);
                double far = under ? 105 : 150;
                float_(it.x() + Math.cos(a) * far, it.y() + (under ? 20 : 80), it.z() + Math.sin(a) * far);
                pass(3);
                it = one("OLDONE");
                yield film(v, it.x() + Math.cos(it.yaw()) * (under ? 40 : 10), it.y() + (under ? 14 : 36), it.z() + Math.sin(it.yaw()) * (under ? 40 : 10), far, under ? 4 : 52, a);
            }
            case "oldone-shore", "oldone-wood" -> {
                pass(1);
                Pit.Seen it = one("OLDONE");
                boolean wood = s.name.endsWith("wood");
                double ahead = wood ? 20 : 30;
                double left = wood ? 5 : 24;
                double x = it.x() + Math.sin(it.yaw()) * left + Math.cos(it.yaw()) * ahead;
                double z = it.z() - Math.cos(it.yaw()) * left + Math.sin(it.yaw()) * ahead;
                float_(x, it.y() + 48, z);
                pass(1);
                yield new View(v.name(), (float) x, (float) it.y() + (wood ? 43.5f : 41), (float) z, (float) Math.toDegrees(it.yaw()) + (wood ? 165 : 205), wood ? 4 : -4, v.kind(), v.time());
            }
            case "oldone-wake", "oldone-swim" -> {
                boolean wake = s.name.equals("oldone-wake");
                Pit.Seen it = one("OLDONE");
                beside(it, wake ? -150 : -10, wake ? 0 : 37);
                pass(6);
                it = one("OLDONE");
                yield wake ? film(v, it.x() - Math.cos(it.yaw()) * 130, it.y() + 36, it.z() - Math.sin(it.yaw()) * 130, 90, 75, it.yaw() + 2.4)
                        : film(v, player.x, player.y + 1, player.z, 15, 7, it.yaw() - 2.2);
            }
            case "oldone-logs" -> {
                logs();
                Pit.Seen it = one("OLDONE");
                yield film(v, it.x() + Math.cos(it.yaw()) * 70, it.y() + 36, it.z() + Math.sin(it.yaw()) * 70, 120, 95, it.yaw() + 0.9);
            }
            case "lilies", "lilies-shut" -> {
                aside(16, 2);
                pass(4);
                Pit.Seen it = one("HOLDFASTS");
                yield film(v, it.x(), it.y() + 0.5, it.z(), 6.5, 1, in + 0.7);
            }
            case "climbers", "climbers-leap" -> {
                boolean leaps = s.name.equals("climbers-leap");
                aside(24, 0);
                pass(1);
                for (int i = 0; i < 70 * 60 && leaps && !is("CLIMBERS", "LEAPS"); i++) {
                    pass(1 / 60.0);
                    Pit.Seen o = one("CLIMBERS");
                    float_(o.x() * 0.3, o.y(), o.z() * 0.3);
                }
                pass(leaps ? 1.3 : 1);
                Pit.Seen it = leaps ? who("CLIMBERS", c -> c.does().equals("LEAPS")) : first("CLIMBERS");
                yield film(v, it.x(), it.y(), it.z(), leaps ? 8 : 6, 1, Math.atan2(-it.z(), -it.x()) + 0.6);
            }
            case "climbers-ride" -> {
                aside(24, 0);
                pass(1);
                until("CLIMBERS", 60, c -> c.slot() == 0 && c.does().equals("CLIMBS"));
                Pit.Seen it = first("CLIMBERS");
                double r = Math.hypot(it.x(), it.z());
                float_(it.x() - it.x() / r * 0.85, it.y() - 0.8, it.z() - it.z() / r * 0.85);
                double was = player.y;
                com.example.abyss.entity.PlayerInput none = new com.example.abyss.entity.PlayerInput();
                for (int i = 0; i < 6 * 60; i++) {
                    pass(1 / 60.0);
                    player.tick(world, none, 1 / 60f);
                }
                it = first("CLIMBERS");
                System.out.println("[capture] rides from " + was + " to " + player.y + ", the climber is at " + it.y());
                yield film(v, player.x, player.y + 1, player.z, 5.5, 0.8, Math.atan2(-it.z(), -it.x()) + 0.9);
            }
            case "ventworms", "ventworms-in", "ventworms-blow" -> {
                aside(12, 3);
                String does = s.name.equals("ventworms") ? "OUT" : s.name.equals("ventworms-in") ? "IN" : "BLOWS";
                pass(1);
                until("VENTWORMS", 90, w -> w.does().equals(does));
                pass(does.equals("OUT") ? 6 : does.equals("IN") ? 1 : 1.6);
                Pit.Seen it = who("VENTWORMS", w -> w.does().equals(does));
                yield byLamp(film(v, it.x(), it.y() + 1, it.z(), does.equals("BLOWS") ? 13 : 7.5, 3, in + 0.6));
            }
            case "crab", "crab-folded" -> {
                aside(s.name.equals("crab") ? 13 : 3.4, 2);
                pass(s.name.equals("crab") ? 6 : 2.4);
                Pit.Seen it = one("GLASSCRABS");
                yield byLamp(film(v, it.x(), it.y() + 0.4, it.z(), s.name.equals("crab") ? 4.2 : 3, 0.9, it.yaw() + 0.7), it, 2.8);
            }
            case "kettleback", "kettleback-drinks", "kettleback-whistles", "kettleback-blows" -> {
                aside(46, 4);
                pass(3);
                if (s.name.equals("kettleback-drinks")) {
                    until("KETTLEBACK", 90, k -> k.does().equals("DRINKS"));
                    pass(4);
                } else if (!s.name.equals("kettleback")) {
                    until("KETTLEBACK", 240, k -> k.does().equals("WHISTLES"));
                    pass(s.name.equals("kettleback-blows") ? 8.6 : 5);
                }
                Pit.Seen it = one("KETTLEBACK");
                yield byLamp(film(v, it.x(), it.y() + 7, it.z(), s.name.equals("kettleback-blows") ? 44 : 30, 4, it.yaw() + 0.7), it, 16);
            }
            default -> {
                if (s.kind.isEmpty()) {
                    throw new IllegalArgumentException(v.name());
                }
                boolean near = s.name.endsWith("-near");
                aside(s.kind.equals("BORERS") ? 22 : 14, 3);
                pass(s.name.equals("swingers-chain") ? 70 : 6);
                Pit.Seen it = big(s.kind);
                double far = switch (s.kind) {
                    case "UNDERSHADOW" -> 32;
                    case "PODFALL", "SEAMSNAKE" -> 6;
                    case "FALSESHELF" -> 9;
                    default -> 5;
                };
                yield film(v, it.x(), it.y() + (s.name.equals("swingers-chain") ? -3 : 0.4), it.z(), near ? 2.4 : s.name.equals("swingers-chain") ? 9 : far, s.kind.equals("PODFALL") ? -2 : s.kind.equals("UNDERSHADOW") ? 11 : 0.8, it.yaw() + 0.6);
            }
        };
    }

    /** Where it is dark, whoever takes the picture has a lamp with them. Nothing down there has noticed it yet. */
    private View byLamp(View v) {
        play.lit("lamp");
        for (double[] at : new double[][]{{Math.PI, 1.3, 0}, {Math.PI / 2, 1.5, 0}, {-Math.PI / 2, 1.5, 0}, {Math.PI, 1, 1.6}, {Math.PI, 0.8, -1.9}}) {
            double a = Math.toRadians(v.yaw()) + at[0];
            if (stands(v, v.x() + Math.cos(a) * at[1], v.y() + at[2], v.z() + Math.sin(a) * at[1], v.yaw())) {
                return v;
            }
        }
        System.out.println("[capture] no room for the lamp at " + v.name());
        return v;
    }

    /** The lamp nearer to what it is about than the camera, and to one side of it. */
    private View byLamp(View v, Pit.Seen it, double off) {
        play.lit("lamp");
        double to = Math.atan2(v.z() - it.z(), v.x() - it.x());
        for (double d = off; d < off + 4; d += 0.6) {
            for (double side : new double[]{0.85, -0.85, 1.2, -1.2, 0.6, -0.6, 1.7, -1.7}) {
                for (double up : new double[]{0, 1, 2, -1, 3}) {
                    double x = it.x() + Math.cos(to + side) * d;
                    double z = it.z() + Math.sin(to + side) * d;
                    if (sees(x, it.y() + up + 1.4, z, it.x(), it.y() + 1, it.z()) && stands(v, x, it.y() + up, z, (float) Math.toDegrees(to + side + Math.PI))) {
                        return v;
                    }
                }
            }
        }
        return byLamp(v);
    }

    private boolean stands(View v, double x, double y, double z, float yaw) {
        if (Body.overlapsSolid(world, x - 0.35, y + 0.2, z - 0.35, x + 0.35, y + 1.8, z + 0.35)) {
            return false;
        }
        feet = new double[]{x, y, z, yaw, v.pitch()};
        return true;
    }

    /** Beside a flock on its way, looking the way it goes. */
    private View among(View v, int flock, double off) {
        for (int i = 0; i < 200; i++) {
            double[] p = pit.swarms().midst(flock, 0.5);
            if (p != null) {
                double r = Math.max(1, Math.hypot(p[0], p[2]));
                double l = Math.max(0.1, Math.sqrt(p[3] * p[3] + p[4] * p[4] + p[5] * p[5]));
                double cx = p[0] - p[0] / r * off - p[3] / l * off;
                double cy = p[1] - p[4] / l * off;
                double cz = p[2] - p[2] / r * off - p[5] / l * off;
                double dx = p[0] + p[3] / l * off - cx;
                double dy = p[1] + p[4] / l * off - cy;
                double dz = p[2] + p[5] / l * off - cz;
                return new View(v.name(), (float) cx, (float) cy, (float) cz, (float) Math.toDegrees(Math.atan2(dz, dx)), (float) Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))), v.kind(), v.time());
            }
            pass(1);
        }
        throw new IllegalStateException("They don't fly");
    }

    private Pit.Seen first(String kind) {
        return who(kind, s -> s.slot() == 0);
    }

    private boolean is(String kind, String does) {
        return pit.all().stream().anyMatch(s -> s.kind().equals(kind) && s.does().equals(does));
    }

    private double dist(String kind) {
        return pit.all().stream().filter(s -> s.kind().equals(kind)).mapToDouble(s -> Math.abs(s.x() - player.x) + Math.abs(s.y() - player.y) + Math.abs(s.z() - player.z)).min().orElse(99);
    }

    /** The player is somewhere off to the side of what the picture is of, where that doesn't mind. */
    private void aside(double far, double up) {
        double r = Math.max(1, Math.hypot(spot[0], spot[2]));
        float_(spot[0] - spot[0] / r * far, spot[1] + up, spot[2] - spot[2] / r * far);
    }

    /** It is brought to where somebody can stand before it. */
    private View knocker(View v, String name) {
        double out = pit.homes(spot[0], spot[1], spot[2], 3, 3).stream().filter(h -> h.kind().equals("KNOCKER")).mapToDouble(Pit.Seen::yaw).findFirst().orElse(0);
        if (name.equals("knocker-wall")) {
            // Somebody walks up and down before its wall until it comes through.
            for (int i = 0; i < 60 * 90 && pit.all().stream().noneMatch(k -> k.kind().equals("KNOCKER") && k.does().equals("OUT")); i++) {
                ground(spot[0] + Math.cos(out) * 1.5, spot[1], spot[2] + Math.sin(out) * 1.5);
                if (i % 24 == 0) {
                    noises.add(Sound.LAND_HARD, player.x, player.y, player.z, 1, air.age());
                }
                pass(1 / 60.0);
            }
        } else {
            pit.empty();
            pit.put("KNOCKER", spot[0], spot[1], spot[2], out, 3);
            ground(spot[0] + Math.cos(out) * (name.equals("knocker-listens") ? 12 : 1.9), spot[1], spot[2] + Math.sin(out) * (name.equals("knocker-listens") ? 12 : 1.9));
            if (name.equals("knocker-strikes")) {
                until("KNOCKER", 8, k -> k.does().equals("STRIKES"));
                pass(0.6);
            } else if (name.equals("knocker-stuck")) {
                until("KNOCKER", 8, k -> k.does().equals("STRIKES"));
                pass(0.65);
                float_(player.x + Math.cos(out) * 4, player.y, player.z + Math.sin(out) * 4);
                pass(1.2);
            } else {
                pass(1);
            }
        }
        Pit.Seen it = one("KNOCKER");
        return byLamp(film(v, it.x() + Math.cos(it.yaw()) * 0.5, it.y() + 1, it.z() + Math.sin(it.yaw()) * 0.5, 4, 0.7, it.yaw() + 0.75));
    }

    private void ground(double x, double y, double z) {
        double g = com.example.abyss.life.Footing.ground(world, x, y, z, 4, 8);
        float_(x, Double.isNaN(g) ? y : g, z);
    }

    private void away() {
        float_(spot[0] * 0.2, spot[1] - 45, spot[2] * 0.2);
    }

    private double near(String does) {
        return pit.all().stream().filter(s -> s.does().equals(does)).mapToDouble(s -> Math.abs(s.x() - player.x) + Math.abs(s.y() - player.y) + Math.abs(s.z() - player.z)).min().orElse(99);
    }

    private boolean strand(double x, double y, double z) {
        return Body.overlapsSolid(world, x - 0.5, y, z - 0.5, x + 0.5, y + 0.3, z + 0.5) || world.getBlock((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z)) > 0;
    }

    /** The one of a kind that has most room about it. */
    private Pit.Seen big(String kind) {
        Pit.Seen best = null;
        double most = -1;
        for (Pit.Seen s : pit.all()) {
            if (s.kind().equals(kind)) {
                double least = pit.all().stream().filter(o -> o != s).mapToDouble(o -> Math.abs(o.x() - s.x()) + Math.abs(o.y() - s.y()) + Math.abs(o.z() - s.z())).min().orElse(9);
                if (least > most) {
                    most = least;
                    best = s;
                }
            }
        }
        return best;
    }

    // ------------------------------------------------------------------ films

    /** Where a film is about, before there is a world to look at. */
    /** Whom a film is about: that the ground is steep, or torn, decides which of the Stiltwalkers it is. */
    private static Pit.Seen who(DeepClips.Film f, Pit pit) {
        if (f.name().equals("stilt-ridge") || f.name().equals("stilt-rough")) {
            double most = f.name().equals("stilt-rough") ? -1 : 1;
            return pit.homes(0, -6500, 0, 9000, 3000).stream().filter(h -> h.kind().equals("STILTWALKER")).min(java.util.Comparator.comparingDouble(h -> most * Math.hypot(h.x(), h.z()))).orElseThrow();
        }
        return f.name().equals("spinner-spins") ? spins(pit) : lives(pit, f.kind());
    }

    static double[] spot(DeepClips.Film f, Pit pit) {
        if (!f.kind().isEmpty()) {
            pit.since(300 * 40 + f.breath());
            Pit.Seen h = who(f, pit);
            return new double[]{h.x(), h.y(), h.z()};
        }
        return switch (f.name()) {
            case "risers" -> new double[]{IN_FOREST, -1180, 0};
            case "sweeps" -> along(1, 0.5);
            case "sweeps-ledge" -> ledge(1);
            case "flock-lands", "flock-blown", "flock-crag" -> {
                double[] at = pit.swarms().lands(flock(f.name()), 300 * 40);
                yield new double[]{at[0] + at[3] * 3, at[1] + 3, at[2] + at[5] * 3};
            }
            case "flock-old", "flock-throat", "flock-splits" -> {
                double[] at = pit.swarms().nest(flock(f.name()), 300 * 40 + f.breath());
                yield new double[]{at[0], at[1] + 14, at[2]};
            }
            default -> new double[]{0, NET.y() + 60, 0};
        };
    }

    private long who;
    private int slot;

    /** A few planks from limb to limb, and the player on them. */
    private void planks(double x, double y, double z, int wide) {
        int px = (int) Math.floor(x);
        int py = (int) Math.floor(y);
        int pz = (int) Math.floor(z);
        for (int i = -5; i <= 4; i++) {
            for (int k = 1 - wide; k <= 0; k++) {
                for (int h = 1; h <= 3; h++) {
                    world.setBlock(px + i, py + h, pz + k, com.example.abyss.world.voxel.VoxelType.AIR);
                }
                world.setBlock(px + i, py, pz + k, com.example.abyss.world.voxel.VoxelType.PLANK);
            }
        }
        float_(x, py + 1, z);
    }

    /** Torches burn some way off: with a light on its hole one of those would stay in there. */
    /** All round it, and nearer: for what is big and stands where it is dark. */
    private void ringed(double cx, double cy, double cz, double off) {
        for (int i = 0; i < 3; i++) {
            torches(cx, cy, cz, i * Math.PI * 2 / 3, off);
        }
    }

    private void torches(double cx, double cy, double cz, double toward) {
        torches(cx, cy, cz, toward, 8.6);
    }

    private void torches(double cx, double cy, double cz, double toward, double off) {
        for (int i = 0; i < 5; i++) {
            double a = toward - 1.2 + i * 0.6;
            double x = cx + Math.cos(a) * off;
            double z = cz + Math.sin(a) * off;
            double g = com.example.abyss.life.Footing.ground(world, x, cy, z, 6, 9);
            if (!Double.isNaN(g)) {
                play.lying.drop(new com.example.abyss.item.Item(com.example.abyss.item.Kind.TORCH), x, g + 0.2, z, (float) a, 0, 0, 0, air.age());
            }
        }
    }

    /** The player on dry ground so far from the home, where there is most room about them. */
    private void open(double from, double to) {
        double best = -999;
        double[] at = null;
        for (double d = from; d <= to; d += 2) {
            for (int i = 0; i < 24; i++) {
                double x = spot[0] + Math.cos(i * 0.262) * d;
                double z = spot[2] + Math.sin(i * 0.262) * d;
                double g = com.example.abyss.life.Footing.ground(world, x, spot[1], z, 6, 12);
                if (Double.isNaN(g) || Body.overlapsSolid(world, x - 0.4, g + 0.1, z - 0.4, x + 0.4, g + 1.9, z + 0.4)) {
                    continue;
                }
                double room = -5 * Math.abs(g - spot[1]); // and about as high as they are
                for (int k = 0; k < 16; k++) {
                    double c = Math.cos(k * 0.3927);
                    double s = Math.sin(k * 0.3927);
                    for (double r = 1; r < 13; r += 1) {
                        int id = world.getBlock((int) Math.floor(x + c * r), (int) Math.floor(g + 1.5 + r * 0.25), (int) Math.floor(z + s * r));
                        if (id != 0) {
                            break;
                        }
                        // Some ground to stand on besides, and the rest air to look through.
                        room += r > 3 || !Double.isNaN(com.example.abyss.life.Footing.ground(world, x + c * r, g, z + s * r, 1, 2)) ? 1 : 0;
                    }
                }
                if (room > best) {
                    best = room;
                    at = new double[]{x, g, z};
                }
            }
        }
        if (at == null) {
            ground(spot[0], spot[1], spot[2]);
        } else {
            float_(at[0], at[1], at[2]);
        }
    }

    /** Brings things to where a film begins. */
    View begins(DeepClips.Film f) {
        View v = new View("wild-" + f.name(), 0, 0, 0, 0, 0, ViewCapture.Kind.MEET, 700);
        play.close();
        play.own.hand = null;
        play.own.injuries.clear();
        pit.empty();
        feet = null;
        air.setAge(300 * 40 + f.breath());
        air.setTime((float) (300 * 4 + f.breath()));
        pit.since(air.age());
        spot = spot(f, pit);
        if (!f.kind().isEmpty()) {
            home = who(f, pit);
        }
        pit.natural();
        float_(spot[0], spot[1] - 2, spot[2]);
        if (!f.kind().isEmpty()) {
            pass(f.kind().equals("LIMPETS") ? 14 : 3);
        }
        double in = Math.atan2(-spot[2], -spot[0]);
        Pit.Seen it;
        View w;
        switch (f.name()) {
            case "throat-dusk" -> {
                // Along with a glider, from above it, once all of them have dropped off the wall: the net is below them, and the Risers come up through it.
                until("GLIDERS", 25, g -> g.does().equals("SOARS"));
                pass(9);
                it = pit.all().stream().filter(s -> s.kind().equals("GLIDERS") && s.does().equals("SOARS") && s.y() > NET.y() + 4)
                        .min(java.util.Comparator.comparingDouble(Pit.Seen::y)).orElseGet(() -> one("GLIDERS"));
                w = film(v, it.x(), it.y(), it.z(), f.off(), f.up(), Math.atan2(-it.z(), -it.x()) + 0.6);
            }
            case "risers" -> {
                pass(1);
                return new View(v.name(), (float) spot[0], (float) spot[1], 0, 170, -18, v.kind(), v.time());
            }
            case "sweeps" -> {
                pass(9 + 38);
                return among(v, 1, 20);
            }
            case "flock-old" -> {
                pass(2);
                return film(v, spot[0], spot[1], spot[2], f.off(), f.up(), 0.8);
            }
            case "flock-lands", "flock-blown", "flock-crag" -> {
                pass(1);
                return film(v, spot[0], spot[1], spot[2], f.off(), f.up(), Math.atan2(-spot[2], -spot[0]) + 0.5);
            }
            case "flock-splits" -> {
                pass(2);
                // From one place, over the open water beside where they sleep: the camera only turns after them.
                double k = 1 - f.off() / Math.hypot(spot[0], spot[2]);
                return new View(v.name(), (float) (spot[0] * k), (float) (spot[1] + f.up()), (float) (spot[2] * k), (float) Math.toDegrees(Math.atan2(spot[2], spot[0])), 0, v.kind(), v.time());
            }
            case "flock-throat" -> {
                pass(2);
                double r = Math.hypot(spot[0], spot[2]);
                return new View(v.name(), (float) (-spot[0] / r * 38), (float) spot[1] - 22, (float) (-spot[2] / r * 38), (float) Math.toDegrees(Math.atan2(spot[2], spot[0])) + 14, 20, v.kind(), v.time());
            }
            case "sweeps-ledge" -> {
                pass(9 + 28);
                return new View(v.name(), (float) (spot[0] + Math.cos(in) * 16), (float) spot[1], (float) (spot[2] + Math.sin(in) * 16), (float) Math.toDegrees(in) + 70, -25, v.kind(), v.time());
            }
            case "kites" -> {
                away();
                until("KITES", 25, g -> g.does().equals("SOARS"));
                pass(4);
                it = who("KITES", g -> g.does().equals("SOARS"));
                w = film(v, it.x(), it.y(), it.z(), f.off(), f.up(), it.yaw() + 0.9);
            }
            case "gliders" -> {
                away();
                until("GLIDERS", 25, g -> g.does().equals("SOARS"));
                pass(2);
                it = who("GLIDERS", g -> g.does().equals("SOARS"));
                w = film(v, it.x(), it.y(), it.z(), f.off(), f.up(), it.yaw() + 0.7);
            }
            case "kites-blown" -> {
                pass(2);
                it = who("KITES", g -> g.does().equals("PERCHES"));
                w = film(v, it.x(), it.y(), it.z(), f.off(), f.up(), in + 0.5);
            }
            case "limpets" -> {
                it = big("LIMPETS");
                w = film(v, it.x(), it.y(), it.z(), f.off(), f.up(), in + 0.4);
            }
            case "kite-caught" -> {
                it = one("NETSPINNER");
                double sx = it.x();
                double sy = it.y();
                double sz = it.z();
                double a = Math.atan2(-sz, -sx) + 0.5;
                double nx = sx + Math.cos(a) * 21;
                double nz = sz + Math.sin(a) * 21;
                it = pit.kite(26, new double[]{nx + Math.cos(a) * 17, sy + 24, nz + Math.sin(a) * 17}, new double[]{nx, sy - 14, nz}, 0);
                w = film(v, nx, sy + 1, nz, f.off(), f.up(), a - 0.35);
            }
            case "kites-net" -> {
                // They come back from below their net to where they live, over it.
                Pit.Seen spins = pit.homes(0, spot[1], 0, 200, 900).stream().filter(h -> h.kind().equals("NETSPINNER")).min(java.util.Comparator.comparingDouble(h -> Math.abs(h.y() - spot[1]))).orElseThrow();
                float_(6, spins.y() + 6, 0);
                pass(1);
                it = pit.kite(18, new double[]{26, spins.y() - 24, 8}, null, 0);
                pit.kite(18, new double[]{20, spins.y() - 28, 2}, null, 1);
                pit.kite(18, new double[]{28, spins.y() - 21, -4}, null, 2);
                pass(1);
                w = film(v, it.x(), it.y(), it.z(), f.off(), f.up(), Math.atan2(-it.z(), -it.x()));
            }
            case "spinner", "spinner-mends" -> {
                pit.likes = f.name().equals("spinner") ? 0 : 0.5f;
                it = one("NETSPINNER");
                double nx = 0;
                double nz = 0;
                double ny = Double.NaN;
                // Somewhere that there is a strand to land on, a little way from it.
                for (double far = 17; far < 40 && Double.isNaN(ny); far += 0.2) {
                    double a = Math.atan2(-it.z(), -it.x()) + 0.4;
                    nx = it.x() + Math.cos(a) * far;
                    nz = it.z() + Math.sin(a) * far;
                    for (double y = it.y() + 4; y > it.y() - 8 && Double.isNaN(ny); y -= 0.25) {
                        ny = pit.sticks(nx, y, nz) ? y : Double.NaN;
                    }
                }
                System.out.printf(java.util.Locale.ROOT, "[film] a strand at %.1f %.1f %.1f%n", nx, ny, nz);
                float_(nx, ny + 3.5, nz);
                w = film(v, nx, ny + 2, nz, f.off(), f.up(), Math.atan2(nz - it.z(), nx - it.x()) + 1.1);
            }
            case "spinner-spins" -> {
                pass(1);
                it = one("NETSPINNER");
                w = film(v, it.x(), it.y() + 1, it.z(), f.off(), f.up(), it.yaw() + 0.8);
            }
            case "hoppers" -> {
                aside(28, 6);
                pass(6);
                it = big("ISLEHOPPERS");
                w = film(v, it.x(), it.y() + 1.4, it.z(), f.off(), f.up(), it.yaw() + 0.8);
            }
            case "tumblers" -> {
                aside(20, 5);
                pass(3);
                until("TUMBLERS", 160, h -> h.does().equals("DRIFTS"));
                it = who("TUMBLERS", h -> h.does().equals("DRIFTS"));
                w = film(v, it.x(), it.y() + 0.4, it.z(), f.off(), f.up(), it.yaw() + 0.6);
            }
            case "knocker" -> {
                // Somebody stamps about before its wall until the knocking stops; then the film begins.
                double out = pit.homes(spot[0], spot[1], spot[2], 3, 3).stream().filter(h -> h.kind().equals("KNOCKER")).mapToDouble(Pit.Seen::yaw).findFirst().orElse(0);
                for (int i = 0; i < 60 * 90 && !is("KNOCKER", "WAITS"); i++) {
                    ground(spot[0] + Math.cos(out) * 1.8, spot[1], spot[2] + Math.sin(out) * 1.8);
                    if (i % 24 == 0) {
                        noises.add(Sound.LAND_HARD, player.x, player.y, player.z, 1, air.age());
                    }
                    pass(1 / 60.0);
                }
                it = one("KNOCKER");
                out = Math.atan2(player.z - it.z(), player.x - it.x());
                torches(it.x(), it.y() + 1, it.z(), out, 14.5); // it won't come out to where it is light, and goes to where more of them fall
                double nx = it.x() + Math.cos(out) * 4.4;
                double nz = it.z() + Math.sin(out) * 4.4;
                double ny = com.example.abyss.life.Footing.ground(world, nx, it.y() + 1, nz, 3, 6);
                if (!Double.isNaN(ny)) {
                    float_(nx, ny, nz);
                }
                feet = new double[]{player.x, player.y, player.z, Math.toDegrees(out), 0};
                w = film(v, player.x, player.y + 1, player.z, f.off(), f.up(), out + 0.8);
            }
            case "listener" -> {
                open(6, 26);
                pass(2);
                it = one("LISTENER");
                feet = new double[]{player.x, player.y, player.z, Math.toDegrees(in) + 180, 0};
                play.lit("lamp");
                w = film(v, player.x, player.y + 1, player.z, f.off(), f.up(), in + 1);
            }
            case "heelers" -> {
                open(0, 14);
                pass(2);
                until("HEELERS", 20, h -> h.does().equals("STANDS"));
                it = one("HEELERS");
                feet = new double[]{player.x, player.y, player.z, Math.toDegrees(in) + 90, 0};
                w = film(v, player.x, player.y + 1, player.z, f.off(), f.up(), in + 1);
            }
            case "trundler" -> {
                aside(30, 14);
                pass(1);
                pit.starve("HEELERS");
                until("HEELERS", 30, h -> h.does().equals("DRIVES"));
                it = pit.all().stream().filter(h -> h.kind().equals("TRUNDLERS")).min(java.util.Comparator.comparingDouble(h -> pit.all().stream().filter(p -> p.kind().equals("HEELERS")).mapToDouble(p -> Math.hypot(p.x() - h.x(), p.z() - h.z())).min().orElse(99))).orElseThrow();
                w = film(v, it.x(), it.y() + 0.8, it.z(), f.off(), f.up(), it.yaw() + 0.9);
            }
            case "stilt-under" -> {
                // From the ground, by where it comes past.
                aside(30, 60);
                pass(5);
                it = one("STILTWALKER");
                double most = -1;
                double[] best = {it.x(), it.y() + 30, it.z()};
                for (int ahead = 80; ahead <= 120; ahead += 5) {
                    for (int side = -56; side <= 56; side += 6) {
                        double gx = it.x() + Math.cos(it.yaw()) * ahead + Math.sin(it.yaw()) * side;
                        double gz = it.z() + Math.sin(it.yaw()) * ahead - Math.cos(it.yaw()) * side;
                        double g = com.example.abyss.life.Footing.ground(world, gx, it.y(), gz, 40, 60);
                        if (Double.isNaN(g) || Math.abs(side) < 22 || com.example.abyss.entity.Body.overlapsSolid(world, gx - 4, g + 3, gz - 4, gx + 4, g + 9, gz + 4)) {
                            continue;
                        }
                        double sees = 0;
                        for (int i = 0; i <= 10; i++) {
                            double x = it.x() + Math.cos(it.yaw()) * 7.8 * i;
                            double z = it.z() + Math.sin(it.yaw()) * 7.8 * i;
                            for (double up : new double[]{8, 30, 80}) {
                                sees += sees(gx, g + 5, gz, x, it.y() + up, z) ? 1 : 0;
                            }
                        }
                        if (sees > most) {
                            most = sees;
                            best = new double[]{gx, g + 3.5, gz};
                        }
                    }
                }
                System.out.printf(java.util.Locale.ROOT, "[film] on the ground it is seen %.0f of 33 times%n", most);
                return new View(v.name(), (float) best[0], (float) best[1], (float) best[2], 0, 0, v.kind(), v.time());
            }
            case "stilt", "stilt-ridge", "stilt-rough", "stilt-feet" -> {
                aside(30, 60);
                pass(5);
                it = one("STILTWALKER");
                if (f.name().equals("stilt-feet")) {
                    w = film(v, it.x(), it.y() + 14, it.z(), f.off(), f.up(), it.yaw() + 1.2);
                    break;
                }
                w = film(v, it.x(), it.y() + 52, it.z(), f.off(), f.up(), it.yaw() + 1);
            }
            case "stilt-back" -> {
                aside(30, 60);
                pass(5);
                it = one("STILTWALKER");
                float_(it.x() + Math.cos(it.yaw()) * -6, it.y() + 101, it.z() + Math.sin(it.yaw()) * -6);
                feet = new double[]{player.x, player.y, player.z, Math.toDegrees(it.yaw()), 0};
                w = film(v, player.x, player.y + 1, player.z, f.off(), f.up(), it.yaw() + 2.4);
                feet = new double[]{player.x, player.y, player.z, Math.toDegrees(it.yaw()), 0};
            }
            case "seamsnake" -> {
                open(0, 12);
                torches(player.x, player.y + 1, player.z, in, 7); // behind their back: it comes from the dark side
                it = one("SEAMSNAKE");
                w = film(v, player.x, player.y + 0.8, player.z, f.off(), f.up(), in + 1.35); // from the side, or the person hides it
            }
            case "falseshelf" -> {
                aside(5, 1);
                pass(1);
                it = one("FALSESHELF");
                float_(it.x() + Math.cos(it.yaw()) * 1.1, it.y() + 1.6, it.z() + Math.sin(it.yaw()) * 1.1);
                w = film(v, it.x() + Math.cos(it.yaw()), it.y() + 0.5, it.z() + Math.sin(it.yaw()), f.off(), f.up(), it.yaw() + 0.7);
            }
            case "borers" -> {
                w = play(new View("wild-borers-through@12", 0, 0, 0, 0, 0, v.kind(), v.time()));
                it = who("BORERS", b -> b.does().equals("OUT"));
                play.lit("");
                torches(it.x(), it.y(), it.z(), it.yaw());
            }
            case "swingers" -> {
                // Somebody rests on some planks under them, and looks the other way.
                aside(9, -4);
                pass(3);
                it = big("UNDERSWINGERS");
                double x = it.x();
                double y = it.y();
                double z = it.z();
                planks(x + 3, y - 4.2, z, 2);
                play.lit("lamp");
                feet = new double[]{player.x, player.y, player.z, 0, 0};
                w = film(v, x + 1.5, y - 1, z, f.off(), f.up(), 1.2);
            }
            case "podfall" -> {
                aside(8, -6);
                pass(1);
                it = one("PODFALL");
                // Somebody has laid planks from limb to limb, right under it.
                planks(it.x(), it.y() - 9, it.z(), 2);
                feet = new double[]{it.x() - 4.5, player.y, it.z(), 0, 0};
                w = film(v, it.x() - 1, it.y() - 5, it.z(), f.off(), f.up(), 1.2);
            }
            case "undershadow" -> {
                // Out on a single plank, with nothing under it.
                planks(spot[0], spot[1] - 3, spot[2], 1);
                double[] on = {player.x, player.y, Math.floor(spot[2]) + 0.82};
                for (int i = 0; i < 2400 && !(is("UNDERSHADOW", "RISES") && one("UNDERSHADOW").y() > player.y - 34); i++) {
                    float_(on[0], on[1], on[2]);
                    player.vx = 1.5f;
                    pass(1 / 60.0);
                }
                it = one("UNDERSHADOW");
                feet = new double[]{on[0] - 2, on[1], on[2], 0, 0};
                w = film(v, player.x, player.y + 1, player.z, f.off(), f.up(), in + 0.6);
            }
            case "logback", "oldone-back" -> {
                pass(2);
                it = one(f.kind());
                boolean old = f.kind().equals("OLDONE");
                float_(it.x(), it.y() + (old ? 52 : 9), it.z());
                w = film(v, player.x, player.y + 1, player.z, f.off(), f.up(), it.yaw() + 2.3);
                feet = new double[]{player.x, player.y, player.z, Math.toDegrees(it.yaw()), 0};
            }
            case "leafwhale" -> {
                aside(40, 14);
                until("LEAFWHALE", 160, h -> h.slot() == 0 && h.does().equals("RISES"));
                it = first("LEAFWHALE");
                w = film(v, it.x(), spot[1] + 2, it.z(), f.off(), f.up(), it.yaw() + 0.8);
            }
            case "eels" -> {
                float_(spot[0] + Math.cos(in) * 11, spot[1] + 2, spot[2] + Math.sin(in) * 11);
                it = big("EELS");
                w = film(v, player.x, player.y, player.z, f.off(), f.up(), in + 1.4);
                feet = new double[]{player.x, player.y, player.z, Math.toDegrees(in), 0};
            }
            case "oldone-swim", "oldone-after" -> {
                // Somebody floats at its side, or behind it, and does nothing: it takes them along.
                boolean after = f.name().equals("oldone-after");
                beside(one("OLDONE"), after ? -150 : -10, after ? 4 : 37);
                pass(3);
                it = one("OLDONE");
                w = film(v, player.x, player.y + 1, player.z, f.off(), f.up(), it.yaw() + (after ? 2.7 : -2.2));
                feet = new double[]{player.x, player.y, player.z, Math.toDegrees(it.yaw()), 0};
            }
            case "oldone" -> {
                it = one("OLDONE");
                double a = it.yaw() + 1.1;
                float_(it.x() + Math.cos(a) * 150, it.y() + 80, it.z() + Math.sin(a) * 150);
                pass(3);
                it = one("OLDONE");
                w = film(v, it.x(), it.y() + 36, it.z(), f.off(), f.up(), a);
            }
            case "oldone-logs" -> {
                logs();
                it = one("OLDONE");
                w = film(v, it.x() + Math.cos(it.yaw()) * 90, it.y() + 36, it.z() + Math.sin(it.yaw()) * 90, f.off(), f.up(), it.yaw() + 0.9);
            }
            case "lilies" -> {
                aside(16, 2);
                air.setAge(300 * 40 + 180); // as long as it takes until they begin to
                air.setTime(300 * 4 + 180);
                until("HOLDFASTS", 118, l -> l.does().equals("FOLDED"));
                it = one("HOLDFASTS");
                w = film(v, it.x(), it.y() + 0.5, it.z(), f.off(), f.up(), in + 0.7);
            }
            case "climbers", "climbers-leap", "climbers-ride" -> {
                w = play(new View("wild-" + f.name() + "@12", 0, 0, 0, 0, 0, v.kind(), v.time()));
                it = f.name().equals("climbers-leap") ? who("CLIMBERS", c -> c.does().equals("LEAPS")) : first("CLIMBERS");
                feet = new double[]{player.x, player.y, player.z, Math.toDegrees(Math.atan2(it.z(), it.x())), 0};
            }
            case "ventworms" -> {
                aside(12, 3);
                until("VENTWORMS", 90, k -> k.does().equals("BLOWS"));
                until("VENTWORMS", 90, k -> k.does().equals("OUT"));
                until("VENTWORMS", 90, k -> k.does().equals("IN"));
                it = one("VENTWORMS");
                torches(it.x(), it.y() + 1, it.z(), in + 0.6);
                pass(1);
                w = film(v, it.x(), it.y() + 1.5, it.z(), f.off(), f.up(), in + 0.6);
            }
            case "crab" -> {
                aside(13, 2);
                pass(4);
                it = one("GLASSCRABS");
                torches(it.x(), it.y() + 1, it.z(), it.yaw() + 0.7);
                w = byLamp(film(v, it.x(), it.y() + 0.4, it.z(), f.off(), f.up(), it.yaw() + 0.7), it, 2.8);
            }
            case "kettleback" -> {
                aside(46, 4);
                until("KETTLEBACK", 240, k -> k.does().equals("WHISTLES"));
                it = who("KETTLEBACK", k -> k.does().equals("WHISTLES"));
                ringed(it.x(), it.y() + 1, it.z(), 17);
                w = byLamp(film(v, it.x(), it.y() + 6, it.z(), f.off(), f.up(), it.yaw() + 0.7), it, 18);
            }
            default -> {
                aside(16, 3);
                pass(6);
                it = big(f.kind());
                w = film(v, it.x(), it.y() + 0.4, it.z(), f.off(), f.up(), it.yaw() + 0.6);
            }
        }
        who = it.home();
        slot = it.slot();
        System.out.printf(java.util.Locale.ROOT, "[film] %s: %s %d is at %.1f %.1f %.1f and %s, the player at %.1f %.1f %.1f%n", f.name(), it.kind(), slot, it.x(), it.y(), it.z(), it.does(), player.x, player.y, player.z);
        return w;
    }

    /** What the camera looks at: one of them, or whoever has met it, and it too once it is near. */
    /** How much higher than what it looks at a camera is that {@link #clear} has found a place for. */
    double over;

    /** From which side a camera that goes along with a walk sees most of it, so far off and for so many seconds. */
    double clear(double[] at, double off, double up, double seconds, double from) {
        Pit.Seen it = pit.all().stream().filter(s -> s.home() == who && s.slot() == slot).findFirst().orElseThrow();
        double best = from;
        double most = -99;
        over = up;
        for (int k = 0; k < 24; k++) {
            double a = from + (k + 1) / 2 * (k % 2 == 0 ? 1 : -1) * Math.PI / 12;
            for (double more : new double[]{0, 14, 30, 50}) {
                double sees = -Math.abs(Math.cos(a - it.yaw())) * 1.5 - more * 0.03;
                for (int i = 0; i <= 18; i++) {
                    double on = 2.6 * seconds * i / 18;
                    double x = at[0] + Math.cos(it.yaw()) * on;
                    double z = at[2] + Math.sin(it.yaw()) * on;
                    double cx = x + Math.cos(a) * off;
                    double cy = at[1] + up + more;
                    double cz = z + Math.sin(a) * off;
                    boolean free = !com.example.abyss.entity.Body.overlapsSolid(world, cx - 4, cy - 4, cz - 4, cx + 4, cy + 4, cz + 4);
                    sees += !free ? -6 : (sees(cx, cy, cz, x, at[1], z) ? 0.35 : 0) + (sees(cx, cy, cz, x + Math.cos(a) * 12, at[1] - 38, z + Math.sin(a) * 12) ? 0.25 : 0);
                }
                if (sees > most) {
                    most = sees;
                    best = a;
                    over = up + more;
                }
            }
        }
        System.out.printf(java.util.Locale.ROOT, "[film] a camera from %.0f, %.0f higher: %.1f of 11.4%n", Math.toDegrees(best), over, most);
        return best;
    }

    double[] follows(DeepClips.Film f) {
        if (f.kind().isEmpty() && !f.name().equals("throat-dusk")) {
            double[] m = f.name().equals("flock-splits") ? pit.swarms().middle(flock(f.name())) : f.name().equals("flock-blown") ? pit.swarms().swept() : null;
            return m == null ? spot : m;
        }
        Pit.Seen it = pit.all().stream().filter(s -> s.home() == who && s.slot() == slot).findFirst().orElse(null);
        double high = switch (f.kind()) {
            case "STILTWALKER" -> f.name().equals("stilt-feet") ? 14 : f.name().equals("stilt-under") ? 60 : 52;
            case "OLDONE" -> 36;
            case "KETTLEBACK" -> 6;
            case "VENTWORMS" -> 2.5;
            case "HEELERS", "ISLEHOPPERS" -> 1.2;
            default -> 0.4;
        };
        if (!f.person() || f.name().equals("falseshelf") || f.name().equals("kettleback") || f.name().equals("crab")) {
            return it == null ? spot : new double[]{it.x(), f.name().equals("leafwhale") ? Math.max(it.y(), spot[1] - 3) : it.y() + high, it.z()};
        }
        double[] p = {player.x, player.y + 1, player.z};
        if (it != null && !f.kind().equals("STILTWALKER") && !f.kind().equals("OLDONE") && !f.kind().equals("LOGBACK")) {
            double d = Math.sqrt((it.x() - p[0]) * (it.x() - p[0]) + (it.y() - p[1]) * (it.y() - p[1]) + (it.z() - p[2]) * (it.z() - p[2]));
            double with = Math.clamp(1.6 - d / Math.max(8, f.off()), 0, 0.5);
            p[0] += (it.x() - p[0]) * with;
            p[1] += (it.y() + high - p[1]) * with;
            p[2] += (it.z() - p[2]) * with;
        }
        return p;
    }

    private double noised = -9;

    /** What goes on besides, so many seconds into it. */
    void during(DeepClips.Film f, double t) {
        if (t == 0) {
            noised = -9;
        }
        if (Math.abs(t - Math.rint(t)) < 0.01) {
            Pit.Seen it = pit.all().stream().filter(s -> s.home() == who && s.slot() == slot).findFirst().orElse(null);
            System.out.printf(java.util.Locale.ROOT, "[film] %.0f s: %s, the player %.1f %.1f %.1f%s%n", t, it == null ? "gone" : String.format(java.util.Locale.ROOT, "%s at %.1f %.1f %.1f", it.does(), it.x(), it.y(), it.z()),
                    player.x, player.y, player.z, player.flying ? " flying" : "");
            if (f.name().equals("throat-dusk")) {
                pit.all().stream().filter(s -> s.kind().equals("GLIDERS") || s.kind().equals("NETSPINNER"))
                        .forEach(s -> System.out.printf(java.util.Locale.ROOT, "[film]   %s %d %s at %.0f %.0f %.0f%n", s.kind(), s.slot(), s.does(), s.x(), s.y(), s.z()));
            }
        }
        if (f.name().equals("kites-blown") && Math.abs(t - 2.5) < 0.01) {
            pit.startles(who);
        }
        if (f.name().equals("flock-blown") && t < 0.2) {
            pit.swarms().seated();
        }
        if (f.name().equals("flock-blown") && Math.abs(t - 4) < 0.01) {
            pit.swarms().blast(spot[0], spot[1], spot[2]); // something goes off right by them
        }
        double each = switch (f.name()) {
            case "seamsnake" -> t < 8 ? 0.5 : 99;
            case "borers" -> t < 6 ? 0.8 : 99;
            case "hoppers" -> t > 4 && t < 6 ? 0.6 : 99;
            default -> 99;
        };
        if (t - noised > each) {
            noised = t;
            boolean him = f.name().equals("seamsnake");
            Pit.Seen it = pit.all().stream().filter(s -> s.home() == who && s.slot() == slot).findFirst().orElse(null);
            double x = him || it == null ? player.x : f.name().equals("borers") ? it.x() + Math.cos(it.yaw()) * 6 : it.x() - Math.cos(it.yaw()) * 9;
            double z = him || it == null ? player.z : f.name().equals("borers") ? it.z() + Math.sin(it.yaw()) * 6 : it.z() - Math.sin(it.yaw()) * 9;
            noises.add(DeepClips.noise(f), x, him || it == null ? player.y + 1 : it.y(), z, 1, air.age());
        }
    }
}
