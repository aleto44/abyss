package com.example.abyss.core;

import com.example.abyss.core.ViewCapture.View;
import com.example.abyss.entity.Player;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.play.Play;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.edit.Regrowth;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayList;
import java.util.List;

/**
 * Pictures of somebody who died in a layer, and of what it grows over them: {@code grave-LAYER-} and {@code early}, {@code half}, {@code full}, for how far it has closed
 * over the body, {@code ground} for much later, and {@code dug} once that has been dug away again. They lie on a floor made for them out in the open, with a lamp beside them.
 */
final class GraveScenes implements Scenes {

    private static final String[] LAYERS = {"forest", "throat", "splinters", "oceania", "boiler"};
    private static final int[] Y = {-900, -3100, -6500, -9000, -11700};
    private static final String[] HOW = {"early", "half", "full", "ground", "dug"};

    private final World world;
    private final Air air;
    private final Player player;
    private final Play play;
    private final Regrowth regrowth;

    /** Growth goes in rounds, which are played ahead of time here. */
    private double ahead;

    GraveScenes(World world, Air air, Player player, Play play, Regrowth regrowth) {
        this.world = world;
        this.air = air;
        this.player = player;
        this.play = play;
        this.regrowth = regrowth;
    }

    static boolean has(String name) {
        return name.startsWith("grave-");
    }

    static List<View> views() {
        List<View> out = new ArrayList<>();
        for (String l : LAYERS) {
            for (String h : HOW) {
                out.add(new View("grave-" + l + "-" + h, 0, 0, 0, 0, 0, ViewCapture.Kind.MEET, 700));
            }
        }
        return out;
    }

    private static int at(String[] of, String what) {
        return List.of(of).indexOf(what);
    }

    private static int layer(View v) {
        return at(LAYERS, v.place().split("-")[1]);
    }

    private static int how(View v) {
        return at(HOW, v.place().split("-")[2]);
    }

    private static int z(View v) {
        return (layer(v) == 1 ? 0 : 300) + 32 * how(v); // the Throat is narrow
    }

    @Override
    public boolean behind() {
        return false;
    }

    @Override
    public View approach(View v) {
        play.close();
        play.own.hand = null;
        play.own.hooks.clear();
        play.lying.all().clear();
        play.alive();
        return new View(v.name(), 0, Y[layer(v)] + 2, z(v), 0, 0, v.kind(), v.time());
    }

    @Override
    public View play(View v) {
        int y = Y[layer(v)];
        int z = z(v);
        VoxelType rock = layer(v) == 3 ? VoxelType.SALT : layer(v) == 4 ? VoxelType.BASALT : layer(v) == 1 ? VoxelType.WINDSTONE : VoxelType.STONE;
        for (int dx = -7; dx <= 7; dx++) {
            for (int dz = -7; dz <= 7; dz++) {
                for (int dy = -2; dy <= 5; dy++) {
                    world.setBlock(dx, y + dy, z + dz, dy < 0 ? rock : VoxelType.AIR);
                }
            }
        }
        player.teleport(-3.5, y, z + 2.5);
        play.lays(0.5, y, z + 0.5, (float) Math.PI / 2, new double[]{0.3, 0.6, 1, 40, 40}[how(v)]);
        play.lying.drop(new Item(Kind.LAMP), -1.4, y + 0.1, z + 2.2, 0, 0, 0, 0, air.age());
        play.lying.drop(new Item(Kind.LAMP), -1.2, y + 0.1, z - 1.6, 0, 0, 0, 0, air.age());
        for (int i = 0; i < 90; i++) {
            player.vx = player.vy = player.vz = 0;
            play.tick(1 / 60f);
        }
        if (how(v) >= 3) {
            grows();
        }
        if (how(v) == 4) {
            for (int dz = 0; dz >= -1; dz--) {
                world.setBlock(0, y, z + dz, VoxelType.AIR);
                play.changed(0, y, z + dz);
            }
        }
        return new View(v.name(), -0.6f, y + 1.75f, z + 1.7f, -48, -48, v.kind(), v.time());
    }

    /** All that was due by now happens. */
    private void grows() {
        for (int i = 0; i < 400; i++) {
            regrowth.update(ahead = Math.max(ahead, air.age()) + 3);
        }
    }
}
