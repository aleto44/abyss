package com.example.abyss.sound;

import com.example.abyss.entity.Player;
import com.example.abyss.world.World;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.VoxelType;

import java.util.Random;

/**
 * What a player's own body makes heard: it only watches them, tick by tick, and tells what must have made a noise. A foot comes
 * down each time the stride passes over it ({@link Player#stridePhase}), so the steps keep time with the view and the figure.
 */
final class PlayerSounds {

    /** Told of each sound as it happens, at the player's feet. */
    interface Heard {
        void once(Sound sound, double x, double y, double z, float loud, float pitch);
    }

    /** Speeds a landing is told by, in blocks a second: a step down makes none, and from the last it is a hard one. */
    static final float LANDS = 3.5f;
    static final float LANDS_WELL = 11;
    static final float LANDS_HARD = 24;
    /** The air is heard rushing by from the first speed, and as loud as it gets at the second. */
    static final float RUSHES = 8;
    private static final float RUSHES_MOST = 55;
    private static final float STROKE = 0.8f;
    /** How far the steps of somebody are heard who goes softly, of what they would be. */
    private static final float SOFTLY = 0.22f;
    /** What is left of the noise of a landing by somebody who takes it with bent knees, but for a hard one. */
    private static final float BENT = 0.45f;
    /** As far through a roll their shoulder is on the ground. */
    private static final float SHOULDER = 0.3f;
    /** How much of them is under water when they are in it, all the way under, and out again with their head. */
    private static final float WET = 0.02f;
    private static final float DIVED = 0.98f;
    private static final float OUT = 0.9f;
    /** Further than this in a tick is no movement: they were put somewhere else. */
    private static final double JUMP = 100;

    private final Random random = new Random(1);
    private final Heard heard;
    private boolean ground = true;
    /** Some of them is in water, and all of them was. */
    private boolean wet;
    private boolean dived;
    private float stroke;
    private float rush;

    PlayerSounds(Heard heard) {
        this.heard = heard;
    }

    void tick(World world, Player p, float dt) {
        double moved = Math.abs(p.x - p.prevX) + Math.abs(p.y - p.prevY) + Math.abs(p.z - p.prevZ);
        boolean bodily = !p.flying && !p.noclip && !p.waitingForChunks && moved < JUMP;
        if (bodily) {
            feet(world, p);
            swim(p, dt);
        }
        ground = p.onGround || !bodily;
        wet = p.submerged > WET;
        dived = bodily && (p.submerged >= DIVED || dived && p.submerged > OUT);
        double speed = Math.sqrt(p.vx * p.vx + p.vy * p.vy + p.vz * p.vz);
        boolean rushes = !p.onGround && p.submerged < 0.5f && !p.waitingForChunks;
        rush = rushes ? (float) Math.clamp((speed - RUSHES) / (RUSHES_MOST - RUSHES), 0, 1) : 0;
    }

    /** How loud the air rushes by them, 0 to 1. */
    float rush() {
        return rush;
    }

    private void feet(World world, Player p) {
        if (p.tumbled) {
            say(Sound.LIE_DOWN, p, 1);
            step(world, p, 0.8f);
        }
        float rolled = p.rolled(1);
        float before = p.rolled(0);
        if (p.onGround && before < SHOULDER && rolled >= SHOULDER) {
            say(Sound.LAND_SOFT, p, p.stumbling() ? 1 : 0.7f);
        }
        if (p.onGround && !ground) {
            float hit = p.lastImpactSpeed;
            if (hit >= LANDS) {
                Sound s = hit < LANDS_WELL ? Sound.LAND_SOFT : hit < LANDS_HARD ? Sound.LAND : Sound.LAND_HARD;
                say(s, p, (0.6f + 0.4f * Math.min(1, hit / 40)) * (p.low(1) > 0.5f && !p.rolling() && hit < LANDS_HARD ? BENT : 1));
                step(world, p, 0.9f);
            }
            return;
        }
        if (p.onGround && p.strideAmount > 0.1f && lands(p.prevStridePhase, p.stridePhase)) {
            step(world, p, 0.35f + 0.5f * Math.min(1.3f, p.strideAmount));
        }
    }

    /** Whether a foot comes down between two places in the stride, in radians: it does a quarter and three quarters round. */
    static boolean lands(float from, float to) {
        return Math.floor(from / Math.PI - 0.5) < Math.floor(to / Math.PI - 0.5);
    }

    private void step(World world, Player p, float loud) {
        Ground g = p.submerged > 0 ? Ground.WATER : p.riding() ? Ground.WOOD : under(world, p.x, p.y, p.z);
        if (g != null) {
            say(g.step, p, loud * p.gifts.tread * (p.soft ? SOFTLY : 1));
        }
        if (p.gifts.creaks > 0 && !p.soft) {
            say(Sound.CREAK, p, loud * p.gifts.creaks * (p.running ? 1 : 0.6f));
        }
        if (p.gifts.clanks > 0) {
            say(Sound.CLANK, p, loud * p.gifts.clanks * (p.running ? 1.2f : p.soft ? 0.25f : 0.7f));
        }
    }

    /** What is under someone's feet: in the middle, or where they stand on an edge. Null for nothing. */
    static Ground under(World world, double x, double y, double z) {
        double[][] places = {{0, 0}, {0.28, 0.28}, {-0.28, 0.28}, {0.28, -0.28}, {-0.28, -0.28}};
        for (double[] a : places) {
            int bx = (int) Math.floor(x + a[0]);
            int by = (int) Math.floor(y - 0.06);
            int bz = (int) Math.floor(z + a[1]);
            int id = world.getBlock(bx, by, bz);
            if (id == VoxelType.FINE.ordinal()) {
                id = world.getCube(bx, by, bz, FineBlocks.sub((int) ((x + a[0] - bx) * 4), (int) ((y - 0.06 - by) * 4), (int) ((z + a[1] - bz) * 4)));
            }
            Ground g = id > 0 && VoxelType.isSolid(id) ? Ground.of(VoxelType.byId(id)) : null;
            if (g != null) {
                return g;
            }
        }
        return null;
    }

    private void swim(Player p, float dt) {
        if (p.submerged > WET && !wet && p.vy < -2.5f) {
            say(Sound.SPLASH, p, Math.min(1, 0.3f - p.vy / 25));
        } else if (p.submerged <= OUT && dived) {
            say(Sound.SURFACING, p, 0.8f);
        }
        double speed = Math.sqrt(p.vx * p.vx + p.vy * p.vy + p.vz * p.vz);
        if (p.submerged > 0.4f && speed > 1) {
            stroke -= dt * (float) Math.min(1.5, 0.6 + speed / 8);
            if (stroke <= 0) {
                stroke = STROKE;
                say(Sound.SWIM, p, (float) Math.min(1, 0.4 + speed / 8));
            }
        } else {
            stroke = 0.15f;
        }
    }

    private void say(Sound s, Player p, float loud) {
        heard.once(s, p.x, p.y, p.z, loud, 0.93f + 0.14f * random.nextFloat());
    }
}
