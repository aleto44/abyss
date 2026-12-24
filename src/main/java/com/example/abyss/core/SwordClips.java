package com.example.abyss.core;

import com.example.abyss.core.ClipRecorder.Clip;
import com.example.abyss.core.ClipRecorder.Step;
import com.example.abyss.entity.Player;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.play.Play;

import com.badlogic.gdx.math.Vector3;
import com.example.abyss.world.World;
import com.example.abyss.world.voxel.VoxelType;
import java.util.List;
import java.util.Optional;

/**
 * Clips of the sword ({@link ClipRecorder}): every way it can be swung, seen from beside and through the player's own eyes, and what it does to somebody and to
 * a creature. Somebody who has a mouse would flick it; here the look is moved the same way.
 */
final class SwordClips {

    static final List<String> NAMES = List.of("sword-ways", "sword-eyes", "sword-arm", "sword-leg", "sword-death", "sword-fight", "sword-cat", "sword-clash", "sword-plate", "sword-dead", "sword-axe");

    private static final float[] LEFT = {-1, 0};
    private static final float[] RIGHT = {1, 0};
    private static final float[] DOWN = {0, -1};
    private static final float[] UP = {0, 1};
    private static final float[] SLANT = {-0.7f, -0.7f};

    /** One blow: at which frame, which way the look goes (right and up; null for a stab), whether heavy, and how far to its side and up they aim, in degrees. */
    private record Blow(int frame, float[] flick, boolean heavy, float aside, float high) {
    }

    private static Blow at(int frame, float[] flick, boolean heavy, double aside, double high) {
        return new Blow(frame, flick, heavy, (float) aside, (float) high);
    }

    private SwordClips() {
    }

    static Optional<Clip> of(String name) {
        double lasts = switch (name) {
            case "sword-ways" -> 13;
            case "sword-eyes" -> 14;
            case "sword-arm", "sword-leg" -> 9;
            case "sword-death" -> 6;
            case "sword-fight" -> 11;
            case "sword-cat" -> 9;
            case "sword-clash", "sword-axe" -> 6;
            case "sword-plate" -> 4.5;
            case "sword-dead" -> 9.5;
            default -> 0;
        };
        if (lasts == 0) {
            return Optional.empty();
        }
        List<Step> script = name.equals("sword-leg") || name.equals("sword-arm") ? List.of(Step.stand(2), Step.walk(0.22f), Step.stand((float) lasts - 2.22f)) : List.of(Step.stand((float) lasts));
        Clip c = Clip.at(name, script, -440, 90, 1010, 30, -4, 1);
        return Optional.of(switch (name) {
            case "sword-ways" -> c.filmed(118, -6, 2.4f, 0);
            case "sword-arm" -> c.filmed(62, -8, 2.3f, 0);
            case "sword-plate" -> c.filmed(70, -10, 2.2f, 0);
            case "sword-leg", "sword-death" -> c.filmed(70, -12, 2.5f, 0);
            case "sword-cat" -> c.filmed(75, -16, 4.2f, 0);
            default -> c.filmed(0, 0, 0, 0); // through their own eyes, once a level place is found
        });
    }

    /** A bare floor, with nothing on it that hides anything. */
    static void prepare(Clip clip, World world) {
        if (!NAMES.contains(clip.name())) {
            return;
        }
        int x = (int) Math.floor(clip.site()[0]);
        int y = (int) clip.site()[1];
        int z = (int) Math.floor(clip.site()[2]);
        for (int dx = -9; dx <= 9; dx++) {
            for (int dz = -9; dz <= 9; dz++) {
                for (int up = 0; up < 5; up++) {
                    world.setBlock(x + dx, y + up, z + dz, VoxelType.AIR);
                }
                world.setBlock(x + dx, y - 1, z + dz, VoxelType.SAND);
            }
        }
    }

    /** The camera looks at what is between the two, and not at the player's eyes. */
    static void between(Clip clip, Vector3 eye) {
        if (NAMES.contains(clip.name())) {
            float ahead = clip.name().equals("sword-ways") ? 0.2f : 1.1f;
            double yaw = Math.toRadians(clip.site()[3]);
            eye.add((float) Math.cos(yaw) * ahead, -0.6f, (float) Math.sin(yaw) * ahead);
        }
    }

    static boolean own(Clip clip) {
        return List.of("sword-eyes", "sword-fight", "sword-axe", "sword-clash", "sword-dead").contains(clip.name());
    }

    private static List<Blow> blows(String name) {
        return switch (name) {
            case "sword-ways", "sword-eyes" -> List.of(at(25, LEFT, false, 0, 0), at(60, RIGHT, false, 0, 0), at(95, DOWN, false, 0, 0), at(130, UP, false, 0, 0), at(165, null, false, 0, 0),
                    at(200, SLANT, false, 0, 0), at(212, RIGHT, false, 0, 0), at(224, DOWN, false, 0, 0), at(265, LEFT, true, 0, 0), at(320, DOWN, true, 0, 0));
            case "sword-arm" -> List.of(at(40, RIGHT, false, 0, 0), at(85, DOWN, true, 0, 0));
            case "sword-leg" -> List.of(at(40, LEFT, false, 3, -34), at(80, LEFT, true, 4, -50));
            case "sword-death" -> List.of(at(40, null, false, 0, -14), at(80, RIGHT, true, 0, -12));
            case "sword-fight" -> List.of(at(40, LEFT, false, 0, -10), at(90, RIGHT, false, 0, -12), at(140, DOWN, false, 0, -4), at(200, LEFT, true, 0, -12));
            case "sword-cat" -> List.of();
            // On the sword they hold out, from both sides and from above.
            case "sword-clash" -> List.of(at(40, RIGHT, false, 0, -24), at(85, DOWN, false, -9, -26), at(130, RIGHT, true, 0, -26));
            case "sword-plate" -> List.of(at(40, LEFT, false, 0, -12), at(85, DOWN, true, 0, -14));
            case "sword-axe" -> List.of(at(40, DOWN, false, -12, -26), at(85, DOWN, false, 7, -14), at(130, DOWN, false, 0, -4));
            // One to kill, and then what is left.
            case "sword-dead" -> List.of(at(30, DOWN, true, 0, -10), at(110, DOWN, false, 0, 0), at(135, DOWN, true, 0, 0), at(180, DOWN, true, 0, 0), at(225, DOWN, true, 0, 0));
            default -> List.of();
        };
    }

    private static double[] foe;
    /** How many blows at the creature, and since when the next is drawn back. */
    private static int done;
    private static int held;

    static void act(Clip clip, int frame, Play play, Player player) {
        String name = clip.name();
        if (!NAMES.contains(name)) {
            return;
        }
        if (frame < 0) {
            play.own.hand = new Item(name.equals("sword-axe") ? Kind.AXE : Kind.SWORD);
            foe = null;
            done = 0;
            held = 60;
            if (name.equals("sword-cat")) {
                play.blade.holds(); // it is ready when the cat comes
            }
            return;
        }
        boolean alone = name.equals("sword-ways") || name.equals("sword-eyes");
        if (frame == 1 && !alone && !name.equals("sword-cat")) {
            String wrong = play.spar(name.equals("sword-fight") ? "fight" : name.equals("sword-plate") ? "guard" : "person", false);
            if (wrong != null) {
                throw new IllegalStateException(wrong);
            }
        }
        if (!alone && frame > 1) {
            // They keep their eyes on whoever it is.
            double[] at = play.sparring();
            if (name.equals("sword-arm") && play.elbow() != null && frame < 110) {
                at = play.elbow();
            }
            foe = at == null ? foe : at;
            if (at != null && at.length > 3 && frame < 36) { // a leg, before its middle
                foe = new double[]{at[0] + 0.5 * Math.cos(at[3]), at[1] - 0.35, at[2] + 0.5 * Math.sin(at[3])};
            }
            if (foe != null) {
                Blow next = blows(name).stream().filter(b -> b.frame + 8 > frame).findFirst().orElse(null);
                double far = Math.hypot(foe[0] - player.x, foe[2] - player.z);
                double yaw = Math.toDegrees(Math.atan2(foe[2] - player.z, foe[0] - player.x)) + (next == null ? 0 : next.aside);
                boolean spot = name.equals("sword-cat") || name.equals("sword-arm");
                double base = spot ? Math.toDegrees(Math.atan2(foe[1] + (name.equals("sword-cat") ? 0.7 : -0.1) - player.y - Player.EYE_HEIGHT, far)) : 0;
                double pitch = base + (next == null ? -14 : next.high);
                player.yaw += (float) (Math.IEEEremainder(yaw - player.yaw, 360) * 0.3);
                player.pitch += (float) ((pitch - player.pitch) * 0.2);
            }
        }
        if (name.equals("sword-dead") && foe != null && frame >= 95) {
            // Beside what lies there: at a shin, at the arm, and at the neck.
            double yaw = Math.toRadians(clip.site()[3]);
            double c = Math.cos(yaw);
            double n = Math.sin(yaw);
            if (frame == 95) {
                player.teleport(foe[0] + c * 0.3 + n * 1.15, player.y, foe[2] + n * 0.3 - c * 1.15);
            }
            double[] spot = frame < 155 ? new double[]{-0.35, 0.08} : frame < 200 ? new double[]{0.38, 0.26} : new double[]{0.68, 0};
            double dx = foe[0] + c * spot[0] + n * spot[1] - player.x;
            double dz = foe[2] + n * spot[0] - c * spot[1] - player.z;
            player.yaw = (float) Math.toDegrees(Math.atan2(dz, dx));
            player.pitch = (float) Math.toDegrees(Math.atan2(foe[1] + 0.12 - player.y - Player.EYE_HEIGHT, Math.hypot(dx, dz)));
        }
        if (name.equals("sword-cat") && frame < 28) {
            // The first goes through one of its forelegs.
            if (frame == 1) {
                play.spar("cat", true);
                double yaw = Math.toRadians(player.yaw);
                player.teleport(player.x + Math.cos(yaw) * 1.25, player.y, player.z + Math.sin(yaw) * 1.25);
            } else if (frame == 26) {
                play.blade.lets(LEFT);
                done++;
            }
        } else if (name.equals("sword-cat") && frame == 130) {
            // And another, to the end.
            play.blade.lets(null);
            player.yaw = clip.site()[3];
            play.spar("cat", true);
            double yaw = Math.toRadians(player.yaw);
            player.teleport(player.x + Math.cos(yaw) * 1.25, player.y, player.z + Math.sin(yaw) * 1.25);
            held = 150;
        } else if (name.equals("sword-cat") && foe != null) {
            // It doesn't wait for them: they strike when it comes near enough.
            if (frame == held) {
                play.blade.holds();
            } else if (frame > held + 8 && play.blade.swing().holds() && Math.hypot(foe[0] - player.x, foe[2] - player.z) < 2.2) {
                play.blade.lets(done == 2 ? DOWN : RIGHT);
                done++;
                held = frame + 24;
            }
        }
        for (Blow b : blows(name)) {
            if (frame == b.frame - (b.heavy ? 22 : 0) && b.heavy) {
                play.blade.holds();
            }
            if (frame == b.frame) {
                float[] way = b.flick == null ? null : new float[]{-b.flick[0], b.flick[1]};
                if (name.equals("sword-axe")) {
                    play.strike();
                } else if (b.heavy) {
                    play.blade.lets(way);
                } else {
                    play.blade.act(way, false);
                }
            }
            if (alone && b.flick != null && frame >= b.frame - 1 && frame < b.frame + 5) {
                player.yaw += b.flick[0] * 2;
                player.pitch += b.flick[1] * 2;
            } else if (alone && b.flick != null && frame >= b.frame + 9 && frame < b.frame + 19) {
                player.yaw -= b.flick[0] * 1.2f;
                player.pitch -= b.flick[1] * 1.2f;
            }
        }
    }
}
