package com.example.abyss.play;

import com.example.abyss.entity.Player;
import com.example.abyss.entity.PlayerInput;
import com.example.abyss.item.Kind;
import com.example.abyss.life.Folk;
import com.example.abyss.life.Life;
import com.example.abyss.life.Person;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.edit.Regrowth;
import com.example.abyss.world.edit.WorldEdits;
import com.example.abyss.world.power.Powers;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * For tests of what a player does with something: they stand on a floor of stone high over the town, looking along +x, with nothing about but whoever is asked for,
 * and everything there is runs as in the game. The floor is whole again before every test.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@Execution(ExecutionMode.SAME_THREAD)
abstract class Floor {

    static final long SEED = 7;
    static final float TICK = 1 / 60f;
    private static final int HIGH = 14;
    /** How far it is from one floor to the next. */
    private static final int FURTHER = 4 * Chunk.SIZE;
    /** How high its top is. */
    static final int Y = HIGH * Chunk.SIZE;

    final World world = new World();
    final Air air = new Air(SEED);
    final WorldEdits edits = new WorldEdits();
    final PlayerInput input = new PlayerInput();
    Life life;
    Powers powers;
    Folk folk;
    Player player;
    Play play;
    Town town;
    double[] at;
    private int arrived;
    /** The block they stand in. */
    int bx;
    int bz;

    @BeforeAll
    void wake() throws InterruptedException {
        world.keepEdits(edits, air::age);
        Regrowth regrowth = new Regrowth(world, edits, (x, y, z) -> false, (x, y, z) -> { });
        powers = new Powers(world, air, regrowth, (x, y, z) -> false, (x, y, z) -> play.changed(x, y, z));
        life = new Life(SEED, air.day);
        while (!life.ready()) {
            Thread.sleep(20);
        }
        folk = life.folk(world);
        folk.patient = true;
        air.day.set(10, air.age());
        at = life.whereIs("farmer", 0, folk.time());
        at[0] = Math.floor(at[0]) + 0.5;
        at[2] = Math.floor(at[2]) + 0.5;
        bx = (int) Math.floor(at[0]);
        bz = (int) Math.floor(at[2]);
    }

    @BeforeEach
    void arrive() {
        if (town != null) {
            play.spar("none", false);
            folk.leave(town);
        }
        // On a floor of its own: whoever stood up to them in the last test is still on their way home from there.
        at[0] += arrived++ % 12 == 0 ? -FURTHER * (arrived > 1 ? 11 : 0) : FURTHER;
        bx = (int) Math.floor(at[0]);
        int cx = bx >> 5;
        int cz = bz >> 5;
        for (int x = cx - 2; x <= cx + 2; x++) {
            for (int z = cz - 2; z <= cz + 2; z++) {
                for (int y = HIGH - 1; y <= HIGH + 2; y++) {
                    var were = edits.in(com.example.abyss.world.chunk.ChunkPos.pack(x, y, z));
                    if (were != null) {
                        for (int i : were.keys().toArray().toArray()) {
                            edits.forget((x << 5) + (i & Chunk.MASK), (y << 5) + (i >> 10), (z << 5) + ((i >> 5) & Chunk.MASK));
                        }
                    }
                    world.putChunk(Chunk.uniform(x, y, z, y < HIGH ? VoxelType.STONE : VoxelType.AIR));
                }
            }
        }
        player = new Player(0, 0, 0);
        play = new Play(world, player, air, powers, SEED);
        play.arrive(folk, SEED);
        town = play.town;
        player.teleport(at[0], Y, at[2]);
        player.yaw = player.pitch = 0;
        run(0.05); // so that the people know what time it is
    }

    /** Nobody looks for what lies about there any more. */
    @AfterEach
    void leave() {
        play.finds.close();
    }

    @AfterAll
    void sleep() {
        life.close();
    }

    final void run(double seconds) {
        for (int i = 0; i < seconds * 60; i++) {
            play.looks(TICK);
            air.tick(TICK);
            player.tick(world, input, TICK);
            play.tick(TICK);
            powers.tick(TICK);
        }
    }

    /** They have it in their hand, and have had it for a moment. */
    final void takes(com.example.abyss.item.Item i) {
        play.own.hand = i;
        run(0.05);
    }

    /** Holds the left button so long, and lets it go with a flick: to the left and up, or null. */
    final void left(double seconds, float[] way) {
        play.press(true);
        run(seconds);
        if (way != null) {
            play.blade.lets(way);
        }
        play.press(false);
    }

    /** Clicks the right one. */
    final void right() {
        double yaw = Math.toRadians(player.yaw);
        double pitch = Math.toRadians(player.pitch);
        play.use(true, true, player.x, player.y + Player.EYE_HEIGHT, player.z, (float) (Math.cos(pitch) * Math.cos(yaw)), (float) Math.sin(pitch), (float) (Math.cos(pitch) * Math.sin(yaw)), TICK);
        run(0.05);
        play.use(false, false, player.x, player.y + Player.EYE_HEIGHT, player.z, 1, 0, 0, TICK);
    }

    final Person partner(String what, Kind theirs) {
        assertNull(play.spar(what, !what.equals("fight") && !what.equals("guards"), theirs));
        Person p = town.sparring();
        assertNotNull(p);
        return p;
    }

    /** Stands them so far before whoever that is, looking at them. */
    final void stand(double x, double z, double far) {
        player.teleport(x - far, player.y, z);
        player.yaw = 0;
        player.pitch = (float) -Math.toDegrees(Math.atan2(Player.EYE_HEIGHT - 1.2, far)); // at the chest: they aren't all as tall
    }

    /** Blocks so far ahead, to the right and up, from one corner to the other. */
    final void box(int a0, int r0, int u0, int a1, int r1, int u1, VoxelType t) {
        for (int a = a0; a <= a1; a++) {
            for (int r = r0; r <= r1; r++) {
                for (int u = u0; u <= u1; u++) {
                    world.setBlock(bx + a, Y + u, bz + r, t);
                }
            }
        }
    }

    /** How many quarter cubes of anything there are in a box of blocks. */
    final int cubes(int a0, int r0, int u0, int a1, int r1, int u1) {
        int n = 0;
        for (int a = a0; a <= a1; a++) {
            for (int r = r0; r <= r1; r++) {
                for (int u = u0; u <= u1; u++) {
                    int b = world.getBlock(bx + a, Y + u, bz + r);
                    if (b == VoxelType.FINE.id()) {
                        for (int s = 0; s < 64; s++) {
                            n += world.getCube(bx + a, Y + u, bz + r, s) != 0 ? 1 : 0;
                        }
                    } else if (b != 0) {
                        n += 64;
                    }
                }
            }
        }
        return n;
    }

    final boolean until(double seconds, java.util.function.BooleanSupplier so) {
        for (int i = 0; i < seconds * 20; i++) {
            if (so.getAsBoolean()) {
                return true;
            }
            run(0.05);
        }
        return so.getAsBoolean();
    }
}
