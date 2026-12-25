package com.example.abyss.play;

import com.example.abyss.entity.Player;
import com.example.abyss.entity.PlayerInput;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.mob.Pit;
import com.example.abyss.sound.Noises;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.edit.Regrowth;
import com.example.abyss.world.edit.WorldEdits;
import com.example.abyss.world.power.Powers;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The player as what lives below meets them: what they use against it, and what it takes from them. */
class PreyTest {

    private static final float TICK = 1 / 60f;
    private static final int TOP = 32;

    private World world;
    private Air air;
    private Player player;
    private Play play;
    private final PlayerInput input = new PlayerInput();

    @BeforeEach
    void make() {
        world = new World();
        air = new Air(42);
        WorldEdits edits = new WorldEdits();
        world.keepEdits(edits, air::age);
        Regrowth regrowth = new Regrowth(world, edits, (x, y, z) -> false, (x, y, z) -> { });
        Powers powers = new Powers(world, air, regrowth, (x, y, z) -> false, regrowth::changed);
        for (int cx = -2; cx <= 2; cx++) {
            for (int cz = -2; cz <= 2; cz++) {
                for (int cy = -2; cy <= 3; cy++) {
                    world.putChunk(Chunk.uniform(cx, cy, cz, cy < 0 || cy < 1 && cx < 0 ? VoxelType.STONE : VoxelType.AIR));
                }
            }
        }
        player = new Player(-4.5, TOP, 0.5);
        player.yaw = 0;
        play = new Play(world, player, air, powers, 42);
        play.meets(new Pit(42, new Noises()));
    }

    private void run(double seconds) {
        for (int i = 0; i < seconds * 60; i++) {
            air.tick(TICK);
            player.tick(world, input, TICK);
            play.tick(TICK);
        }
    }

    private void use(Kind k) {
        play.own.hand = new Item(k);
        press();
    }

    private void press() {
        play.use(true, true, player.x, player.y + Player.EYE_HEIGHT, player.z, 1, 0, 0, TICK);
    }

    @Test
    void theJarSwallowsABlastWhenItIsOutAndGivesItBackOnce() {
        play.prey.blast(player.x + 6, player.y, player.z, 4);
        assertFalse(play.prey.thunder, "they had no jar");
        play.own.hand = new Item(Kind.SWALLOWED_THUNDER);
        run(0.1);
        play.prey.blast(player.x + 200, player.y, player.z, 4);
        assertFalse(play.prey.thunder, "too far off");
        play.prey.blast(player.x + 6, player.y, player.z, 4);
        assertTrue(play.prey.thunder);
        float was = player.vx;
        press();
        assertFalse(play.prey.thunder);
        assertTrue(player.vx < was - 3, "it pushes them back as well");
        assertEquals(Kind.SWALLOWED_THUNDER, play.own.hand.kind());
        was = player.vx;
        press();
        assertEquals(was, player.vx, 1e-3, "it is empty");
    }

    @Test
    void whatIsThrownLeavesTheHand() {
        for (Kind k : new Kind[]{Kind.QUICKTHORN, Kind.SKIPSTONE, Kind.BONE_OF_CONTENTION}) {
            use(k);
            assertNull(play.own.hand, k.label);
            assertTrue(play.own.knows(k), k.label);
            run(2);
        }
    }

    @Test
    void withPaleSkinTheyLeaveNoTrailForAWhile() {
        run(0.2);
        assertTrue(play.prey.leavesTrail());
        use(Kind.PALE_SKIN);
        assertFalse(play.prey.leavesTrail());
        assertNull(play.own.hand);
        air.setAge(air.age() + com.example.abyss.item.Numbers.SKIN_LASTS + 5);
        run(0.2);
        assertTrue(play.prey.leavesTrail());
    }

    @Test
    void aSnufferTakesTheLampTheyHoldAndNothingThatIsDark() {
        play.own.hand = new Item(Kind.JOINT_PICK);
        assertNull(play.prey.snuffed());
        Item lamp = new Item(Kind.LAMP);
        play.own.hand = lamp;
        assertSame(lamp, play.prey.snuffed());
        assertNull(play.own.hand);
    }

    @Test
    void nothingMeetsSomebodyWhoIsFlying() {
        run(0.2);
        assertTrue(play.prey.there());
        player.flying = true;
        assertFalse(play.prey.there());
        assertEquals(0, play.prey.struck(new com.example.abyss.mob.Attack("test", com.example.abyss.life.Cut.Way.WEIGHT, false, 0, 1, false, 5, com.example.abyss.mob.Attack.Stopped.TURNED, false, "x"), 1, 0, 0, 5));
    }

    @Test
    void whoGoesSoftlyIsSlower() {
        player.yaw = 180; // away from the edge
        run(0.3);
        input.forward = 1;
        run(1);
        double walks = -player.vx;
        input.descend = true;
        run(1);
        assertTrue(player.soft);
        assertTrue(-player.vx < walks * 0.7 && -player.vx > 0.5, player.vx + " of " + walks);
    }

    @Test
    void itIsAllKept() throws IOException {
        play.prey.thunder = true;
        use(Kind.PALE_SKIN);
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        play.writePit(new DataOutputStream(b));
        play.prey.thunder = false;
        play.readPit(new DataInputStream(new ByteArrayInputStream(b.toByteArray())));
        assertTrue(play.prey.thunder);
        assertFalse(play.prey.leavesTrail());
    }

    /** Seconds until less than so much of the silk is left, twisting left and right in turn or only pulling one way; or -1. */
    private double loose(float until, boolean turns) {
        for (int i = 0; i < 90 * 60; i++) {
            input.strafe = turns && i / 25 % 2 == 0 ? -1 : 1;
            run(0.01); // one tick
            if (play.prey.swathed() < until) {
                return i / 60.0;
            }
        }
        return -1;
    }

    @Test
    void leftAndRightInTurnGetsThemOutOfTheSilkAndNothingElseDoes() {
        play.prey.swathe(1);
        assertEquals(-1, loose(0.99f, false), "it came off by itself");
        double arms = loose(Prey.ARMS, true);
        assertFalse(play.bound(), "their arms are out");
        assertTrue(play.laid() > 0.9f, "they still lie there");
        double all = arms + loose(0.001f, true);
        System.out.printf("[silk] arms out after %.0f s, all off after %.0f s%n", arms, all);
        assertTrue(arms > 7 && arms < 13, "arms after " + arms);
        assertTrue(all > 12 && all < 18, "all after " + all);
    }

    @Test
    void whileItIsWoundRoundThemTwistingIsNoUse() {
        play.prey.swathe(0.5f);
        for (int i = 0; i < 180; i++) {
            input.strafe = i / 25 % 2 == 0 ? -1 : 1;
            play.prey.swathe(1 / 510f);
            run(0.01); // one tick
        }
        assertEquals(0.5f + 180 / 510f, play.prey.swathed(), 0.01f);
    }
}
