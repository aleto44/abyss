package com.example.abyss.core;

import com.example.abyss.entity.Player;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.world.voxel.VoxelType;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** Scenes for what isn't a weapon: utility artifacts at work, and what grows into a body and carries it about. {@link ArtClips} plays them, as {@code art-NAME}. */
final class ArtMoves {

    private static final ArtClips.Built BARE = s -> {
    };

    private ArtMoves() {
    }

    /** How many frames each thing is shown for, and each thing that grows. */
    private static final int SHOWN = 34;
    private static final int GROWS = 78;

    static void into(Map<String, ArtClips.Scene> all) {
        // ------------------------------------------------------------------ all of them, one after the other
        List<Kind> held = Arrays.stream(Kind.values()).filter(k -> k.sort == Kind.Sort.UTILITY || k.small() && k != Kind.FIND).toList();
        all.put("every", new ArtClips.Scene(held.size() * SHOWN / 30.0, null, new float[]{128, -5, 2.7f, 0}, BARE, h -> {
            h.look(0, -6);
            int i = h.frame / SHOWN;
            if (h.frame % SHOWN == 1 && i < held.size()) {
                h.play.own.learn(held.get(i));
                h.has(held.get(i));
            }
        }));
        List<Kind> grown = Arrays.stream(Kind.values()).filter(k -> k.sort == Kind.Sort.AUGMENT).toList();
        all.put("every-grown", new ArtClips.Scene(grown.size() * GROWS / 30.0, null, new float[]{150, -5, 2.5f, 0}, BARE, h -> {
            int i = h.frame / GROWS;
            int n = h.frame % GROWS;
            if (n % 5 == 1 && i < grown.size()) {
                // As it grows in, and they walk once round meanwhile.
                h.play.own.shed();
                h.play.grown.puts(grown.get(i), Math.min(1, n / 24f));
            }
            h.follows = 0.02;
            h.keys.forward = 0.22f; // once round, so that they are seen from all sides
            h.player.yaw = (float) (h.clip.site()[3] + 360.0 * h.frame / GROWS);
            h.player.pitch = -4;
        }));
        // ------------------------------------------------------------------ in the hand
        all.put("anchor", new ArtClips.Scene(7, null, new float[]{80, 4, 4.5f, 0}, BARE, h -> {
            h.follows = 0.4;
            h.look(0, h.frame < 100 ? -6 : 4);
            if (h.on(1)) {
                h.up(9);
            }
            h.gives(16, Kind.BREATH_ANCHOR);
            h.gives(75, null);
            h.gives(88, Kind.BREATH_ANCHOR);
            h.gives(140, null);
        }));
        all.put("umbrella", new ArtClips.Scene(10, Kind.UMBRELLA, new float[]{75, -5, 5.5f, 0}, BARE, h -> {
            h.follows = 0.5;
            h.look(0, -10);
            if (h.on(1)) {
                h.up(34);
            }
            h.right(12, 14);
            h.keys.forward = h.from(60, 200) ? 1 : 0;
        }));
        all.put("stair", new ArtClips.Scene(11, Kind.FOLDING_STAIR, new float[]{78, -3, 6, 2}, s -> s.box(8, -3, 0, 12, 3, 6, VoxelType.STONE), h -> {
            h.follows = 0.3;
            h.look(0, h.frame < 70 ? 32 : 10);
            h.right(35, 37);
            h.keys.forward = h.from(100, 172) ? 1 : 0;
        }));
        // Swung, thrown up, dragged to the edge, pulled at, climbed.
        all.put("grapnel", new ArtClips.Scene(22, Kind.GRAPNEL, new float[]{58, 6, 7.2f, 1.2f}, s -> {
            s.box(4, -1, 0, 20, 1, 5, VoxelType.STONE);
            s.box(4, -1, 5, 20, 1, 5, VoxelType.WOOD); // what it holds in never lets go
        }, h -> {
            h.follows = 0.3;
            h.look(0, h.frame < 440 ? 64 : h.frame < 560 ? 30 : -10);
            if (h.on(1)) {
                h.back(1.6);
            }
            h.right(30, 60);
            h.right(160, 435);
            h.keys.jump = h.from(470, 640);
        }));
        // Thrown right over a roof, hauled at, and called back over it with the left button; and again, with something else in hand.
        all.put("grapnel-back", new ArtClips.Scene(17, Kind.GRAPNEL, new float[]{58, 6, 7.2f, 1.2f}, s -> {
            for (int k = 0; k < 4; k++) {
                s.box(4 + k, -4, k, 11 - k, 4, k, VoxelType.THATCH);
            }
        }, h -> {
            h.follows = 0.3;
            h.look(0, h.from(150, 280) ? 15 : 44);
            if (h.on(1)) {
                h.back(1.6);
            }
            h.right(20, 60);
            h.right(140, 200);
            h.left(215, 219);
            h.right(290, 330);
            h.gives(400, Kind.SWORD);
            h.keys.forward = h.from(405, 480) ? -1 : 0;
        }));
        // Taken hold of in a leap, swung on, climbed meanwhile, and let go of at the end of a swing.
        all.put("grapnel-swing", new ArtClips.Scene(13, null, new float[]{84, 4, 11, 4}, s -> {
            s.box(5, -2, 13, 9, 2, 13, VoxelType.WOOD);
            s.box(-3, -1, 0, 0, 1, 4, VoxelType.STONE);
        }, h -> {
            h.follows = 0.08;
            h.look(0, 5);
            double yaw = Math.toRadians(h.clip.site()[3]);
            double ax = Math.round(Math.cos(yaw));
            double az = Math.round(Math.sin(yaw));
            if (h.on(1)) {
                double x = Math.floor(h.player.x) + 0.5 + 4 * ax;
                double z = Math.floor(h.player.z) + 0.5 + 4 * az;
                double y = Math.floor(h.player.y + 0.1);
                h.play.devices.add(new com.example.abyss.item.Device(new Item(Kind.GRAPNEL).keeping(3), x, y + 14.07, z, (float) Math.atan2(-az, -ax), 0.9, y + 1));
                h.player.teleport(h.player.x - 2 * ax, y + 5, h.player.z - 2 * az);
            }
            boolean swings = h.play.arts.grapnels.sling() != null;
            double along = h.player.vx * ax + h.player.vz * az;
            h.keys.forward = h.from(20, 330) ? swings ? along > 0 ? 1 : -1 : 1 : 0;
            h.keys.jump = h.from(44, 47) || h.from(170, 235);
            if (h.frame > 250 && swings && along > 4 && h.player.y > h.player.gifts.lineY - h.player.gifts.lineLong - 1) {
                h.play.press(true);
                h.play.press(false);
            }
        }));
        all.put("grapnel-slips", new ArtClips.Scene(17, Kind.GRAPNEL, new float[]{58, 6, 7.2f, 1.2f}, s -> {
            s.box(4, -1, 0, 20, 1, 4, VoxelType.STONE);
            s.box(4, -1, 4, 20, 1, 4, VoxelType.DIRT);
        }, h -> {
            h.follows = 0.3;
            h.look(0, h.frame < 330 ? 62 : 10);
            if (h.on(1)) {
                h.back(1.6);
            }
            h.right(25, 53);
            h.right(140, 480);
        }));
        all.put("rope-top", new ArtClips.Scene(9, null, new float[]{62, 0, 4.2f, 0.3f}, s -> s.box(4, -1, 0, 20, 1, 3, VoxelType.STONE), h -> {
            h.follows = 0.3;
            h.look(0, h.frame < 60 ? 30 : 5);
            if (h.on(1)) {
                float yaw = (float) Math.toRadians(h.clip.site()[3]);
                double ax = Math.round(Math.cos(yaw));
                double az = Math.round(Math.sin(yaw));
                double y = h.player.y + 4;
                double x = Math.floor(h.clip.site()[0]) + 0.5 + ax * 3;
                double z = Math.floor(h.clip.site()[2]) + 0.5 + az * 3;
                h.play.devices.add(new com.example.abyss.item.Device(new Item(Kind.PEG), x + 1.2 * ax, y, z + 1.2 * az, 0, 0, 1));
                h.play.devices.add(new com.example.abyss.item.Device(new Item(Kind.COIL).keeping("9"), x, y, z, yaw + (float) Math.PI, 1.2, y - 4));
            }
            h.keys.forward = h.from(10, 42) || h.from(190, 210) ? 1 : 0;
            h.keys.jump = h.from(38, 170);
        }));
        // Somebody lies there, days go by in seconds, and then what has grown over them is torn off.
        all.put("grave", new ArtClips.Scene(14, null, new float[]{118, -20, 3.3f, 0.2f}, BARE, h -> {
            float yaw = (float) Math.toRadians(h.clip.site()[3]);
            double ax = Math.cos(yaw);
            double az = Math.sin(yaw);
            if (h.from(0, 2)) {
                h.play.lies(h.clip.site()[0] + ax * 1.5, h.player.y, h.clip.site()[2] + az * 1.5);
            }
            if (h.from(30, 209)) {
                h.play.fallen.getLast().grows -= 3000 / 170.0;
            }
            h.look(0, h.frame < 205 ? -34 : -42);
            for (int k = 0; k < 4; k++) {
                if (h.on(225 + 34 * k)) {
                    h.takes();
                }
            }
        }));
        // A keg with its fuse lit, and an ox that thinks nothing of it.
        all.put("blast", new ArtClips.Scene(9, null, new float[]{75, 4, 9, 5}, BARE, h -> {
            float yaw = (float) Math.toRadians(h.clip.site()[3]);
            if (h.on(1)) {
                h.spar("ox", false, null);
                h.back(3);
            }
            if (h.on(20)) {
                h.play.fuses(h.clip.site()[0] + Math.cos(yaw) * 13, h.clip.site()[1], h.clip.site()[2] + Math.sin(yaw) * 13);
            }
            h.look(0, -6);
        }));
        all.put("candle", new ArtClips.Scene(13, Kind.SLOW_CANDLE, new float[]{74, -16, 11, 1}, BARE, h -> {
            h.look(0, h.frame < 60 ? -38 : -6);
            if (h.on(15) || h.on(30)) {
                h.quickly(h.on(15));
            }
            h.right(40, 42);
            if (h.on(60)) {
                h.back(2.2);
                h.gives(60, null);
                h.spar("fight", false, Kind.SWORD);
            }
        }));
        all.put("breath", new ArtClips.Scene(7, null, new float[]{76, -8, 3.6f, 1.6f}, BARE, h -> {
            if (h.on(1)) {
                h.play.own.hand = new Item(Kind.BOTTLE_OF_BREATH).keeping(100);
            }
            h.apart(1.2, "person");
            h.eye(0, 2);
            h.right(60, 62);
        }));
        all.put("bucket", new ArtClips.Scene(13, Kind.UPWARD_BUCKET, new float[]{70, 2, 8, 2}, BARE, h -> {
            h.follows = 0.25;
            h.look(0, h.frame < 60 ? -28 : h.frame > 290 ? -40 : 8);
            h.right(25, 27);
            if (h.on(80)) {
                h.back(-1.3);
                h.spar("person", true, null);
                h.back(0);
            }
            h.keys.forward = h.from(195, 222) ? 1 : 0; // and in after them
            h.keys.jump = h.from(205, 330);
            if (h.on(330)) {
                h.takes(); // the bucket comes up after them
            }
        }));
        all.put("rain", new ArtClips.Scene(11, null, new float[]{70, -3, 3.4f, 0.3f}, BARE, h -> {
            h.grows(Kind.SMALL_WEATHER);
            h.follows = 0.3;
            h.look(0, -4);
            h.gift(30, 33); // mist, and none
            h.gift(110, 113);
            h.gift(150, 290); // held: rain
            h.keys.forward = h.from(200, 260) ? 0.6f : 0;
        }));
        all.put("coat", new ArtClips.Scene(11, Kind.OTHERS_COAT, new float[]{100, -10, 7.5f, 1.5f}, BARE, h -> {
            h.right(25, 27);
            if (h.on(60)) {
                h.spar("fight", false, Kind.SWORD); // who is after them, and has lost them
            }
            if (h.on(61)) {
                h.back(7);
            }
            // They walk by, and nobody knows them.
            h.look(h.from(61, 1000) ? 14 : 0, -4);
            h.keys.forward = h.from(130, 290) ? 0.5f : 0;
        }));
        // ------------------------------------------------------------------ grown in
        all.put("silk", new ArtClips.Scene(4.6, null, new float[]{80, -5, 8, 4}, s -> {
            s.box(-15, -1, 0, -10, 1, 8, VoxelType.STONE); // they start from one
            s.box(-2, -4, 17, 4, 4, 19, VoxelType.STONE);
        }, h -> {
            h.grows(Kind.SPINNERET);
            if (h.on(1)) {
                h.back(12.5);
                h.up(8.02);
            }
            h.follows = 0.35;
            h.look(0, h.from(30, 60) ? 43 : 4);
            h.keys.forward = h.from(20, 96) ? 1 : 0;
            h.keys.sprint = true;
            h.gift(43, 96);
        }));
        all.put("boulder", new ArtClips.Scene(8, null, new float[]{76, -8, 6.5f, 2}, BARE, h -> {
            h.grows(Kind.BOULDER);
            if (h.on(1)) {
                h.spar("person", true, null);
                h.back(9);
            }
            h.follows = 0.3;
            h.look(0, -4);
            h.keys.forward = h.from(15, 60) ? 1 : 0;
            h.keys.sprint = true;
            h.gift(50, 170);
        }));
        all.put("shins", new ArtClips.Scene(6, null, new float[]{80, -4, 6, 1.5f}, s -> s.box(6, -4, 0, 10, 4, 4, VoxelType.STONE), h -> {
            h.grows(Kind.SPRING_SHINS);
            h.follows = 0.6;
            h.look(0, 8);
            h.keys.jump = h.from(25, 62);
            h.keys.forward = h.from(60, 92) ? 1 : 0;
        }));
        all.put("ram", new ArtClips.Scene(4.6, null, new float[]{78, -7, 7, 2.5f}, s -> s.box(9, -2, 0, 9, 2, 4, VoxelType.STONE), h -> {
            h.grows(Kind.RAM_BROW);
            if (h.on(1)) {
                h.back(6);
            }
            h.follows = 0.3;
            h.look(0, -4);
            h.keys.forward = h.from(15, 96) ? 1 : 0;
            h.keys.sprint = true;
            h.gift(75, 77);
        }));
        // From where they stand: a foot scrapes first. And what is too thick doesn't give.
        all.put("paw", new ArtClips.Scene(6, null, new float[]{80, -9, 4.4f, 0.6f}, s -> s.box(7, -1, 0, 10, 1, 3, VoxelType.STONE), h -> {
            if (h.on(1)) {
                h.play.grown.puts(Kind.RAM_BROW, 0.6f); // half grown it breaks nothing yet
            }
            h.grows(Kind.RAM_BROW);
            h.follows = 0.3;
            h.look(0, -4);
            h.gift(25, 60);
        }));
        all.put("storm", new ArtClips.Scene(8, null, new float[]{70, -8, 4.5f, 1.2f}, BARE, h -> {
            h.grows(Kind.STORM_VEIN);
            if (h.on(1)) {
                h.spar("person", true, null);
                h.play.grown.shows(Kind.STORM_VEIN, 1);
            }
            h.eye(0, 0);
            if (h.on(70)) {
                h.play.shoves();
            }
        }));
        all.put("moult", new ArtClips.Scene(9, null, new float[]{76, -8, 5.5f, 1}, BARE, h -> {
            h.grows(Kind.MOULT);
            if (h.on(1)) {
                h.spar("fight", false, Kind.SWORD);
                h.back(5);
            }
            h.follows = 0.05;
            h.look(0, -4);
            h.gift(40, 42);
            h.keys.forward = h.from(50, 130) ? -1 : 0;
        }));
        all.put("mantis", new ArtClips.Scene(8, null, new float[]{66, -8, 3.6f, 1}, BARE, h -> {
            h.grows(Kind.MANTIS_ARMS);
            if (h.on(1)) {
                h.spar("fight", false, Kind.SWORD);
            }
            h.eye(0, 0);
            for (int f = 40; f < 220; f += 32) {
                h.quick(f, new float[]{f / 32 % 2 == 0 ? 1 : -1, 0});
            }
        }));
        for (int far : new int[]{7, 12, 20, 30}) {
            // Down out of so many blocks: a sore leg, a broken one, both, and more than legs; and up again.
            all.put("fall-" + far, new ArtClips.Scene(7.5, null, new float[]{70, -8, 3.6f, 0}, BARE, h -> {
                h.look(0, -12);
                if (h.on(12)) {
                    h.up(far);
                }
                h.keys.forward = h.frame > 195 ? 1 : 0;
            }));
        }
        // From high up: level, nose down for speed, up again with it until it is spent, and upright onto the ground.
        all.put("glide-dive", new ArtClips.Scene(13, null, new float[]{-100, -6, 7, 0}, BARE, h -> {
            h.grows(Kind.GLIDER_MEMBRANE);
            h.follows = 0.7;
            boolean low = h.player.y < h.clip.site()[1] + 7;
            h.look(h.frame * 0.5, low && h.frame > 200 ? 80 : h.frame < 70 ? 0 : h.frame < 130 ? -45 : h.frame < 200 ? 32 : 0);
            if (h.on(1)) {
                h.up(75);
            }
            h.keys.jump = h.frame > 12 && !h.player.onGround;
            h.keys.forward = 1;
        }));
        all.put("glide", new ArtClips.Scene(6, null, new float[]{-150, -10, 6, 0}, BARE, h -> {
            h.grows(Kind.GLIDER_MEMBRANE);
            h.follows = 0.7;
            h.look(h.frame * 0.12, -8);
            if (h.on(1)) {
                h.up(36);
            }
            h.keys.jump = h.frame > 12 && (h.frame < 40 || !h.player.onGround) && h.frame < 150;
            h.keys.forward = 1;
        }));
    }
}
