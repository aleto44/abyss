package com.example.abyss.play;

import com.example.abyss.entity.Player;
import com.example.abyss.entity.PlayerInput;
import com.example.abyss.item.Device;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.life.Cut;
import com.example.abyss.life.Folk;
import com.example.abyss.life.Life;
import com.example.abyss.life.Person;
import com.example.abyss.life.Touch;
import com.example.abyss.sound.Noises;
import com.example.abyss.mob.Pit;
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
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What the first artifacts do to people and creatures: whom The Nail holds, what the Joint Pick opens, who goes up in water that falls up, and whom noon blinds. */
@Tag("slow")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@Execution(ExecutionMode.SAME_THREAD)
class NailTest {

    private static final long SEED = 7;
    private static final float TICK = 1 / 60f;
    private static final int HIGH = 14;
    private static final int WAIST = 1;

    private final World world = new World();
    private final Air air = new Air(SEED);
    private final PlayerInput input = new PlayerInput();
    private Life life;
    private Powers powers;
    private Folk folk;
    private Player player;
    private Play play;
    private Town town;
    private double[] at;

    @BeforeAll
    void wake() throws InterruptedException {
        WorldEdits edits = new WorldEdits();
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
        int cx = (int) Math.floor(at[0]) >> 5;
        int cz = (int) Math.floor(at[2]) >> 5;
        for (int x = cx - 2; x <= cx + 2; x++) {
            for (int z = cz - 2; z <= cz + 2; z++) {
                for (int y = HIGH - 1; y <= HIGH + 2; y++) {
                    world.putChunk(Chunk.uniform(x, y, z, y < HIGH ? VoxelType.STONE : VoxelType.AIR));
                }
            }
        }
    }

    @BeforeEach
    void arrive() {
        if (town != null) {
            play.spar("none", false);
            folk.leave(town);
        }
        player = new Player(0, 0, 0);
        play = new Play(world, player, air, powers, SEED);
        play.arrive(folk, SEED);
        play.meets(new Pit(42, new Noises()));
        town = play.town;
        player.teleport(at[0], HIGH * Chunk.SIZE, at[2]);
        player.yaw = player.pitch = 0;
        run(0.05);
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

    private void run(double seconds) {
        for (int i = 0; i < seconds * 60; i++) {
            play.looks(TICK);
            air.tick(TICK);
            player.tick(world, input, TICK);
            play.tick(TICK);
        }
    }

    private Person partner(String what) {
        assertNull(play.spar(what, false, null));
        Person p = town.sparring();
        assertNotNull(p);
        return p;
    }

    /** A blow of theirs with what they hold, at what is ahead. */
    private void strikes(float pitch) {
        player.pitch = pitch;
        play.look(player.x, player.y + Player.EYE_HEIGHT, player.z, (float) Math.cos(Math.toRadians(pitch)), (float) Math.sin(Math.toRadians(pitch)), 0);
        play.strike();
        run(0.7);
    }

    private Device nail() {
        return play.devices.stream().filter(d -> d.kind() == Kind.NAIL).findFirst().orElse(null);
    }

    @Test
    void whoeverIsNailedGetsNoFurtherUntilItIsPulledOut() {
        play.own.hand = new Item(Kind.NAIL);
        Person p = partner("fight");
        for (int i = 0; i < 4 && nail() == null; i++) {
            strikes(-20);
        }
        Device d = nail();
        assertNotNull(d, "it went in and stayed");
        assertNull(play.own.hand, "and is in their hand no more");
        assertFalse(p.dead());
        double most = 0;
        player.teleport(at[0] - 12, player.y, at[2]); // that one would come after them
        for (int i = 0; i < 60 * 4; i++) {
            run(TICK);
            most = Math.max(most, Math.hypot(p.x() - d.x, p.z() - d.z));
        }
        assertTrue(most < 1.2, "got " + most + " away from it");
        folk.flings(town, p, 20, 8, 0);
        run(1.5);
        assertTrue(Math.hypot(p.x() - d.x, p.z() - d.z) < 1.2, "nothing tears it out");
        player.teleport(d.x - 1.6, HIGH * Chunk.SIZE, d.z);
        look(d);
        assertEquals(Aim.What.DEVICE, play.aim.what());
        play.interact();
        assertEquals(Kind.NAIL, play.own.hand.kind());
        assertNull(nail());
        play.own.hand = null;
        player.teleport(at[0] - 14, HIGH * Chunk.SIZE, at[2]);
        run(4);
        assertTrue(Math.hypot(p.x() - d.x, p.z() - d.z) > 1.5, "free again");
    }

    /** Whoever comes down from high up lies on the air on the way, and hits the ground dead; and a fall of a few blocks is no such thing. */
    @Test
    void whoeverFallsFromHighUpDiesOnTheGround() {
        int[] heard = new int[1];
        com.example.abyss.life.Folk.Splat was = folk.splat;
        folk.splat = (x, y, z, speed) -> heard[0]++;
        try {
            Person p = partner("fight");
            folk.flings(town, p, 0, 9, 0);
            run(2);
            assertFalse(p.dead(), "a tumble");
            folk.flings(town, p, 0, 48, 0);
            run(2);
            assertFalse(p.dead(), "still in the air");
            assertTrue(p.y() > HIGH * Chunk.SIZE + 20);
            run(4);
            assertTrue(p.dead());
            assertEquals(1, heard[0]);
            assertEquals(HIGH * Chunk.SIZE, p.y(), 0.3);
        } finally {
            folk.splat = was;
        }
    }

    private void look(Device d) {
        double dx = d.x - player.x;
        double dy = d.y - player.y - Player.EYE_HEIGHT;
        double dz = d.z - player.z;
        double n = Math.sqrt(dx * dx + dy * dy + dz * dz);
        play.look(player.x, player.y + Player.EYE_HEIGHT, player.z, (float) (dx / n), (float) (dy / n), (float) (dz / n));
    }

    @Test
    void theNailLiesThereWhenWhoeverWasOnItIsGone() {
        play.own.hand = new Item(Kind.NAIL);
        Person p = partner("person");
        for (int i = 0; i < 4 && nail() == null; i++) {
            strikes(-20);
        }
        Device d = nail();
        assertNotNull(d);
        folk.gone(town, p, false);
        run(2);
        assertNull(nail());
        assertTrue(play.lying.all().stream().anyMatch(l -> l.item.kind() == Kind.NAIL && Math.hypot(l.x - d.x, l.z - d.z) < 1));
    }

    @Test
    void aCreatureIsHeldAsWell() {
        play.own.hand = new Item(Kind.NAIL);
        String wrong = play.spar("goat", true, null);
        assertNull(wrong);
        run(0.2);
        for (int i = 0; i < 6 && nail() == null; i++) {
            strikes(-20);
        }
        Device d = nail();
        assertNotNull(d);
        run(5);
        assertTrue(!play.prey.pit.around(d.x, d.y, d.z, 2.5).isEmpty(), "it hasn't run off");
        assertNotNull(nail());
    }

    @Test
    void whereTheJointPickHasBeenAnotherWeaponGoesIn() {
        play.own.hand = new Item(Kind.JOINT_PICK);
        Person p = partner("guard");
        assertTrue(hits(p, Kind.KNIFE, true).glanced, "a knife slides off");
        assertFalse(hits(p, Kind.JOINT_PICK, false).glanced);
        assertFalse(hits(p, Kind.KNIFE, true).glanced, "and goes in where it is open");
    }

    private Cut hits(Person p, Kind with, boolean stab) {
        folk.touch(p, p.x() - 1.5, p.y() + 1, p.z(), 1, 0, 0, 3);
        float[] on = {1, 0, 0};
        Cut c = new Cut(with, false, stab, 1, on, on, p.x(), p.y() + 1, p.z(), new Touch.Spot(WAIST, 1, 0, 38, 4), play.blade.strewn);
        folk.cut(town, p, c);
        return c;
    }

    @Test
    void whoStandsInTheWaterGoesUpAndComesDownAgain() {
        Person p = partner("person");
        double floor = p.y();
        play.devices.add(new Device(new Item(Kind.UPWARD_BUCKET), p.x(), floor, p.z(), 0, air.age(), floor + 12));
        double top = floor;
        for (int i = 0; i < 60 * 8; i++) {
            run(TICK);
            top = Math.max(top, p.y());
        }
        assertTrue(top > floor + 8, "got " + (top - floor) + " up");
        assertEquals(floor, p.y(), 0.3);
        assertTrue(Math.hypot(p.x() - play.devices.getFirst().x, p.z() - play.devices.getFirst().z) > 1);
    }

    @Test
    void noonBlindsWhoLooksIntoItInTheDark() {
        air.day.set(0, air.age());
        run(0.1);
        play.own.hand = new Item(Kind.BOTTLED_NOON);
        Person p = partner("fight");
        run(1);
        play.glow.noon.left = play.glow.noon.most;
        assertFalse(folk.blinded(p));
        play.use(true, true, player.x, player.y + 1.6, player.z, 1, 0, 0, TICK);
        assertTrue(play.glow.noon.on);
        run(0.5);
        assertTrue(folk.blinded(p));
        air.day.set(10, air.age());
    }
}
