package com.example.abyss.core;

import com.badlogic.gdx.math.Vector3;
import com.example.abyss.core.ClipRecorder.Clip;
import com.example.abyss.core.ClipRecorder.Step;
import com.example.abyss.entity.Player;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.play.Play;
import com.example.abyss.world.World;
import com.example.abyss.world.voxel.VoxelType;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Clips of what artifacts do besides hitting ({@link ClipRecorder}), played with the buttons a player has: {@code art-NAME} seen from beside,
 * {@code art-NAME-eyes} through the player's own eyes and {@code art-NAME-behind} with the game's own camera behind them, both with the ring on the screen.
 * With {@code -low} after the scene's name they squat all the while, and with {@code -jump} they jump again and again, whatever they are at: {@code art-moon-low-eyes}.
 * {@link #ALL} has them; a new one is a line there.
 */
final class ArtClips {

    /** @param from where the camera stands: how far round, how high it looks, how far off, how far ahead of the player it is about */
    record Scene(double lasts, Kind hand, float[] from, Built built, Script script) {
    }

    /** Puts up what is needed before it begins. */
    interface Built {
        void up(Site s);
    }

    /** What is done in a frame. */
    interface Script {
        void at(Hands h);
    }

    /** Blocks by how far ahead they are, and how far to the right. */
    record Site(World world, int x, int y, int z, int ax, int az) {

        void set(int ahead, int right, int up, VoxelType t) {
            world.setBlock(x + ax * ahead - az * right, y + up, z + az * ahead + ax * right, t);
        }

        void box(int a0, int r0, int u0, int a1, int r1, int u1, VoxelType t) {
            for (int a = a0; a <= a1; a++) {
                for (int r = r0; r <= r1; r++) {
                    for (int u = u0; u <= u1; u++) {
                        set(a, r, u, t);
                    }
                }
            }
        }
    }

    /** The player's hands and eyes, frame by frame. */
    static final class Hands {
        /** What is pressed to get about. */
        final com.example.abyss.entity.PlayerInput keys = new com.example.abyss.entity.PlayerInput();
        /** How soon the camera comes after them. */
        double follows = 0.12;
        final Play play;
        final Player player;
        final Clip clip;
        int frame;
        /** For how many frames more they hold it up. */
        int up;
        double[] foe;

        Hands(Clip clip, Play play, Player player) {
            this.clip = clip;
            this.play = play;
            this.player = player;
        }

        boolean on(int f) {
            return frame == f;
        }

        boolean from(int f, int to) {
            return frame >= f && frame < to;
        }

        /** They turn to look so far to the right of where they began to, and so far up. */
        void look(double right, double up) {
            player.yaw += (float) (Math.IEEEremainder(clip.site()[3] + right - player.yaw, 360) * 0.22);
            player.pitch += (float) ((up - player.pitch) * 0.22);
        }

        /** At whoever they fight, so far beside and above the middle of them. */
        void eye(double right, double up) {
            double[] at = play.sparring();
            foe = at == null ? foe : at;
            if (foe == null) {
                look(right, up);
                return;
            }
            double far = Math.hypot(foe[0] - player.x, foe[2] - player.z);
            double yaw = Math.toDegrees(Math.atan2(foe[2] - player.z, foe[0] - player.x)) + right;
            double pitch = Math.toDegrees(Math.atan2(foe[1] + 1.0 - player.y - player.eyes(), far)) + up;
            player.yaw += (float) (Math.IEEEremainder(yaw - player.yaw, 360) * 0.3);
            player.pitch += (float) ((pitch - player.pitch) * 0.25);
        }

        /** The left button goes down at a frame, and up at another. */
        void left(int down, int up) {
            if (on(down)) {
                play.press(true);
            }
            if (on(up)) {
                play.press(false);
            }
        }

        /** The same with a flick as it goes up. */
        void left(int down, int up, float[] way) {
            if (on(down)) {
                play.press(true);
            }
            if (on(up)) {
                play.blade.lets(way);
                play.press(false);
            }
        }

        void quick(int f, float[] way) {
            if (on(f)) {
                play.blade.act(way, false);
            }
        }

        /** The right button, held from one frame to another. */
        void right(int down, int up) {
            if (from(down, up)) {
                double yaw = Math.toRadians(player.yaw);
                double pitch = Math.toRadians(player.pitch);
                play.use(true, frame == down, player.x, player.y + player.eyes(), player.z, (float) (Math.cos(pitch) * Math.cos(yaw)), (float) Math.sin(pitch), (float) (Math.cos(pitch) * Math.sin(yaw)), 1 / 30f);
            } else if (frame == up) {
                play.use(false, false, player.x, player.y + player.eyes(), player.z, 1, 0, 0, 1 / 30f);
            }
        }

        void has(Kind k) {
            play.own.hand = k == null ? null : new Item(k);
        }

        void spar(String who, boolean still, Kind theirs) {
            String wrong = play.spar(who, still, theirs);
            if (wrong != null) {
                throw new IllegalStateException(wrong);
            }
        }

        /** Straight before whoever stands there, so far off, looking along the scene. */
        void before(double by) {
            double[] at = play.sparring();
            if (at != null) {
                double yaw = Math.toRadians(clip.site()[3]);
                player.teleport(at[0] - Math.cos(yaw) * by, player.y, at[2] - Math.sin(yaw) * by);
            }
        }

        /** Somebody stands there and lets it happen, and they go so far back from them. */
        void apart(double by, String who) {
            if (on(1)) {
                spar(who, true, null);
            }
            if (on(2)) {
                back(by);
            }
        }

        /** They stand square before the side of a creature, so far off its middle, and it is where the scene is. */
        void beside(double off) {
            double[] at = play.sparring();
            if (at.length < 4) {
                before(off);
                return;
            }
            foe = at;
            player.teleport(at[0] + Math.sin(at[3]) * off, player.y, at[2] - Math.cos(at[3]) * off);
            player.yaw = (float) Math.toDegrees(at[3]) + 90;
            clip.site()[0] = (float) player.x;
            clip.site()[2] = (float) player.z;
            clip.site()[3] = player.yaw;
        }

        /** From a frame on it is in their hand, or nothing is. */
        void gives(int f, Kind k) {
            if (on(f)) {
                play.own.hand = k == null ? null : new Item(k);
            }
        }

        /** They have had it in them long enough. */
        void grows(Kind k) {
            if (on(1)) {
                play.own.putOn(k, -1e6);
                play.own.gift = k;
            }
        }

        /** They begin so high up. */
        void up(double by) {
            player.teleport(player.x, player.y + by, player.z);
            player.onGround = false;
        }

        /** The left button is clicked: down at one frame, up at a later one. */
        void quickly(boolean down) {
            play.press(down);
        }

        /** The key for what has grown in goes down at a frame, and up at another. */
        void gift(int down, int up) {
            if (on(down)) {
                double yaw = Math.toRadians(player.yaw);
                double pitch = Math.toRadians(player.pitch);
                play.gift(player.x, player.y + player.eyes(), player.z, (float) (Math.cos(pitch) * Math.cos(yaw)), (float) Math.sin(pitch), (float) (Math.cos(pitch) * Math.sin(yaw)));
            }
            if (from(down, up)) {
                play.holds();
            }
            if (on(up)) {
                play.grown.key(false);
            }
        }

        /** They take what they look at. */
        void takes() {
            double yaw = Math.toRadians(player.yaw);
            double pitch = Math.toRadians(player.pitch);
            play.look(player.x, player.y + player.eyes(), player.z, (float) (Math.cos(pitch) * Math.cos(yaw)), (float) Math.sin(pitch), (float) (Math.cos(pitch) * Math.sin(yaw)));
            play.interact();
        }

        /** They stand so far back from where they began. */
        void back(double by) {
            double yaw = Math.toRadians(clip.site()[3]);
            player.teleport(clip.site()[0] - Math.cos(yaw) * by, player.y, clip.site()[2] - Math.sin(yaw) * by);
        }
    }

    private static final float[] LEFT = {1, 0};
    private static final float[] RIGHT = {-1, 0};
    private static final float[] DOWN = {0, -1};
    private static final float[] SLANT = {-0.8f, -0.6f};
    /** Which way they look, in degrees: so that the morning's sun is behind the camera, which is on their left. */
    private static final int AHEAD = 90;
    private static final float[] BESIDE = {68, -9, 3.2f, 1.2f};
    /** Near enough to see what every limb does. */
    private static final float[] CLOSE = {84, -9, 3.3f, -0.4f};
    private static final float[] FAR = {80, -8, 5, -1};
    private static final Built BARE = s -> { };

    private static final Map<String, Scene> ALL = new TreeMap<>();

    static {
        ArtMoves.into(ALL);
        // It goes through whatever there is.
        ALL.put("thin-wall", new Scene(9, Kind.THIN_EDGE, new float[]{38, -12, 3.2f, 0.9f}, s -> {
            s.box(1, -4, 0, 4, -1, 3, VoxelType.STONE);
            s.box(1, 0, 0, 1, 0, 3, VoxelType.STONE); // a pillar, that falls
            s.box(1, 1, 0, 4, 4, 3, VoxelType.SANDSTONE);
        }, h -> {
            if (h.on(1)) {
                h.back(0.7);
            }
            h.look(h.frame < 90 ? 34 : h.frame < 165 ? -34 : 0, h.frame < 165 ? -4 : -10);
            h.quick(35, SLANT);
            h.quick(70, LEFT);
            h.quick(110, LEFT);
            h.quick(145, DOWN);
            h.quick(195, RIGHT);
        }));
        ALL.put("thin-tree", new Scene(9, Kind.THIN_EDGE, new float[]{68, -3, 10, 3.5f}, s -> {
            s.box(1, 0, 0, 1, 0, 6, VoxelType.WOOD);
            for (int a = -2; a <= 2; a++) {
                for (int r = -2; r <= 2; r++) {
                    for (int u = 5; u <= 8; u++) {
                        if ((a != 0 || r != 0 || u > 6) && a * a + r * r + (u - 6.5) * (u - 6.5) < 6.5) {
                            s.world.setBlock(s.x + s.ax + a, s.y + u, s.z + s.az + r, VoxelType.LEAVES);
                        }
                    }
                }
            }
        }, h -> {
            if (h.on(1)) {
                h.back(0.7);
            }
            h.look(0, -14);
            h.quick(45, RIGHT);
        }));
        ALL.put("thin-parry", new Scene(8, Kind.THIN_EDGE, BESIDE, BARE, h -> {
            if (h.on(1)) {
                h.spar("guards", false, Kind.SWORD);
            }
            h.eye(0, 2);
            h.quick(50, LEFT);
            h.quick(95, RIGHT);
            h.quick(140, SLANT);
        }));
        ALL.put("thin-plate", new Scene(7, Kind.THIN_EDGE, BESIDE, BARE, h -> {
            if (h.on(1)) {
                h.spar("guard", true, Kind.STAFF);
            }
            h.eye(0, h.frame < 100 ? 0 : -14);
            h.quick(40, LEFT);
            h.quick(80, RIGHT);
            h.quick(125, LEFT);
        }));
        ALL.put("thin-ox", new Scene(8, Kind.THIN_EDGE, new float[]{60, -10, 4.6f, 1}, BARE, h -> {
            if (h.on(1)) {
                h.spar("ox", true, null);
            }
            if (h.on(2)) {
                h.beside(1.75);
            }
            h.eye(26, h.frame < 80 ? -26 : -14); // a foreleg first, and then the neck
            h.quick(50, LEFT);
            h.quick(100, DOWN);
        }));
        // Knives that float about, and go for whoever one fights.
        ALL.put("knives", new Scene(16, Kind.HOUND_KNIVES, new float[]{62, -6, 3.3f, 1}, BARE, h -> {
            if (h.on(1)) {
                h.play.own.hand = new Item(Kind.HOUND_KNIVES, 4, "");
            }
            h.right(20, 22);
            h.right(40, 42);
            h.right(60, 62);
            if (h.on(85)) {
                h.spar("fight", false, Kind.SWORD);
            }
            if (h.on(87)) {
                h.back(2.4); // out of arm's reach, where they point and don't strike as well
            }
            if (h.on(90)) {
                h.has(null);
            }
            if (h.frame > 85) {
                h.eye(0, 0);
            } else {
                h.look(0, -2);
            }
            h.left(120, 123);
            h.left(330, 358);
            h.left(390, 460);
        }));
        ALL.put("moon", new Scene(12, Kind.SMALL_MOON, new float[]{80, -10, 4.2f, -0.6f}, BARE, h -> {
            h.apart(5, "person");
            h.eye(0, h.frame < 200 ? 0 : 2);
            h.left(40, 130);
            h.left(230, 236);
        }));
        ALL.put("crescent", new Scene(10, Kind.CRESCENT, CLOSE, BARE, h -> {
            h.apart(5, "person");
            h.eye(0, 0);
            h.left(40, 70, LEFT);
            h.left(170, 200, RIGHT);
        }));
        ALL.put("harpoon", new Scene(12, Kind.GIVE_AND_TAKE, CLOSE, BARE, h -> {
            h.apart(5, "person");
            h.eye(0, 0);
            h.left(40, 75, null);
            h.left(120, 200);
            h.right(225, 227); // wrenches it out, and it is in the hand again
            h.quick(285, LEFT);
        }));
        // What is too heavy to come has them come to it.
        ALL.put("harpoon-wall", new Scene(8, Kind.GIVE_AND_TAKE, new float[]{84, -2, 4.6f, 0.5f}, s -> s.box(13, -3, 0, 16, 3, 7, VoxelType.STONE), h -> {
            if (h.on(1)) {
                h.back(2);
            }
            h.follows = 0.3;
            h.look(0, 22);
            h.left(35, 70, null);
            h.left(105, 190);
        }));
        ALL.put("whip", new Scene(10, Kind.BACKBONE, new float[]{78, -8, 4.2f, -0.2f}, BARE, h -> {
            h.apart(2.6, "person");
            h.eye(0, 0);
            if (h.on(10)) {
                h.play.arts.covers();
            }
            h.left(40, 65, LEFT);
            h.left(120, 145, RIGHT);
            h.left(200, 225, DOWN);
        }));
        ALL.put("backbone", new Scene(24, Kind.BACKBONE, new float[]{-62, -4, 1.7f, 0.1f}, BARE, h -> {
            h.look(0, -2);
            if (h.on(40) || h.on(340) || h.on(400) || h.on(640)) {
                h.play.arts.covers();
            }
            if (h.on(70)) {
                h.play.arts.coils.winds(true);
            }
            if (h.on(405)) {
                h.play.arts.coils.winds(false);
            }
            h.left(575, 578, LEFT);
        }));
        ALL.put("last-word", new Scene(14, Kind.LAST_WORD, new float[]{72, -9, 9.5f, 5}, s -> s.box(10, -7, 0, 12, 7, 5, VoxelType.STONE), h -> {
            if (h.on(1)) {
                h.spar("ox", true, null);
                h.before(5);
            }
            h.look(0, 0);
            h.left(50, 160);
        }));
        ALL.put("hammer", new Scene(11, Kind.PATIENT_HAMMER, BESIDE, s -> s.box(2, 2, 0, 3, 3, 2, VoxelType.STONE), h -> {
            if (h.on(1)) {
                h.spar("person", true, null);
            }
            h.eye(0, h.frame < 140 ? 4 : -4);
            h.quick(35, LEFT);
            h.quick(75, RIGHT);
            h.quick(115, DOWN);
            h.left(175, 225);
        }));
        ALL.put("fist", new Scene(9, Kind.FAR_FIST, CLOSE, s -> s.box(4, 2, 0, 5, 4, 3, VoxelType.STONE), h -> {
            h.apart(5, "person");
            if (h.frame < 130) {
                h.eye(0, 0);
            } else {
                h.look(21, 0);
            }
            h.left(40, 65, LEFT);
            h.left(160, 185, DOWN);
        }));
        // Falling free, upright for what the hands have to do, flat on the air again, and the ground.
        ALL.put("fall", new Scene(10, Kind.SWORD, new float[]{66, -6, 3.6f, 0}, BARE, h -> {
            falls(h, 330);
            h.quick(105, LEFT);
            h.quick(122, RIGHT);
        }));
        ALL.put("fall-harpoon", new Scene(10, Kind.GIVE_AND_TAKE, new float[]{66, -6, 3.6f, 0}, BARE, h -> {
            falls(h, 330);
            h.left(80, 105, null);
            h.right(135, 137);
        }));
        ALL.put("fall-grapnel", new Scene(10, Kind.GRAPNEL, new float[]{66, -6, 3.6f, 0}, BARE, h -> {
            falls(h, 330);
            h.right(80, 125);
        }));
        ALL.put("standing", new Scene(11, Kind.STANDING_CUT, BESIDE, BARE, h -> {
            h.look(0, -14);
            h.quick(35, LEFT);
            h.quick(70, DOWN);
            if (h.on(100)) {
                h.back(-3);
                h.spar("fight", false, Kind.SWORD); // beyond it, and has to come through
                h.back(1.6);
            }
        }));
        ALL.put("light", new Scene(10, Kind.FIRST_LIGHT, BESIDE, s -> s.box(2, 2, 0, 2, 3, 2, VoxelType.TIMBER), h -> {
            if (h.on(1)) {
                h.spar("guards", false, Kind.SWORD);
            }
            if (h.frame < 170) {
                h.eye(0, 0);
            } else {
                h.look(38, -8);
            }
            h.quick(50, LEFT);
            h.quick(95, RIGHT);
            h.quick(200, DOWN);
        }));
        ALL.put("grudge", new Scene(14, Kind.GRUDGE, BESIDE, BARE, h -> {
            if (h.on(1)) {
                h.spar("fight", false, Kind.SWORD);
            }
            h.eye(0, 0);
            // Up only when a blow is on its way: nobody strikes at what is held up against them all the time.
            h.up = h.play.arts.meant() ? 24 : h.up - 1;
            h.play.blade.keeps(h.up > 0 || h.frame > 280);
            if (h.on(320)) {
                h.before(1.3); // they have gone round each other: back to where it is seen from the side
            }
            if (h.on(327) || h.on(342)) {
                h.play.shoves(); // all it has kept
            }
        }));
        ALL.put("downstroke", new Scene(8, Kind.DOWNSTROKE, new float[]{74, -7, 4.6f, 1.8f}, BARE, h -> {
            if (h.on(1)) {
                h.spar("person", true, null);
            }
            if (h.on(2)) {
                h.before(3.4);
            }
            h.eye(0, -4);
            h.left(40, 76, DOWN);
            h.left(150, 180, DOWN);
        }));
        ALL.put("last-word-close", new Scene(10, Kind.LAST_WORD, new float[]{58, -3, 2.6f, 0.4f}, BARE, h -> {
            h.look(0, 0);
            h.left(25, 135);
        }));
        ALL.put("glutton", new Scene(14, Kind.GLUTTON, BESIDE, BARE, h -> {
            for (int i = 0; i < 4; i++) {
                if (h.on(1 + i * 100)) {
                    if (i > 0) {
                        h.play.own.hand = new Item(Kind.GLUTTON).keeping(new int[]{0, 2, 4, 7}[i]);
                    }
                    h.spar("person", true, null);
                }
                h.left(30 + i * 100, 62 + i * 100, DOWN);
            }
            h.eye(0, -2);
        }));
        ALL.put("glutton-close", new Scene(9, Kind.GLUTTON, new float[]{52, -4, 2.9f, 0.5f}, BARE, h -> {
            if (h.on(1)) {
                h.play.own.hand = new Item(Kind.GLUTTON).keeping(7);
                h.spar("person", true, null);
            }
            if (h.on(2)) {
                h.before(1.5);
            }
            h.eye(0, -2);
            h.left(70, 100, RIGHT);
            h.left(170, 200, DOWN);
        }));
        ALL.put("glutton-eats", new Scene(12.5, Kind.GLUTTON, BESIDE, BARE, h -> {
            String[] who = {"goats", "crab", "guard"};
            for (int i = 0; i < 3; i++) {
                if (h.on(1 + i * 120)) {
                    h.play.own.hand = new Item(Kind.GLUTTON).keeping(7);
                    h.spar(who[i], true, null);
                }
                if (h.on(4 + i * 120)) {
                    h.beside(new double[]{1.3, 1.4, 1.3}[i]);
                }
                h.left(24 + i * 120, 54 + i * 120, DOWN);
                h.left(78 + i * 120, 104 + i * 120, RIGHT);
            }
            h.eye(0, -4);
        }));
    }

    private static void falls(Hands h, double from) {
        h.follows = 1;
        if (h.on(1)) {
            h.up(from);
        }
        h.look(0, -12);
    }

    /** So many frames after a jump comes the next: one after another, with a moment on the ground, so that everything they do begins and ends at another height. */
    private static final int HOPS = 26;

    static final String NAMES = "art-NAME, art-NAME-eyes, art-NAME-behind, and -low or -jump before those (" + String.join(" ", ALL.keySet()) + ")";

    private ArtClips() {
    }

    private static Scene scene(String name) {
        return name.startsWith("art-") ? ALL.get(name.substring(4).replace("-eyes", "").replace("-behind", "").replace("-low", "").replace("-jump", "")) : null;
    }

    static boolean ours(Clip clip) {
        return scene(clip.name()) != null;
    }

    /** What the scene presses, on top of what the clip does. */
    static void keys(Clip clip, com.example.abyss.entity.PlayerInput to) {
        if (ours(clip) && hands != null) {
            to.forward += hands.keys.forward;
            to.strafe += hands.keys.strafe;
            to.jump |= hands.keys.jump;
            to.sprint |= hands.keys.sprint;
            to.descend |= hands.keys.descend || clip.name().contains("-low") && hands.frame > 3;
            to.jump |= clip.name().contains("-jump") && hands.frame > 12 && hands.frame % HOPS < 3;
        }
    }

    /** Away from the sun where it is a wall they look at, which would be in its own shade otherwise. */
    private static int ahead(String name) {
        return name.startsWith("art-thin-wall") || name.startsWith("art-ram") || name.startsWith("art-last-word") ? AHEAD - 180 : AHEAD;
    }

    static Optional<Clip> of(String name) {
        Scene s = scene(name);
        if (s == null) {
            return Optional.empty();
        }
        Clip c = Clip.at(name, List.of(Step.stand((float) s.lasts)), -440, 90, 1010, ahead(name), -4, 1);
        return Optional.of(name.endsWith("-behind") ? c.fromBehind() : name.endsWith("-eyes") ? c.filmed(0, 0, 0, 0) : c.filmed(s.from[0], s.from[1], s.from[2], 0));
    }

    /** Seen through their own eyes. */
    static boolean own(Clip clip) {
        return ours(clip) && clip.name().endsWith("-eyes");
    }

    static void prepare(Clip clip, World world) {
        if (!ours(clip)) {
            return;
        }
        clip.site()[3] = ahead(clip.name()); // on the levellest ground near there, as every clip, but square to the blocks
        int x = (int) Math.floor(clip.site()[0]);
        int y = (int) clip.site()[1];
        int z = (int) Math.floor(clip.site()[2]);
        for (int dx = -18; dx <= 18; dx++) {
            for (int dz = -18; dz <= 18; dz++) {
                for (int up = 0; up < 10; up++) {
                    world.setBlock(x + dx, y + up, z + dz, VoxelType.AIR);
                }
                world.setBlock(x + dx, y - 1, z + dz, VoxelType.SAND);
                world.setBlock(x + dx, y - 2, z + dz, VoxelType.SANDSTONE);
                world.setBlock(x + dx, y - 3, z + dz, VoxelType.SANDSTONE);
            }
        }
        double yaw = Math.toRadians(clip.site()[3]);
        int ax = (int) Math.round(Math.cos(yaw));
        int az = Math.abs(ax) == 1 && Math.abs(Math.sin(yaw)) < 0.8 ? 0 : (int) Math.round(Math.sin(yaw));
        scene(clip.name()).built.up(new Site(world, x, y, z, ax, az));
    }

    static void between(Clip clip, Vector3 eye) {
        if (ours(clip) && !own(clip)) {
            double yaw = Math.toRadians(clip.site()[3]);
            float ahead = scene(clip.name()).from[3];
            eye.set(clip.site()[0] + (float) (Math.cos(yaw) * ahead + went[0]), clip.site()[1] + 1.05f + (float) went[2], clip.site()[2] + (float) (Math.sin(yaw) * ahead + went[1]));
        }
    }

    private static Hands hands;
    /** How far the camera has gone along with a player who was driven off from where they began. */
    private static final double[] went = {0, 0, 0};

    static void act(Clip clip, int frame, Play play, Player player) {
        Scene s = scene(clip.name());
        if (s == null) {
            return;
        }
        if (frame < 0) {
            play.own.hand = s.hand == null ? null : new Item(s.hand);
            hands = new Hands(clip, play, player);
            went[0] = went[1] = went[2] = 0;
            if (s == ALL.get("grave") && play.fallen.isEmpty()) {
                play.lays(player.x, player.y, player.z, 0, 0); // what they look like takes a moment to make
            }
            return;
        }
        hands.frame = frame;
        for (int i = 0; i < 2; i++) {
            double off = (i == 0 ? player.x - clip.site()[0] : player.z - clip.site()[2]) - went[i];
            went[i] += Math.signum(off) * Math.max(0, Math.abs(off) - 1) * hands.follows;
        }
        double over = player.y - clip.site()[1] - went[2];
        went[2] += Math.signum(over) * Math.max(0, Math.abs(over) - 0.8) * Math.max(0.3, hands.follows);
        play.looks(1 / 30f); // so that the hands know how long a button is held
        s.script.at(hands);
    }
}
