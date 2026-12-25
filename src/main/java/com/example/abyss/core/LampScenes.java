package com.example.abyss.core;

import com.example.abyss.core.ViewCapture.View;
import com.example.abyss.entity.Body;
import com.example.abyss.entity.Player;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.play.Play;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayList;
import java.util.List;

/**
 * Pictures of what three artifacts let one see: rock turned to glass by the Rock-sight Lantern (glass-something), the Dark Lantern's pool of night
 * (shade-something) and the Early Map's cubes (map-something). For the glass two hollows are dug side by side deep in the rock, a wall between them and nothing
 * else about, with something in the second.
 */
final class LampScenes implements Scenes {

    private static final float TICK = 1 / 60f;
    /** How far from the pit's middle there is nothing but rock, on seed 42, and the floor of the hollow they stand in. */
    private static final int OUT = 1010;
    private static final int Y = -470;
    /** Blocks of rock between the two hollows. */
    private static final int WALL = 3;

    private static final List<String> NAMES = List.of("glass-cave", "glass-without", "glass-covered", "glass-cat", "glass-packwearer", "glass-water",
            "glass-lava", "glass-floor", "glass-solid", "glass-behind", "glass-other-side",
            "glass-ledge", "glass-ledge-behind", "glass-meadow",
            "shade-cave", "shade-cave-behind", "shade-cave-far", "shade-pitch", "shade-ledge", "shade-ledge-behind", "shade-ledge-far",
            "map-pit", "map-pit-behind", "map-wall", "map-cave", "map-camp");

    /** What of a base is built for a picture of one. */
    private static final List<String> CAMP = List.of("base-beam", "base-frame", "base-gap", "base-front", "base-drawn", "base-door");

    static List<View> views() {
        List<View> out = new ArrayList<>();
        for (String name : NAMES) {
            out.add(new View(name, 0, Y, OUT, 0, 0, ViewCapture.Kind.MEET, 700));
        }
        return out;
    }

    private final World world;
    private final Air air;
    private final Player player;
    private final Play play;
    /** Where the player stands while the picture is taken from elsewhere: x, y, z, yaw, pitch; null if it is seen with their eyes. */
    private double[] feet;
    private boolean behind;

    LampScenes(World world, Air air, Player player, Play play) {
        this.world = world;
        this.air = air;
        this.player = player;
        this.play = play;
    }

    static boolean has(String name) {
        return name.startsWith("glass-") || name.startsWith("shade-") || name.startsWith("map-");
    }

    @Override
    public boolean behind() {
        return behind;
    }

    @Override
    public double[] films() {
        return feet;
    }

    @Override
    public View approach(View v) {
        play.close();
        play.own.shed();
        play.own.hand = null;
        play.own.hooks.clear();
        play.own.injuries.clear();
        play.pit().empty();
        play.lit("");
        feet = null;
        behind = false;
        return switch (v.place()) {
            case "glass-ledge", "glass-ledge-behind", "shade-ledge", "shade-ledge-behind", "shade-ledge-far" -> new View(v.name(), 0, -430, 870, 0, 0, v.kind(), v.time());
            case "map-pit", "map-pit-behind", "map-wall" -> new View(v.name(), 0, -430, 870, 0, 0, v.kind(), v.time());
            case "map-camp" -> new BaseScenes(player, play).approach(v);
            case "glass-meadow" -> new View(v.name(), 0, 160, 1080, 0, 0, v.kind(), v.time());
            default -> new View(v.name(), x(v), Y + 2, z(v), 0, 0, v.kind(), v.time());
        };
    }

    /** Each view has a place of its own, round the pit. */
    private static int x(View v) {
        return 48 * NAMES.indexOf(v.place()) - 240;
    }

    private static int z(View v) {
        return (int) Math.sqrt(OUT * OUT - x(v) * x(v));
    }

    @Override
    public View play(View v) {
        String what = v.place().substring(v.place().indexOf('-') + 1);
        return v.place().startsWith("shade-") ? shade(v, what) : v.place().startsWith("map-") ? map(v, what) : glass(v, what);
    }

    // ------------------------------------------------------------------ what the Early Map shows

    /** On a ledge of the Edge where somebody dug, or put up a wall of blocks and boards, or in the hollow they dug deep in the rock. */
    private View map(View v, String what) {
        if (what.equals("camp")) {
            return camp(v);
        }
        if (what.equals("cave")) {
            int x = x(v);
            int z = z(v);
            hollow(x + 3, Y, z, 7, 4, 5, VoxelType.AIR, 0);
            stand(x - 1, Y + 1.5, z + 0.5, 0, -12);
            find(Kind.LAMP, x + 1, Y + 1.5, z + 2.5);
        } else {
            stand(0.5, -430, 870.5, 215, -26);
            double yaw = Math.toRadians(215);
            int gx = (int) Math.floor(player.x + 6 * Math.cos(yaw));
            int gz = (int) Math.floor(player.z + 6 * Math.sin(yaw));
            int gy = (int) Math.floor(player.y);
            if (what.startsWith("pit")) {
                hollow(gx, gy - 3, gz, 4.8, 7, 4.8, VoxelType.AIR, 0);
            } else if (what.equals("wall")) {
                for (int i = -3; i <= 3; i++) {
                    for (int j = -1; j < 4; j++) {
                        world.setBlock(gx + (int) Math.round(-Math.sin(yaw) * i), gy + j, gz + (int) Math.round(Math.cos(yaw) * i), i % 2 == 0 ? VoxelType.WOOD : VoxelType.STONE);
                    }
                }
            }
        }
        play.own.hand = new Item(Kind.EARLY_MAP);
        pass(0.5);
        play.unroll();
        behind = what.endsWith("behind");
        return eyes(v);
    }

    /** The front of the base in {@link BaseScenes}, built there anew, and seen from before it. */
    private View camp(View v) {
        BaseScenes base = new BaseScenes(player, play);
        View front = v;
        for (View b : BaseScenes.views()) {
            if (CAMP.contains(b.place())) {
                base.approach(b);
                View seen = base.play(b);
                front = b.place().equals("base-front") ? seen : front;
            }
        }
        if (play.builds()) {
            play.pouch();
        }
        play.close();
        player.teleport(front.x(), front.y(), front.z());
        play.own.hooks.clear();
        play.own.hand = new Item(Kind.EARLY_MAP);
        player.yaw = front.yaw();
        player.pitch = front.pitch();
        play.unroll();
        return eyes(v);
    }

    // ------------------------------------------------------------------ the dark

    /** A long cave with a lamp burning at its far end, or a ledge by day, and a cat close by. */
    private View shade(View v, String what) {
        double yaw = 0;
        if (what.startsWith("ledge")) {
            stand(0.5, -430, 870.5, 30, -8);
            yaw = Math.toRadians(30);
        } else {
            int x = x(v);
            int z = z(v);
            hollow(x + 6, Y, z, 14, 6, 7, VoxelType.AIR, 0);
            stand(x + 0.5, Y + 1.5, z + 0.5, 0, -8);
            if (!what.equals("pitch")) {
                find(Kind.LAMP, x + 13, Y + 1.5, z + 1.5);
            }
            find(Kind.CRATE, x + 9, Y + 1.5, z - 1.5);
        }
        play.pit().put("CAT", player.x + 3.6 * Math.cos(yaw) - 1.2 * Math.sin(yaw), player.y, player.z + 3.6 * Math.sin(yaw) + 1.2 * Math.cos(yaw), 2.6, 1);
        play.lit("shade");
        pass(0.5);
        behind = what.endsWith("behind");
        if (what.endsWith("far")) {
            behind = true;
            feet = new double[]{player.x, player.y, player.z, player.yaw, player.pitch};
            double away = what.startsWith("ledge") ? 13 : 10.5;
            double side = yaw + (what.startsWith("ledge") ? 2.5 : 0.12);
            return new View(v.name(), (float) (player.x + away * Math.cos(side)), (float) (player.y + 2.4), (float) (player.z + away * Math.sin(side)),
                    (float) Math.toDegrees(side) + 180, -8, v.kind(), v.time());
        }
        return eyes(v);
    }

    // ------------------------------------------------------------------ rock turned to glass

    private View glass(View v, String what) {
        play.own.hand = what.equals("without") ? null : new Item(Kind.ROCKSIGHT_LANTERN);
        switch (what) {
            case "ledge", "ledge-behind" -> {
                stand(0.5, -430, 870.5, 30, -12);
                behind = what.endsWith("behind");
                return eyes(v);
            }
            case "meadow" -> {
                stand(0.5, 160, 1080.5, 30, -20);
                return eyes(v);
            }
            default -> {
            }
        }
        int x = x(v);
        int z = z(v);
        hollow(x, Y, z, 3.6, 3.2, 3.6, VoxelType.AIR, 0);
        double bx = x + 3.6 + WALL + 5;
        int by = Y - 1;
        VoxelType pool = what.equals("water") ? VoxelType.WATER : what.equals("lava") ? VoxelType.LAVA : VoxelType.AIR;
        if (!what.equals("solid") && !what.equals("floor")) {
            hollow((int) bx, by, z, 5, 4.5, 6, pool, 2);
            find(Kind.CRATE, bx - 1.5, by + 1.5, z + 2.5);
            find(Kind.ECHO_SHELL, bx - 1, by + 1.5, z - 1);
            find(Kind.SWORD, bx + 1, by + 1.5, z + 0.5);
        }
        stand(x + 0.5, Y + 1.5, z + 0.5, 0, -8);
        switch (what) {
            case "covered" -> play.cover();
            case "packwearer" -> play.pit().put("PACKWEARER", bx, by + 0.2, z, 2.6, 1);
            case "cat" -> play.pit().put("CAT", bx, by + 0.2, z, 2.6, 1);
            case "floor" -> {
                hollow(x + 3, Y - 8, z, 5, 4, 5, VoxelType.WATER, 1);
                player.pitch = -62;
            }
            case "behind" -> behind = true;
            case "other-side" -> {
                play.own.hand = null;
                play.lying.drop(new Item(Kind.ROCKSIGHT_LANTERN), x + 1.5, Y + 0.5, z + 0.5, 0, 0, 0, 0, air.age());
                find(Kind.CRATE, x - 1, Y + 0.6, z - 1);
                stand(bx + 2, by + 2, z + 0.5, 180, 0);
            }
            default -> {
            }
        }
        pass(1);
        return eyes(v);
    }

    /** Digs a hollow with a flat floor, uneven as a cave is, filled so high with something. */
    private void hollow(int x, int y, int z, double wide, double high, double deep, VoxelType with, int full) {
        for (int j = 0; j <= high + 1; j++) {
            for (int k = (int) -deep - 2; k <= deep + 2; k++) {
                for (int i = (int) -wide - 2; i <= wide + 2; i++) {
                    double uneven = 0.12 * Math.sin((x + i) * 1.3 + (y + j) * 0.9) + 0.10 * Math.sin((z + k) * 1.7 + (y + j) * 1.1 + 2);
                    double r = 1.15 * Math.pow(i / wide, 2) + Math.pow(k / deep, 2) + Math.pow(j / high, 2) + uneven;
                    if (r < 1) {
                        world.setBlock(x + i, y + j, z + k, j < full ? with : VoxelType.AIR);
                    }
                }
            }
        }
    }

    private void find(Kind k, double x, double y, double z) {
        play.lying.drop(new Item(k), x, y, z, (float) (x * 2), 0, 0, 0, air.age());
    }

    private void stand(double x, double y, double z, float yaw, float pitch) {
        double feet = y;
        while (feet > y - 40 && !Body.overlapsSolid(world, x - 0.3, feet - 0.05, z - 0.3, x + 0.3, feet, z + 0.3)) {
            feet -= 0.05;
        }
        while (Body.overlapsSolid(world, x - 0.3, feet + 0.02, z - 0.3, x + 0.3, feet + 0.4, z + 0.3)) {
            feet += 0.05;
        }
        player.teleport(x, feet, z);
        player.flying = player.noclip = false;
        player.onGround = true;
        player.yaw = yaw;
        player.pitch = pitch;
    }

    private void pass(double seconds) {
        for (int i = 0; i < Math.round(seconds * 60); i++) {
            air.tick(TICK);
            play.own.injuries.clear();
            play.tick(TICK);
        }
    }

    private View eyes(View v) {
        return new View(v.name(), (float) player.x, (float) player.y, (float) player.z, player.yaw, player.pitch, v.kind(), v.time());
    }
}
