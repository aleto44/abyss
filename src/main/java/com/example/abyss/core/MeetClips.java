package com.example.abyss.core;

import com.example.abyss.core.ClipRecorder.Clip;
import com.example.abyss.delve.Who.Temper;
import com.example.abyss.entity.Player;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.life.Footing;
import com.example.abyss.mob.Pit;
import com.example.abyss.play.Play;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;

/** What goes on in the clips of the other kinds of delvers, and of what they have found ({@link DelverClips}). */
final class MeetClips {

    private static double lookX;
    private static double lookY;
    private static double lookZ;
    private static boolean told;

    private MeetClips() {
    }

    /** Where the camera looks and stands, eased from frame to frame. */
    private static final double[] on = new double[3];
    private static double bearing;
    private static double off;
    private static double tilt;
    private static boolean set;
    private static double[] them;
    private static World ground;
    private static double now;

    /** Over the shoulder of one of the two, near enough to see what they do; in front of whatever stands in the way. */
    static boolean sees(Clip clip, com.badlogic.gdx.math.Vector3 eye, com.example.abyss.render.Camera camera) {
        if (!clip.filmed() || !DelverClips.ours(clip) || clip.name().startsWith("delver-robber") || them == null || ground == null) {
            return false;
        }
        boolean front = clip.name().equals("delver-false");
        boolean aside = clip.name().equals("delver-beast") || clip.name().equals("delver-two");
        double dx = them[0] - eye.x;
        double dz = them[2] - eye.z;
        double d = Math.max(0.5, Math.hypot(dx, dz));
        double part = aside ? 0.85 : front ? 0.35 : 0.62;
        double[] to = {eye.x + dx * part, eye.y - 0.35 + (them[1] + 1.2 - eye.y) * part, eye.z + dz * part};
        double way = Math.atan2(dz, dx) + (front ? Math.PI - 0.5 : aside ? 0.9 : 0.75);
        double wants = Math.min(8, front ? 2.6 + d * 0.35 : aside ? 5 : 2.6 + d * 0.42);
        if (clip.name().equals("delver-hides") || clip.name().equals("delver-lured") || clip.name().equals("delver-strikes") && d > 6) {
            // From behind whoever hides, with the other beyond.
            to = new double[]{them[0], them[1] + 1.1, them[2]};
            way = Math.atan2(-dz, -dx) + 0.45;
            wants = 4.2;
        }
        double k = set ? 0.06 : 1;
        for (int i = 0; i < 3; i++) {
            on[i] += (to[i] - on[i]) * k;
        }
        bearing = set ? bearing + Math.IEEEremainder(way - bearing, 2 * Math.PI) * 0.025 : way;
        double free = 1;
        while (free < wants && !ground.isSolidOrUnloaded((int) Math.floor(on[0] - Math.cos(bearing) * (free + 0.4)), (int) Math.floor(on[1] + 0.34 * free), (int) Math.floor(on[2] - Math.sin(bearing) * (free + 0.4)))) {
            free += 0.2;
        }
        off = set ? off + (free - off) * (free < off ? 0.3 : 0.05) : free;
        tilt = 0.34;
        set = true;
        camera.yawDegrees = (float) Math.toDegrees(bearing);
        camera.pitchDegrees = (float) -Math.toDegrees(Math.atan(tilt));
        camera.position.set((float) (on[0] - Math.cos(bearing) * off), (float) (on[1] + tilt * off), (float) (on[2] - Math.sin(bearing) * off));
        return true;
    }

    static void act(Clip clip, int frame, Play play, Player player, Air air, World world) {
        String name = clip.name();
        air.day.hold(name.equals("delver-false") ? 16 : name.equals("delver-lured") || name.equals("delver-hush") ? 21.5 : 12.5, false);
        Pit pit = play.pit();
        if (frame < 0) {
            pit.empty();
            play.own.hand = null;
            told = false;
            set = false;
            them = null;
            return;
        }
        if (name.startsWith("delver-afar")) {
            air.day.hold(name.contains("-day") ? 15 : 22, false);
            double[] to = play.others.nearest();
            if (to != null) {
                if (!name.endsWith("-over")) {
                    looks(player, to, 0.05);
                }
                if (frame > 14 * 30 && !name.endsWith("-over")) { // over to them
                    double n = Math.max(1, Math.hypot(to[0], to[2]));
                    double k = Math.min(0.02, (frame - 14 * 30) * 0.0002);
                    player.teleport(player.x + (to[0] - to[0] / n * 9 - player.x) * k, player.y + (to[1] + 5 - player.y) * k, player.z + (to[2] - to[2] / n * 9 - player.z) * k);
                }
                if (frame % 30 == 0) {
                    com.badlogic.gdx.Gdx.app.log("Clip", String.format(java.util.Locale.ROOT, "%d s: %.0f blocks off, at %.1f %.1f %.1f; near: %s, ground there %b", frame / 30,
                            Math.sqrt(Math.pow(to[0] - player.x, 2) + Math.pow(to[1] - player.y, 2) + Math.pow(to[2] - player.z, 2)), to[0], to[1], to[2], play.others.state(), com.example.abyss.delve.Legs.stand(world, to[0], to[1], to[2]) != null));
                }
            }
            return;
        }
        if (frame == 1) {
            pit.empty();
            WildClips.begins(player, world, name.equals("delver-rope") ? 0 : -14, 30);
            now = air.age();
            begins(clip, play, player, world);
            clip.site()[3] = player.yaw;
        }
        double[] at = play.others.whereIs(0);
        if (at == null) {
            return;
        }
        them = at;
        ground = world;
        String how = play.others.state().getFirst();
        if (frame % 30 == 0) {
            com.badlogic.gdx.Gdx.app.log("Clip", frame / 30 + " s: " + play.others.state());
        }
        if (name.equals("delver-false")) {
            // First they are looked at; then somebody turns away.
            if (how.contains("WAITS") && !told) {
                told = true;
                lookX = frame;
            }
            if (!told || frame < lookX + 9 * 30) {
                looks(player, at, 0.1);
            } else if (frame < lookX + 10 * 30 || !how.contains("DEMANDS") && !how.contains("fighting")) {
                double[] on = {2 * player.x - at[0], player.y, 2 * player.z - at[2]};
                if (frame < lookX + 11 * 30) {
                    looks(player, on, 0.12);
                }
            } else {
                looks(player, at, 0.12);
            }
        } else if (name.equals("delver-hides") || name.equals("delver-strikes")) {
            // They have no idea, until it is too late.
            if (how.contains("fighting")) {
                looks(player, at, 0.12);
            }
        } else if (name.equals("delver-lured")) {
            // They stand in the dark and wait who comes to the lamp they put down.
        } else if (name.equals("delver-hush")) {
            if (frame == 5 * 30) {
                play.cover();
            } else if (frame == 14 * 30) {
                double b = Math.toRadians(player.yaw) + 1.2;
                play.heard(com.example.abyss.sound.Sound.ROCK_HIT, player.x + Math.cos(b) * 16, player.y + 1, player.z + Math.sin(b) * 16, 1, 1);
            }
        } else if (name.equals("delver-wary")) {
            looks(player, at, 0.08);
            if (how.contains("MEASURES") && !told) {
                told = true;
                lookX = frame;
            }
            if (told && frame == lookX + 4 * 30) {
                play.own.hooks.add(play.own.hand);
                play.own.hand = null;
            }
        } else if (name.equals("delver-needy")) {
            looks(player, at, 0.08);
            if (frame == 12 * 30) {
                player.teleport(at[0] + (player.x - at[0]) / Math.max(1, Math.hypot(player.x - at[0], player.z - at[2])) * 2, at[1], at[2] + (player.z - at[2]) / Math.max(1, Math.hypot(player.x - at[0], player.z - at[2])) * 2);
                play.others.meets(0);
            } else if (frame == 16 * 30) {
                play.others.says(0);
            }
        } else if (name.equals("delver-rope")) {
            looks(player, new double[]{at[0], at[1] + 0.3, at[2]}, 0.12);
        } else if (name.equals("delver-news")) {
            looks(player, at, 0.2);
            if (frame == 90) {
                play.others.meets(0);
            } else if (frame == 180 || frame == 360 || frame == 540) {
                play.others.says(1);
            }
        } else if (name.equals("delver-dead")) {
            looks(player, new double[]{at[0], at[1] - 1, at[2]}, 0.3);
            if (frame == 20) {
                play.others.falls(0);
            } else if (frame == 75) {
                play.others.searched(0);
            }
        } else if (name.equals("delver-quick")) {
            looks(player, at, 0.3);
            play.own.injuries.clear(); // so that it goes on
            play.others.spares();
            play.others.weary(0, 1);
            if (play.own.hand == null) {
                play.own.hand = new Item(Kind.SWORD);
            }
            if (frame == 20) {
                play.others.provokes(0);
            }
            if (frame > 40 && Math.hypot(at[0] - player.x, at[2] - player.z) < 3.6 && frame % 36 == 0) {
                play.blade.act(new float[]{frame % 72 == 0 ? 1 : -1, 0.3f}, false);
            }
        } else if (name.startsWith("delver-away-")) {
            looks(player, at, 0.3);
            play.own.injuries.heal(9);
            if (frame == 20) {
                play.others.provokes(0);
            } else if (frame == 80) {
                play.others.weary(0, 0.2f);
            }
        } else if (name.startsWith("delver-arts-")) {
            looks(player, at, 0.3);
            if (frame == 25) {
                play.others.provokes(0);
            }
            for (var part : com.example.abyss.item.Injuries.Part.values()) {
                if (part.vital() || !name.endsWith("-edge")) { // what that takes off stays off
                    play.own.injuries.heal(part, 9); // so that there is somebody to do it to
                }
            }
        } else {
            looks(player, at, 0.1);
        }
    }

    private static void looks(Player p, double[] at, double k) {
        double away = Math.hypot(at[0] - p.x, at[2] - p.z);
        double yaw = Math.toDegrees(Math.atan2(at[2] - p.z, at[0] - p.x));
        p.yaw += (float) (Math.IEEEremainder(yaw - p.yaw, 360) * k);
        p.pitch += (float) ((Math.toDegrees(Math.atan2(at[1] + 1.2 - p.y - Player.EYE_HEIGHT, away)) - p.pitch) * k);
    }

    private static void begins(Clip clip, Play play, Player player, World world) {
        String name = clip.name();
        play.own.hooks.clear();
        play.lit("lamp");
        play.own.hand = null;
        // Out into the open.
        double best = -1;
        float way = player.yaw;
        for (int k = 0; k < 16; k++) {
            double a = Math.toRadians(player.yaw + k * 22.5);
            double y = player.y;
            double s = 1;
            for (; s < 22; s++) {
                double g = Footing.ground(world, player.x + Math.cos(a) * s, y, player.z + Math.sin(a) * s, 1, 1);
                if (Double.isNaN(g) || world.isSolidOrUnloaded((int) Math.floor(player.x + Math.cos(a) * s), (int) Math.floor(g + 1.5), (int) Math.floor(player.z + Math.sin(a) * s))) {
                    break;
                }
                y = g;
            }
            if (s > best) {
                best = s;
                way = player.yaw + k * 22.5f;
            }
        }
        player.yaw = way;
        double a = Math.toRadians(way);
        switch (name) {
            case "delver-false" -> comes(play, player, Temper.FALSE, 2, a, 7, false);
            case "delver-wary" -> {
                play.own.hand = new Item(Kind.SWORD);
                comes(play, player, Temper.WARY, 2, a, 12, false);
            }
            case "delver-needy" -> {
                play.own.bag.put(new Item(Kind.DRESSING));
                comes(play, player, Temper.NEEDY, 1, a, 11, false);
            }
            case "delver-beast" -> {
                comes(play, player, Temper.FRIEND, 3, a, 4, false);
                play.others.has(0, Kind.LAMP, Kind.BACKBONE);
                play.others.along(0);
                double[] to = com.example.abyss.delve.Legs.stand(world, player.x + Math.cos(a) * 11, player.y, player.z + Math.sin(a) * 11);
                play.pit().put("CAT", to[0], to[1], to[2], a + Math.PI, 71);
                play.pit().bold(false);
            }
            case "delver-two" -> {
                comes(play, player, Temper.ROBBER, 2, a, 7, false);
                play.others.has(0, Kind.LAMP, Kind.CLEAVER);
                comes(play, player, Temper.FRIEND, 3, a + 0.5, 5, true);
                play.others.has(1, Kind.LAMP, Kind.SPEAR);
                play.others.along(1);
                play.others.provokes(0);
            }
            case "delver-hides", "delver-strikes" -> {
                comes(play, player, Temper.ROBBER, 2, a, 15, false);
                play.others.minds(0, name.equals("delver-strikes"));
                player.yaw += 165; // they look the other way
            }
            case "delver-lured" -> {
                play.cover();
                comes(play, player, Temper.ROBBER, 2, a, 34, false);
                double[] to = com.example.abyss.delve.Legs.stand(world, player.x + Math.cos(a) * 14, player.y, player.z + Math.sin(a) * 14);
                play.lying.drop(new Item(Kind.LAMP), to[0], to[1] + 0.3, to[2], 0, 0, 0, 0, now);
                player.yaw += 165;
            }
            case "delver-hush" -> {
                play.own.hooks.add(new Item(Kind.LAMP));
                comes(play, player, Temper.FRIEND, 2, a + 2.6, 4, false);
                play.others.along(0);
            }
            case "delver-away-legs", "delver-away-springs", "delver-away-silk", "delver-quick" -> {
                Kind k = name.endsWith("springs") || name.equals("delver-quick") ? Kind.SPRING_SHINS : name.endsWith("silk") ? Kind.SPINNERET : null;
                if (!play.others.grown(k, k == null ? 2 : 4, player.x + Math.cos(a) * 4, player.y, player.z + Math.sin(a) * 4)) {
                    throw new IllegalStateException("nobody like that");
                }
                play.others.has(0, Kind.LAMP, Kind.SPEAR);
                if (name.equals("delver-quick")) {
                    play.own.hand = new Item(Kind.SWORD);
                }
            }
            case "delver-news" -> {
                if (!play.others.friend(player.x + Math.cos(a) * 4, player.y, player.z + Math.sin(a) * 4)) {
                    throw new IllegalStateException("nobody is glad of company");
                }
            }
            case "delver-dead" -> {
                comes(play, player, Temper.ROBBER, 4, a, 2.4, false);
                play.others.has(0, Kind.LAMP, Kind.SMALL_MOON, Kind.JOINT_PICK, Kind.ENDLESS_ROPE, Kind.HOUND_KNIVES, Kind.FAR_FIST, Kind.THICK_AIR);
            }
            case "delver-rope" -> cliff(play, player, world);
            default -> {
                comes(play, player, Temper.ROBBER, 3, a, 8, false);
                play.others.has(0, switch (name.substring(12)) {
                    case "crescent" -> new Kind[]{Kind.LAMP, Kind.CRESCENT, Kind.KNIFE};
                    case "line" -> new Kind[]{Kind.LAMP, Kind.GIVE_AND_TAKE, Kind.KNIFE};
                    case "whip" -> new Kind[]{Kind.LAMP, Kind.BACKBONE};
                    case "moon" -> new Kind[]{Kind.LAMP, Kind.SMALL_MOON};
                    case "downstroke" -> new Kind[]{Kind.LAMP, Kind.DOWNSTROKE};
                    case "edge" -> new Kind[]{Kind.LAMP, Kind.THIN_EDGE};
                    case "knives" -> new Kind[]{Kind.LAMP, Kind.SPEAR, Kind.HOUND_KNIVES};
                    default -> new Kind[]{Kind.LAMP, Kind.STANDING_CUT, Kind.FAR_FIST};
                });
            }
        }
    }

    private static void comes(Play play, Player player, Temper temper, int rank, double a, double far, boolean too) {
        for (int i = 0; i < 40; i++) { // or as near to that as somebody can stand
            double b = a + (i % 5 - 2) * 0.2;
            double r = far * (1 - i / 5 * 0.07);
            if (play.others.asks(temper, rank, 3, player.x + Math.cos(b) * r, player.y, player.z + Math.sin(b) * r, too)) {
                return;
            }
        }
        throw new IllegalStateException("nowhere for them to stand");
    }

    private static boolean sees(World world, double x, double y, double z, double toX, double toY, double toZ) {
        for (double k = 0; k < 1; k += 0.02) {
            if (world.isSolidOrUnloaded((int) Math.floor(x + (toX - x) * k), (int) Math.floor(y + (toY - y) * k), (int) Math.floor(z + (toZ - z) * k))) {
                return false;
            }
        }
        return true;
    }

    /** Somebody with a rope up on a ledge, and the player at the foot of it. */
    private static void cliff(Play play, Player player, World world) {
        for (double r = 4; r < 70; r += 2) {
            for (double b = 0; b < 6.28; b += 2 / r) {
                double x = Math.floor(player.x + Math.cos(b) * r) + 0.5;
                double z = Math.floor(player.z + Math.sin(b) * r) + 0.5;
                double top = Footing.ground(world, x, player.y, z, 24, 24);
                if (Double.isNaN(top)) {
                    continue;
                }
                for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    double g = Footing.ground(world, x + d[0], top, z + d[1], 0, 22);
                    double low = Footing.ground(world, x + d[0] * 9, g, z + d[1] * 9, 3, 3);
                    if (Double.isNaN(g) || top - g < 9 || Double.isNaN(low) || Double.isNaN(Footing.ground(world, x - d[0] * 2, top, z - d[1] * 2, 1, 1))
                            || !world.isSolidOrUnloaded((int) Math.floor(x), (int) Math.floor(top - 4), (int) Math.floor(z))
                            || !sees(world, x + d[0] * 9, low + 1.6, z + d[1] * 9, x + d[0], top + 1, z + d[1])) {
                        continue;
                    }
                    if (play.others.asks(Temper.FRIEND, 3, 3, x - d[0], top, z - d[1], false)) {
                        play.others.has(0, Kind.LAMP, Kind.SPEAR, Kind.ENDLESS_ROPE);
                        player.teleport(x + d[0] * 9, low + 0.02, z + d[1] * 9);
                        player.yaw = (float) Math.toDegrees(Math.atan2(-d[1], -d[0]));
                        player.pitch = 40;
                        play.others.along(0);
                        return;
                    }
                }
            }
        }
        throw new IllegalStateException("no cliff there");
    }
}
