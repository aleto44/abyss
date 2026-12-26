package com.example.abyss.core;

import com.example.abyss.core.ClipRecorder.Clip;
import com.example.abyss.core.ClipRecorder.Step;
import com.example.abyss.entity.Player;
import com.example.abyss.mob.Pit;
import com.example.abyss.play.Play;
import com.example.abyss.render.Camera;
import com.example.abyss.sound.Noises;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;

import java.util.List;
import java.util.Optional;

/**
 * Films of the creatures below the forest ({@link ClipRecorder}): {@code deep-} and what it is about. Each begins where {@link DeepScenes#begins} has brought it to, and
 * goes on by itself, with a camera of its own that keeps to one of them and out of the rock; in some there is a player too, who does what the script says.
 */
final class DeepClips {

    /**
     * @param kind   who it is about
     * @param breath seconds into the shaft's breath at which it is staged
     * @param person whether the player is there; if not, nobody is, and nothing minds the camera
     * @param off    how far off the camera keeps, or 0 to stay where it begins
     * @param up     how much higher
     * @param spin   how fast it goes round, in degrees a second
     */
    record Film(String name, String kind, double hour, double breath, boolean person, double off, double up, double spin, List<Step> script) {

        double seconds() {
            return script.stream().mapToDouble(Step::seconds).sum();
        }
    }

    private static Film alone(String name, String kind, double hour, double breath, double seconds, double off, double up, double spin) {
        return new Film(name, kind, hour, breath, false, off, up, spin, List.of(Step.stand((float) seconds)));
    }

    private static Film met(String name, String kind, double hour, double breath, double off, double up, double spin, Step... script) {
        return new Film(name, kind, hour, breath, true, off, up, spin, List.of(script));
    }

    /** Somebody who hangs there, and then twists: left, right, over and over. */
    private static Step[] struggle(double still, double seconds) {
        List<Step> all = new java.util.ArrayList<>(List.of(Step.stand((float) still)));
        for (int i = 0; i * 0.45 < seconds; i++) {
            all.add(new Step(0.45f, 0, i % 2 == 0 ? 1 : -1, false, false, 0));
        }
        return all.toArray(Step[]::new);
    }

    static final List<Film> FILMS = List.of(
            alone("throat-dusk", "", 20.6, 30, 24, 7.5, 5.5, 2),
            alone("gliders", "GLIDERS", 20.7, 100, 16, 6, 1.6, 5),
            met("spinner", "NETSPINNER", 11, 40, 4.4, 3.4, 1, struggle(24, 20)),
            met("spinner-mends", "NETSPINNER", 11, 40, 4.4, 3.4, 1, struggle(25, 22)),
            alone("spinner-spins", "NETSPINNER", 11, 40, 20, 13, 6, 4),
            alone("limpets", "LIMPETS", 13, 103, 12, 3.4, 1.4, 2),
            alone("sweeps", "", 13, -9, 12, 0, 0, 0),
            alone("sweeps-ledge", "", 13, -9, 12, 0, 0, 1),
            alone("flock-throat", "", 12, 130, 20, 0, 0, 0),
            alone("kites", "KITES", 11, 106, 34, 7, 2.4, 3),
            alone("kites-net", "KITES", 11, 106, 26, 13, 9, 2),
            alone("kite-caught", "NETSPINNER", 11, 104, 40, 7.5, 3.6, 2),
            alone("flock-lands", "", 12, 284, 40, 40, 6, -0.7),
            alone("kites-blown", "KITES", 12, 325, 11, 13, 2, 0),
            alone("flock-blown", "", 12, 326, 18, 34, 4, 0),
            alone("flock-crag", "", 12, 11 + 52, 52, 40, 12, 1.5),
            alone("flock-splits", "", 12, 243, 60, 190, 14, 0.6),
            alone("flock-old", "", 19.85, 60, 45, 74, 24, 1),
            alone("risers", "", 21.5, 100, 10, 0, 0, 2),
            alone("hoppers", "ISLEHOPPERS", 11, 60, 16, 10, 3.5, 3),
            alone("tumblers", "TUMBLERS", 11, 60, 12, 3.6, 1, 4),
            met("knocker", "KNOCKER", 12, 60, 6.5, 1.8, 2, Step.stand(9), Step.look(0.5f, 340, 0), Step.walk(0.4f), Step.stand(6)),
            met("listener", "LISTENER", 13, 60, 8, 3, 2, Step.stand(2), Step.hop(), Step.stand(0.7f), Step.hop(), Step.stand(0.7f), Step.hop(), Step.stand(5), Step.hop(), Step.stand(0.7f), Step.hop(), Step.stand(5)),
            met("heelers", "HEELERS", 12, 60, 8.5, 2.6, 4, Step.stand(9), Step.walk(1.4f), Step.stand(22)),
            alone("trundler", "TRUNDLERS", 12, 60, 34, 8.5, 3.4, 2),
            alone("stilt", "STILTWALKER", 12, 60, 26, 125, 0, 0.6),
            alone("stilt-ridge", "STILTWALKER", 11, 2736, 28, 130, 20, 0.6),
            alone("stilt-rough", "STILTWALKER", 12, 852, 28, 125, 10, -0.6),
            alone("stilt-feet", "STILTWALKER", 12, 84, 26, 58, 12, 0.5),
            alone("stilt-under", "STILTWALKER", 12, 84, 30, 1, 0, 0),
            met("stilt-back", "STILTWALKER", 16, 60, 10, 4, 4, Step.stand(3), Step.walk(1), Step.stand(8)),
            alone("floaters", "FLOATERS", 12, 60, 12, 7, -1, 4),
            met("seamsnake", "SEAMSNAKE", 12, 60, 3.6, 1.7, 1.5, Step.stand(14)),
            met("falseshelf", "FALSESHELF", 12, 60, 7, 1.6, 3, Step.stand(8)),
            alone("borers", "BORERS", 12, 60, 12, 6, 1, 2),
            met("swingers", "UNDERSWINGERS", 12, 60, 6.5, 0.3, 2, Step.stand(18)),
            met("podfall", "PODFALL", 12, 60, 10, 1, 3, Step.stand(1.5f), Step.walk(1.05f), Step.stand(9)),
            met("undershadow", "UNDERSHADOW", 12, 60, 15, 7, 2, Step.stand(14)),
            met("logback", "LOGBACK", 12, 266, 15, 6, 2, Step.stand(18)),
            alone("leafwhale", "LEAFWHALE", 12, 60, 16, 26, 8, 2),
            met("eels", "EELS", 12, 60, 6.5, 2, 4, Step.stand(6), Step.walk(3).up(), Step.stand(2).up(), Step.walk(5).up()),
            alone("oldone", "OLDONE", 15, 60, 12, 165, 58, 1.5),
            met("oldone-back", "OLDONE", 17, 60, 46, 24, 3, Step.stand(2), Step.walk(1), Step.stand(8)),
            alone("oldone-logs", "OLDONE", 12, 60, 70, 130, 90, 0),
            met("oldone-swim", "OLDONE", 12, 60, 17, 7, 1, Step.stand(20)),
            met("oldone-after", "OLDONE", 12, 60, 24, 11, 0, Step.stand(20)),
            alone("lilies", "HOLDFASTS", 12, 60, 14, 9, 3, 2),
            alone("climbers", "CLIMBERS", 12, 60, 12, 9, 2, 4),
            alone("climbers-leap", "CLIMBERS", 12, 60, 8, 14, 1, 2),
            met("climbers-ride", "CLIMBERS", 12, 60, 7, 1, 3, Step.stand(12)),
            alone("ventworms", "VENTWORMS", 12, 60, 20, 8, 2.6, 2),
            met("crab", "GLASSCRABS", 12, 60, 4.5, 1.6, 3, Step.stand(14)),
            met("kettleback", "KETTLEBACK", 12, 60, 38, 9, 4, Step.stand(4), Step.look(0.6f, 280, 0), Step.walk(3), Step.look(0.6f, 280, 0), Step.stand(7)));

    static final List<String> NAMES = java.util.stream.Stream.concat(FILMS.stream().map(f -> "deep-" + f.name), FILMS.stream().filter(Film::person).map(f -> "deep-" + f.name + "-eyes")).toList();

    private DeepClips() {
    }

    /** With this after its name, a film with somebody in it is seen through their eyes. */
    private static final String EYES = "-eyes";

    static boolean eyes(Clip clip) {
        return own(clip) && clip.name().endsWith(EYES);
    }

    private static Film film(String clip) {
        String of = clip.endsWith(EYES) ? clip.substring(0, clip.length() - EYES.length()) : clip;
        return FILMS.stream().filter(f -> of.equals("deep-" + f.name)).findFirst().orElse(null);
    }

    static Optional<Clip> of(String name) {
        Film f = film(name);
        if (f == null) {
            return Optional.empty();
        }
        double[] at = DeepScenes.spot(f, new Pit(AbyssGame.SEED, new Noises()));
        return Optional.of(Clip.at(name, f.script, (float) at[0], (float) at[1] + 3, (float) at[2], 0, 0));
    }

    /** Whether there is nobody there but the camera. */
    static boolean alone(Clip clip) {
        Film f = film(clip.name());
        return f != null && !f.person;
    }

    static boolean own(Clip clip) {
        return film(clip.name()) != null;
    }

    private static DeepScenes scenes;
    private static double[] cam;
    private static final double[] looks = new double[3];
    private static double round;
    private static double lost;
    private static double aside = Double.NaN;
    /** Whoever holds the camera goes nearer to those that have sat down, in the end: they hold on, for by then it blows. */
    private static double nearer = 1;
    private static float yaw;
    private static float pitch;

    /** Before frame {@code frame}, or while the place loads (-1). */
    static void act(Clip clip, int frame, Play play, Player player, Air air, World world, Noises noises) {
        Film f = film(clip.name());
        if (f == null) {
            return;
        }
        air.day.hold(f.hour + (f.name.equals("flock-old") ? Math.max(0, frame) / 30.0 / com.example.abyss.world.air.Day.HOUR : 0), f.hour > 20 || f.hour < 5);
        if (frame < 0) {
            play.pit().empty();
            return;
        }
        double[] it;
        if (scenes == null) {
            scenes = new DeepScenes(world, air, player, play, noises);
            ViewCapture.View v = scenes.begins(f);
            cam = new double[]{v.x(), v.y() + Player.EYE_HEIGHT, v.z()};
            yaw = v.yaw();
            pitch = v.pitch();
            it = scenes.follows(f);
            System.arraycopy(it, 0, looks, 0, 3);
            round = Math.atan2(cam[2] - it[2], cam[0] - it[0]);
            if (f.person && scenes.feet != null) {
                player.teleport(scenes.feet[0], scenes.feet[1], scenes.feet[2]);
                player.yaw = (float) scenes.feet[3];
                player.pitch = 0;
                player.flying = player.noclip = false;
                player.setTurnsWithMoves(true);
            }
        } else {
            it = scenes.follows(f);
        }
        scenes.during(f, frame / 30.0);
        double dt = ClipRecorder.FRAME;
        if (f.off == 0) {
            double a = Math.toRadians(yaw);
            cam[0] += Math.cos(a) * dt;
            cam[2] += Math.sin(a) * dt;
            yaw += (float) (f.spin * dt);
        } else {
            for (int i = 0; i < 3; i++) {
                looks[i] += (it[i] - looks[i]) * Math.min(1, dt * (f.name.equals("flock-splits") || f.name.equals("kites-net") || f.kind.equals("STILTWALKER") ? 0.9 : f.off < 5 && f.kind.equals("NETSPINNER") ? 0.8 : 5));
            }
            round += Math.toRadians(f.spin) * dt;
            nearer = f.name.equals("flock-lands") ? Math.clamp(1 - (frame / 30.0 - 19) / 6, 0.02, 1) : 1;
            moves(world, f, dt);
            double dx = looks[0] - cam[0];
            double dy = looks[1] - cam[1];
            double dz = looks[2] - cam[2];
            yaw = (float) Math.toDegrees(Math.atan2(dz, dx));
            pitch = (float) Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
        }
        if (!f.person) {
            player.flying = player.noclip = true;
            player.vx = player.vy = player.vz = 0;
            player.teleport(cam[0], cam[1] - Player.EYE_HEIGHT, cam[2]);
            player.yaw = yaw;
            player.pitch = pitch;
        } else {
            play.own.injuries.clear();
        }
    }

    /** On to where it can see from, as near to where it wants to be as there is. */
    private static void moves(World world, Film f, double dt) {
        if (f.name.equals("flock-splits") || f.name.equals("stilt-under")) {
            return;
        }
        if (f.kind.equals("STILTWALKER") && !f.person) {
            // Somewhere from where all of its walk is seen; and then along with it, without a turn.
            if (!Double.isFinite(aside) || cam == null) {
                aside = scenes.clear(looks, f.off, f.up, f.seconds(), round);
                round = aside;
            }
            cam[0] = looks[0] + Math.cos(round) * f.off;
            cam[1] = looks[1] + scenes.over;
            cam[2] = looks[2] + Math.sin(round) * f.off;
            return;
        }
        double[] best = null;
        double turn = 0;
        search:
        for (double far : new double[]{1, 0.75, 0.5, 0.32, 0.18}) {
            for (int k = 0; k < 13; k++) {
                double by = (k + 1) / 2 * (k % 2 == 0 ? 1 : -1) * 0.22;
                for (double more : new double[]{0, 0.25, -0.2, 0.6, 1.4}) {
                    double x = looks[0] + Math.cos(round + by) * f.off * nearer * far;
                    double y = looks[1] + (f.up * far + f.off * far * more) * nearer;
                    double z = looks[2] + Math.sin(round + by) * f.off * nearer * far;
                    if (free(world, x, y, z) && scenes.sees(x, y, z, looks[0], looks[1], looks[2])) {
                        best = new double[]{x, y, z};
                        turn = by;
                        break search;
                    }
                }
            }
        }
        if (best == null) {
            return; // whoever it is about is behind something: it waits
        }
        round += turn * Math.min(1, dt * 0.8);
        // Lost out of sight for a while: there at once, rather than through a wall.
        lost = scenes.sees(cam[0], cam[1], cam[2], looks[0], looks[1], looks[2]) ? 0 : lost + dt;
        if (lost > 0.7) {
            lost = 0;
            cam = best;
            return;
        }
        double to = Math.min(1, dt * (f.off < 5 && f.kind.equals("NETSPINNER") ? 0.5 : 2.6)); // whoever twists in a net doesn't shake whoever films that
        double x = cam[0] + (best[0] - cam[0]) * to;
        double y = cam[1] + (best[1] - cam[1]) * to;
        double z = cam[2] + (best[2] - cam[2]) * to;
        if (!free(world, x, y, z)) {
            x = best[0];
            y = best[1];
            z = best[2];
        }
        cam[0] = x;
        cam[1] = y;
        cam[2] = z;
    }

    private static boolean free(World world, double x, double y, double z) {
        return !com.example.abyss.entity.Body.overlapsSolid(world, x - 0.3, y - 0.3, z - 0.3, x + 0.3, y + 0.3, z + 0.3);
    }

    /** Puts the camera where it is in such a film; false in any other. */
    static boolean sees(Clip clip, Camera camera) {
        if (film(clip.name()) == null || eyes(clip)) {
            return false;
        }
        if (cam == null) {
            camera.position.set(clip.site()[0], clip.site()[1], clip.site()[2]);
            return true;
        }
        camera.position.set((float) cam[0], (float) cam[1], (float) cam[2]);
        camera.yawDegrees = yaw;
        camera.pitchDegrees = pitch;
        return true;
    }

    /** Somebody who digs, or builds, or only stamps about. */
    static Sound noise(Film f) {
        return switch (f.name) {
            case "seamsnake" -> Sound.DIG_STONE;
            case "borers" -> Sound.PLACE_WOOD;
            default -> Sound.LAND_HARD;
        };
    }
}
