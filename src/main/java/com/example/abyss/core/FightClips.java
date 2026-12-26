package com.example.abyss.core;

import com.example.abyss.core.ClipRecorder.Clip;
import com.example.abyss.core.ClipRecorder.Step;
import com.example.abyss.entity.Player;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.life.Weapon;
import com.example.abyss.play.Play;
import com.example.abyss.world.World;
import com.example.abyss.world.voxel.VoxelType;

import com.badlogic.gdx.math.Vector3;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Clips of everything one can fight with ({@link ClipRecorder}): {@code fight-NAME} is a weapon of {@link Weapon} on somebody, seen from beside, and
 * {@code fight-NAME-eyes} the same through the player's own eyes. Any weapon there is has its clips by its name, a new one too. Besides those there are {@link #SCENES}.
 */
final class FightClips {

    /** What happens at a frame. */
    private enum Do {QUICK, HEAVY, SHOVE, GUARD, LOWER, THROW, SHOOT, GIVE, FRESH, NEARER, BACK}

    /** @param way  to the left and up, or null for what the weapon does by itself; {@code aside} and {@code high}: where they aim, in degrees */
    private record Act(int frame, Do what, float[] way, float aside, float high) {
    }

    /**
     * @param who    whom it is tried on, as {@code /spar} has it
     * @param with   what the player holds, or null for fists
     * @param theirs what the other holds
     * @param from   where the camera stands: how far round, how high it looks, how far off
     */
    private record Scene(double lasts, String who, Kind with, Kind theirs, float[] from, List<Act> acts) {
    }

    private static final float[] LEFT = {1, 0};
    private static final float[] RIGHT = {-1, 0};
    private static final float[] DOWN = {0, -1};
    private static final float[] STAB = null;
    private static final float[] BESIDE = {68, -9, 2.5f};
    private static final float[] FAR = {75, -12, 4};

    /** What isn't about one weapon. */
    static final List<String> SCENES = List.of("fight-plate", "fight-plate-pick", "fight-plate-spear", "fight-bones", "fight-shell", "fight-shell-eyes", "fight-shell-pick", "fight-guards", "fight-parry", "fight-bites", "fight-brace", "fight-brace-eyes", "fight-shove", "fight-throws",
            "fight-throws-eyes", "fight-stone", "fight-arrows", "fight-arrows-eyes", "fight-plate-arrows", "fight-archer", "fight-axemen", "fight-spearmen", "fight-one-arm", "fight-armor", "fight-armor-eyes", "fight-armor-hammer", "fight-armor-arrows", "fight-armor-teeth", "fight-armor-look", "fight-ledge", "fight-ledge-eyes", "fight-falls-eyes", "fight-lamp", "fight-lamp-eyes", "fight-gang", "fight-gang-eyes", "fight-gives-up", "fight-gives-up-eyes", "fight-gives-up-leg", "fight-delver");

    static final String NAMES = "fight-WEAPON, fight-WEAPON-eyes (" + String.join(" ", java.util.Arrays.stream(Weapon.values()).filter(w -> w != Weapon.LUMP).map(w -> w.name().toLowerCase(Locale.ROOT)).toList()) + "), " + SCENES;

    private FightClips() {
    }

    private static Act at(int frame, Do what, float[] way, double aside, double high) {
        return new Act(frame, what, way, (float) aside, (float) high);
    }

    private static Act at(int frame, Do what) {
        return at(frame, what, null, 0, -14);
    }

    private static Weapon weapon(String name) {
        String w = name.replace("fight-", "").replace("-eyes", "").replace('-', '_').toUpperCase(Locale.ROOT);
        for (Weapon v : Weapon.values()) {
            if (v.name().equals(w)) {
                return v;
            }
        }
        return null;
    }

    private static Scene scene(String name) {
        if (!name.startsWith("fight-")) {
            return null;
        }
        return switch (name.replace("fight-armor-quilt", "fight-armor").replace("fight-armor-hide", "fight-armor")) {
            // Dents where it lands, and hurts under them.
            case "fight-plate" -> new Scene(8, "guard", Kind.HAMMER, null, new float[]{48, -8, 2.3f}, List.of(at(35, Do.QUICK, RIGHT, 0, -14), at(80, Do.QUICK, new float[]{0.6f, -0.8f}, -3, -20), at(150, Do.HEAVY, RIGHT, 2, -14)));
            case "fight-plate-pick" -> new Scene(8, "guard", Kind.PICK, null, new float[]{48, -8, 2.3f}, List.of(at(35, Do.QUICK, new float[]{0.4f, -0.9f}, 0, -16), at(110, Do.HEAVY, new float[]{0.3f, -0.95f}, 4, -14)));
            case "fight-plate-spear" -> new Scene(6, "guard", Kind.SPEAR, null, new float[]{48, -8, 2.3f}, List.of(at(35, Do.QUICK, STAB, 0, -14), at(100, Do.HEAVY, STAB, 0, -30)));
            // An arm, and then a leg from under them.
            case "fight-bones" -> new Scene(9, "person", Kind.HAMMER, null, BESIDE, List.of(at(35, Do.HEAVY, RIGHT, 11, -16), at(130, Do.HEAVY, RIGHT, 4, -42)));
            // In a pen, and after it until it is done for: only then does it lie still enough for the cracks to be seen.
            case "fight-shell", "fight-shell-eyes", "fight-shell-pick" -> new Scene(10, "crab", name.endsWith("pick") ? Kind.PICK : Kind.HAMMER, null, new float[]{70, -26, 2.2f}, List.of(at(5, Do.NEARER), at(30, Do.QUICK, DOWN, 0, 0), at(62, Do.NEARER), at(70, Do.HEAVY, RIGHT, 0, -16),
                    at(112, Do.NEARER), at(118, Do.HEAVY, LEFT, 0, -18), at(160, Do.NEARER), at(166, Do.HEAVY, RIGHT, 0, -18), at(206, Do.NEARER), at(214, Do.HEAVY, DOWN, 6, -18), at(250, Do.NEARER)));
            case "fight-guards" -> new Scene(12, "guards", Kind.SWORD, Kind.STAFF, BESIDE, List.of(at(30, Do.GUARD), at(190, Do.LOWER), at(215, Do.QUICK, LEFT, 0, -12), at(270, Do.HEAVY, RIGHT, 0, -12)));
            case "fight-parry" -> new Scene(9, "fight", Kind.STAFF, Kind.SWORD, new float[]{112, -10, 3.2f}, List.of(at(20, Do.GUARD)));
            case "fight-bites" -> new Scene(10, "cat", Kind.STAFF, null, FAR, List.of(at(4, Do.GUARD)));
            case "fight-brace", "fight-brace-eyes" -> new Scene(12, "oxen", Kind.SPEAR, null, new float[]{60, -12, 5}, List.of(at(4, Do.GUARD)));
            case "fight-shove" -> new Scene(7, "person", null, null, BESIDE, List.of(at(35, Do.SHOVE, null, 0, -8), at(100, Do.NEARER), at(120, Do.SHOVE, null, 0, -8)));
            case "fight-throws", "fight-throws-eyes" -> new Scene(12, "person", Kind.SPEAR, null, new float[]{75, -8, 5.2f}, List.of(at(5, Do.BACK), at(45, Do.THROW, null, 0, -4), at(110, Do.GIVE, null, 0, -4), at(140, Do.THROW, null, 0, -3), at(205, Do.FRESH, null, 0, -4), at(208, Do.GIVE, null, 0, -4), at(240, Do.THROW, null, 0, -3)));
            case "fight-stone" -> new Scene(5, "person", null, null, new float[]{75, -8, 5}, List.of(at(5, Do.BACK), at(45, Do.THROW, null, 0, 1)));
            // Seen from beside whoever is shot at; fight-bow is the same from further off.
            case "fight-arrows", "fight-arrows-eyes", "fight-bow", "fight-bow-eyes" -> new Scene(12, "person", Kind.BOW, null, name.startsWith("fight-bow") ? new float[]{75, -8, 5} : new float[]{50, -6, 3}, List.of(at(5, Do.BACK), at(75, Do.SHOOT, null, 0, -5.5), at(145, Do.SHOOT, null, 1.6, -13), at(215, Do.SHOOT, null, 0, 1), at(290, Do.SHOOT, null, 0, -5)));
            case "fight-plate-arrows" -> new Scene(9, "guard", Kind.BOW, null, new float[]{50, -6, 3}, List.of(at(5, Do.BACK), at(75, Do.SHOOT, null, 0, -5.5), at(145, Do.SHOOT, null, 0, -15), at(215, Do.SHOOT, null, 0, 1)));
            case "fight-archer" -> new Scene(9, "fight", Kind.SWORD, Kind.BOW, new float[]{75, -8, 5}, List.of(at(5, Do.BACK)));
            case "fight-axemen" -> new Scene(10, "fight", Kind.SWORD, Kind.AXE, BESIDE, List.of());
            case "fight-spearmen" -> new Scene(10, "guards", Kind.SWORD, Kind.SPEAR, BESIDE, List.of());
            case "fight-one-arm" -> new Scene(7, "person", Kind.KNIFE, null, BESIDE, List.of(at(45, Do.QUICK, LEFT, 0, -14), at(110, Do.HEAVY, STAB, 0, -14)));
            // They wear iron, and stand there while others try it. With -quilt or -hide in the name it is a quilted coat or boiled hide.
            case "fight-armor", "fight-armor-eyes" -> new Scene(10, "fight", Kind.SWORD, Kind.SWORD, new float[]{75, -8, 2.6f}, List.of(at(230, Do.HEAVY, RIGHT, 0, -12)));
            case "fight-armor-hammer" -> new Scene(9, "fight", Kind.SWORD, Kind.HAMMER, new float[]{75, -8, 2.6f}, List.of());
            case "fight-armor-arrows" -> new Scene(9, "fight", Kind.SWORD, Kind.BOW, new float[]{75, -8, 5}, List.of(at(5, Do.BACK)));
            case "fight-armor-teeth" -> new Scene(9, "cat", Kind.SWORD, null, FAR, List.of(at(4, Do.GUARD), at(6, Do.LOWER)));
            // Seen from the front, the side and behind, new and marked by blows.
            case "fight-armor-look", "fight-armor-look-beaten" -> new Scene(3, "none", null, null, new float[]{150, -4, 1.7f}, List.of());
            case "fight-armor-side", "fight-armor-side-beaten" -> new Scene(1, "none", null, null, new float[]{80, -4, 1.7f}, List.of());
            case "fight-armor-back", "fight-armor-back-beaten" -> new Scene(1, "none", null, null, new float[]{-25, -10, 1.7f}, List.of());
            // People who think: a drop behind whoever plays, a lamp in the dark, three at one, enough of it, and one who has learned to roll.
            case "fight-ledge", "fight-ledge-eyes" -> new Scene(9, "fight", Kind.SWORD, Kind.AXE, new float[]{38, -12, 5.6f}, List.of());
            // Somebody else comes down from high up; whoever films it goes along beside them.
            case "fight-falls-eyes" -> new Scene(12, "delver", null, Kind.KNIFE, BESIDE, List.of());
            case "fight-lamp", "fight-lamp-eyes" -> new Scene(12, "fight", Kind.SWORD, Kind.SWORD, new float[]{75, -10, 3.6f}, List.of());
            case "fight-gang", "fight-gang-eyes" -> new Scene(14, "gang", Kind.SWORD, Kind.AXE, new float[]{75, -24, 6}, List.of(at(90, Do.QUICK, LEFT, 0, -12), at(200, Do.HEAVY, RIGHT, 0, -12)));
            case "fight-gives-up", "fight-gives-up-eyes" -> new Scene(9, "fight", Kind.STAFF, Kind.AXE, new float[]{70, -8, 3.2f}, List.of(at(50, Do.QUICK, LEFT, 0, -14), at(80, Do.QUICK, STAB, 0, -14), at(110, Do.QUICK, LEFT, 0, -14), at(140, Do.QUICK, STAB, 0, -14), at(170, Do.QUICK, LEFT, 0, -14)));
            case "fight-gives-up-leg" -> new Scene(8, "fight", Kind.AXE, Kind.SWORD, new float[]{70, -8, 3.2f}, List.of(at(50, Do.HEAVY, LEFT, 0, -44)));
            case "fight-delver" -> new Scene(14, "delver", Kind.SWORD, Kind.JOINT_PICK, new float[]{75, -12, 4.4f}, List.of(at(60, Do.QUICK, LEFT, 0, -12), at(110, Do.QUICK, RIGHT, 0, -12), at(160, Do.HEAVY, LEFT, 0, -12), at(230, Do.QUICK, LEFT, 0, -12), at(280, Do.QUICK, RIGHT, 0, -12), at(340, Do.QUICK, LEFT, 0, -12)));
            default -> {
                Weapon w = weapon(name);
                yield w == null ? null : new Scene(10, "person", w.kind, null, BESIDE, List.of(at(30, Do.QUICK, w.first(), 0, -13), at(75, Do.QUICK, LEFT, 0, -12), at(115, Do.QUICK, DOWN, 0, -5), at(150, Do.FRESH), at(200, Do.HEAVY, w == Weapon.SPEAR ? STAB : RIGHT, 0, -13), at(235, Do.FRESH), at(270, Do.HEAVY, DOWN, 0, -5)));
            }
        };
    }

    private static boolean ours(Clip clip) {
        return scene(clip.name()) != null;
    }

    static Optional<Clip> of(String name) {
        Scene s = scene(name);
        if (s == null) {
            return Optional.empty();
        }
        Clip c = Clip.at(name, List.of(Step.stand((float) s.lasts)), -440, 90, 1010, s.who.equals("none") ? 200 : 30, -4, 1);
        return Optional.of(name.endsWith("-eyes") ? c.filmed(0, 0, 0, 0) : c.filmed(s.from[0], s.from[1], s.from[2], 0));
    }

    /** A bare floor, with nothing on it that hides anything. */
    static void prepare(Clip clip, World world) {
        if (!ours(clip)) {
            return;
        }
        int x = (int) Math.floor(clip.site()[0]);
        int y = (int) clip.site()[1];
        int z = (int) Math.floor(clip.site()[2]);
        int ax = (int) Math.round(Math.cos(Math.toRadians(clip.site()[3])) * 2);
        int az = (int) Math.round(Math.sin(Math.toRadians(clip.site()[3])) * 2);
        boolean ledge = clip.name().startsWith("fight-ledge");
        for (int dx = -14; dx <= 14; dx++) {
            for (int dz = -14; dz <= 14; dz++) {
                for (int up = 0; up < 6; up++) {
                    world.setBlock(x + dx, y + up, z + dz, VoxelType.AIR);
                }
                world.setBlock(x + dx, y - 1, z + dz, ledge ? VoxelType.SANDSTONE : VoxelType.SAND);
                if (ledge) {
                    boolean gone = dx * ax + dz * az < -3; // a step and a half behind them
                    for (int down = 1; down < 7; down++) {
                        world.setBlock(x + dx, y - down, z + dz, down == 6 ? VoxelType.SAND : gone ? VoxelType.AIR : VoxelType.SANDSTONE);
                    }
                }
                if (clip.name().startsWith("fight-shell") && Math.max(Math.abs(dx - ax), Math.abs(dz - az)) == 4) {
                    for (int up = 0; up < 2; up++) {
                        world.setBlock(x + dx, y + up, z + dz, VoxelType.SANDSTONE); // it would be gone after the first blow
                    }
                }
            }
        }
    }

    static void between(Clip clip, Vector3 eye) {
        if (ours(clip) && !own(clip)) {
            Scene s = scene(clip.name());
            if (s.who.equals("none")) {
                return;
            }
            float ahead = clip.name().contains("arrows") ? 4 : s.from[2] > 4.5f ? 2.6f : s.from[2] > 3 ? 1.8f : clip.name().startsWith("fight-plate") ? 1.2f : 1.1f;
            double yaw = Math.toRadians(clip.site()[3]);
            eye.add((float) Math.cos(yaw) * ahead, -0.6f, (float) Math.sin(yaw) * ahead);
        }
    }

    static boolean own(Clip clip) {
        return ours(clip) && clip.name().endsWith("-eyes");
    }

    private static double[] foe;
    /** Kinds that are thrown after the first, one after the other. */
    private static final Kind[] THROWN = {Kind.KNIFE, Kind.AXE};
    private static int thrown;

    static void act(Clip clip, int frame, Play play, Player player, com.example.abyss.world.air.Air air) {
        Scene s = scene(clip.name());
        if (s == null) {
            return;
        }
        if (frame < 0) {
            play.own.hand = s.with == null ? null : new Item(s.with);
            if (s.with == Kind.BOW) {
                play.own.take(new Item(Kind.ARROW, 20, ""));
            }
            if (clip.name().equals("fight-one-arm")) {
                play.own.injuries.lose(com.example.abyss.item.Injuries.Part.RIGHT_ARM);
            }
            if (clip.name().startsWith("fight-armor")) {
                Item worn = new Item(clip.name().contains("-quilt") ? Kind.QUILT : clip.name().contains("-hide") ? Kind.BOILED : Kind.PLATES);
                for (int i = 0; i < 4 && clip.name().endsWith("beaten"); i++) {
                    worn = worn.marked(i, i < 2 ? 0.9f : 0.6f);
                }
                play.own.clothe(worn);
            }
            if (clip.name().startsWith("fight-lamp")) {
                play.own.hooks.add(new Item(Kind.LAMP));
                air.day.set(23, air.age());
            }
            foe = null;
            thrown = 0;
            return;
        }
        double yaw0 = Math.toRadians(clip.site()[3]);
        if (frame == 1) {
            fresh(play, s);
        }
        Act next = s.acts.stream().filter(a -> a.frame + 8 > frame && a.what != Do.FRESH && a.what != Do.GIVE).findFirst().orElse(null);
        double[] at = play.sparring();
        foe = at == null ? foe : at;
        if (clip.name().equals("fight-falls-eyes")) {
            if (frame == 20) {
                play.hurls(78);
            }
            if (foe != null && frame > 20) {
                double a = yaw0 + 0.6;
                double wants = Math.max(foe[1] + 0.4, clip.site()[1] + 1.2);
                player.flying = player.noclip = true;
                player.vx = player.vy = player.vz = 0;
                player.teleport(foe[0] + Math.cos(a) * 4.2, wants, foe[2] + Math.sin(a) * 4.2);
                player.yaw = (float) Math.toDegrees(a + Math.PI);
                player.pitch = (float) Math.toDegrees(Math.atan2(foe[1] + 0.7 - wants - Player.EYE_HEIGHT, 4.2));
            }
            return;
        }
        if (foe != null && frame > 1) {
            double far = Math.hypot(foe[0] - player.x, foe[2] - player.z);
            double yaw = Math.toDegrees(Math.atan2(foe[2] - player.z, foe[0] - player.x)) + (next == null ? 0 : next.aside);
            boolean beast = !s.who.equals("person") && !s.who.equals("fight") && !s.who.equals("gang") && !s.who.equals("delver") && !s.who.startsWith("guard");
            double pitch = beast ? Math.toDegrees(Math.atan2(foe[1] + 0.9 - player.y - Player.EYE_HEIGHT, far)) + (next == null ? 0 : next.high) : next == null ? -12 : next.high;
            player.yaw += (float) (Math.IEEEremainder(yaw - player.yaw, 360) * 0.3);
            player.pitch += (float) ((pitch - player.pitch) * 0.2);
        }
        for (Act a : s.acts) {
            boolean now = frame == a.frame && !play.spared();
            switch (a.what) {
                case QUICK -> {
                    if (now) {
                        play.blade.act(a.way, false);
                    }
                }
                case HEAVY -> {
                    if (frame == a.frame - 22) {
                        play.blade.holds();
                    } else if (now) {
                        play.blade.lets(a.way);
                    }
                }
                case SHOVE -> {
                    if (now) {
                        play.shoves();
                    }
                }
                case GUARD -> {
                    if (now) {
                        play.blade.keeps(true);
                    }
                }
                case LOWER -> {
                    if (now) {
                        play.blade.keeps(false);
                    }
                }
                case THROW -> {
                    if (frame == a.frame - 25) {
                        play.aiming.raise();
                    } else if (now) {
                        play.aiming.throwing();
                    }
                }
                case SHOOT -> {
                    if (frame == a.frame - 45) {
                        play.press(true);
                    } else if (now) {
                        play.press(false);
                    }
                }
                case GIVE -> {
                    if (now && thrown < THROWN.length) {
                        play.own.hand = new Item(THROWN[thrown++]);
                    }
                }
                case FRESH -> {
                    if (now) {
                        player.teleport(clip.site()[0], player.y, clip.site()[2]);
                        player.yaw = clip.site()[3];
                        fresh(play, s);
                        if (s.acts.stream().anyMatch(b -> b.what == Do.BACK)) {
                            player.teleport(player.x - Math.cos(yaw0) * 3, player.y, player.z - Math.sin(yaw0) * 3);
                        }
                    }
                }
                case NEARER -> {
                    if (now && foe != null) {
                        double d = Math.hypot(foe[0] - player.x, foe[2] - player.z);
                        double by = Math.max(0, d - (foe.length > 3 ? 1.9 : 1.2)) / d;
                        player.teleport(player.x + (foe[0] - player.x) * by, player.y, player.z + (foe[2] - player.z) * by);
                    }
                }
                case BACK -> {
                    if (now) {
                        player.teleport(player.x - Math.cos(yaw0) * 3, player.y, player.z - Math.sin(yaw0) * 3);
                    }
                }
            }
        }
    }

    private static void fresh(Play play, Scene s) {
        boolean still = s.acts.stream().noneMatch(a -> a.what == Do.GUARD);
        String wrong = play.spar(s.who, still, s.theirs);
        if (wrong != null) {
            throw new IllegalStateException(wrong);
        }
        if (!still && play.pit() != null) {
            double yaw = Math.toRadians(play.player().yaw);
            play.pit().alone(play.player().x + Math.cos(yaw) * 6, play.player().z + Math.sin(yaw) * 6); // two would come from two sides
        }
    }
}
