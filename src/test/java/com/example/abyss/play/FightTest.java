package com.example.abyss.play;

import com.example.abyss.entity.Player;
import com.example.abyss.entity.PlayerInput;
import com.example.abyss.item.Injuries;
import com.example.abyss.item.Injuries.Part;
import com.example.abyss.item.Injuries.State;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.life.Cut;
import com.example.abyss.life.Folk;
import com.example.abyss.life.Hide;
import com.example.abyss.life.Life;
import com.example.abyss.life.Person;
import com.example.abyss.life.Touch;
import com.example.abyss.life.Weapon;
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

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Every weapon on somebody who came for practice, and what blows do to whoever plays: on a floor of stone high over the town, with nothing else about. */
@Tag("slow")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@Execution(ExecutionMode.SAME_THREAD)
class FightTest {

    private static final long SEED = 7;
    private static final float TICK = 1 / 60f;
    private static final int HIGH = 14;
    private static final int WAIST = 1, NECK = 2, SHOULDER_L = 3, ELBOW_R = 6, KNEE_L = 8;
    /** A place on each of them, in the units bodies are made in. */
    private static final float[][] PLACES = {{WAIST, 0, 38, 4}, {NECK, 0, 50, 3}, {SHOULDER_L, 9, 36, 0}, {ELBOW_R, -9.5f, 28, 1}, {KNEE_L, 3, 9, 1}};

    private final World world = new World();
    private final Air air = new Air(SEED);
    private final WorldEdits edits = new WorldEdits();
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
        town = play.town;
        player.teleport(at[0], HIGH * Chunk.SIZE, at[2]);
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

    private void run(double seconds) {
        for (int i = 0; i < seconds * 60; i++) {
            play.looks(TICK);
            air.tick(TICK);
            player.tick(world, input, TICK);
            play.tick(TICK);
        }
    }

    private Person partner(String what, Kind theirs) {
        assertNull(play.spar(what, false, theirs));
        Person p = town.sparring();
        assertNotNull(p);
        return p;
    }

    private Cut lands(Person p, Kind with, float[] place, boolean heavy, boolean stab, Item flew) {
        folk.touch(p, p.x() - 1.5, p.y() + 1, p.z(), 1, 0, 0, 3); // so that it is known how they stand
        float[] on = {1, 0, 0};
        Cut c = new Cut(with, heavy, stab, 1, stab ? on : new float[]{0, 0, 1}, on, p.x(), p.y() + 1, p.z(), new Touch.Spot((int) place[0], 1, place[1], place[2], place[3]), play.blade.strewn);
        c.flew = flew != null;
        c.thrown = flew;
        folk.cut(town, p, c);
        return c;
    }

    @Test
    void everyPartOfSomebodyAnswersEveryWeapon() {
        List<String> wrong = new ArrayList<>();
        for (String who : new String[]{"person", "guard"}) {
            for (Weapon w : Weapon.values()) {
                for (float[] place : PLACES) {
                    for (int how = 0; how < 3; how++) {
                        Person p = partner(who, null);
                        Cut c = lands(p, w.kind, place, how == 1, how == 2, null);
                        String what = who + ", joint " + (int) place[0] + ", " + w + (how == 1 ? " heavy" : how == 2 ? " thrust" : " quick") + ": ";
                        if (p.health() >= 1) {
                            wrong.add(what + "isn't felt");
                        }
                        if (c.way.breaks() && (c.severed || c.opens())) {
                            wrong.add(what + "cuts");
                        }
                        if (c.met == Hide.PLATE && c.way == Cut.Way.WEIGHT && !(c.glanced && c.answer.trace() == Hide.Trace.DENT)) {
                            wrong.add(what + "ought to bang off and leave a dent");
                        }
                        if (place[0] >= SHOULDER_L && p.dead()) {
                            wrong.add(what + "nobody dies of an arm or a leg");
                        }
                        if (w.spares() && p.dead()) {
                            wrong.add(what + "ought to knock out, not kill");
                        }
                    }
                }
                play.blade.strewn.clear();
            }
        }
        assertEquals(List.of(), wrong);
    }

    @Test
    void aHammerBreaksTheArmAndWhatItHeldFalls() {
        Person p = partner("fight", Kind.AXE);
        assertEquals(Kind.AXE, p.weapon());
        Cut c = lands(p, Kind.HAMMER, PLACES[3], true, false, null);
        assertTrue(c.broke && !c.severed);
        assertEquals(2, p.wound(Part.RIGHT_ARM));
        assertNull(p.weapon(), "it lets go");
        assertFalse(p.dead());
    }

    @Test
    void theirLegsGiveWayUnderWhatIsMeantForThat() {
        assertTrue(lands(partner("person", null), Kind.HAMMER, PLACES[4], true, false, null).felled, "a broken leg");
        Person p = partner("person", null);
        Cut c = lands(p, Kind.STAFF, PLACES[4], true, false, null);
        assertTrue(c.felled && !c.broke, "a staff only sweeps it away");
        assertFalse(lands(partner("person", null), Kind.STAFF, PLACES[4], false, false, null).felled, "not with a quick one");
        assertFalse(lands(partner("person", null), Kind.SWORD, PLACES[0], true, false, null).felled, "a blade has no weight");
    }

    @Test
    void arrowsStayInFleshAndGlanceOffPlates() {
        Person p = partner("person", null);
        assertTrue(lands(p, Kind.ARROW, PLACES[0], false, true, new Item(Kind.ARROW)).stuck);
        assertTrue(p.wound(Part.BODY) > 0);
        assertTrue(lands(p, Kind.ARROW, PLACES[4], false, true, new Item(Kind.ARROW)).stuck);
        Cut c = lands(partner("guard", null), Kind.ARROW, PLACES[0], false, true, new Item(Kind.ARROW));
        assertTrue(c.glanced && !c.stuck, "off a plate");
    }

    /** Drawn with the left button and loosed when that is let go, at somebody ten blocks off. */
    private float hurts(Item worn, Cut.Way way, Kind with, int times) {
        play.own.injuries.clear();
        if (worn == null) {
            play.own.undress(Kind.Part.BODY);
            play.own.bag.empty();
        } else {
            play.own.clothe(worn);
        }
        int back = 0;
        for (int i = 0; i < times; i++) {
            back += town.hurt(new com.example.abyss.life.Hit(with, way, false, 10, Part.BODY, player.x + 1, player.z, null)) ? 1 : 0;
        }
        return back;
    }

    @Test
    void ironThrowsASwordBackAndIsMarkedByIt() {
        assertEquals(0, hurts(null, Cut.Way.EDGE, Kind.SWORD, 6));
        assertTrue(play.own.injuries.any());
        town.rests();
        arrive();
        assertTrue(hurts(new Item(Kind.PLATES), Cut.Way.EDGE, Kind.SWORD, 6) >= 5);
        assertFalse(play.own.injuries.any());
        Item worn = play.own.clothed(Kind.Part.BODY);
        assertTrue(worn.marked(0) > 0 && worn.marked(1) == 0, "in front, where it was hit");
        run(5);
        assertEquals(worn, play.own.clothed(Kind.Part.BODY));
        arrive();
        hurts(new Item(Kind.PLATES), Cut.Way.WEIGHT, Kind.HAMMER, 6);
        assertTrue(play.own.injuries.any(), "a hammer is felt through it");
        assertTrue(play.own.clothed(Kind.Part.BODY).marked(0) > 0.25f);
    }

    @Test
    void aBowIsDrawnLoosedAndRunsOut() {
        Person p = partner("person", null);
        double was = player.x;
        player.teleport(p.x() - 9, player.y, p.z());
        player.yaw = 0;
        player.pitch = 0;
        play.own.hand = new Item(Kind.BOW);
        play.own.take(new Item(Kind.ARROW, 1, ""));
        play.press(true);
        run(1.5);
        assertTrue(play.aiming.draw() > 0.95f, "drawn: " + play.aiming.draw());
        play.press(false);
        run(0.1);
        assertEquals(1, play.aiming.shots.all().size());
        run(1);
        assertEquals(0, play.aiming.shots.all().size());
        assertTrue(p.health() < 1, "it met them");
        play.press(true);
        run(0.3);
        assertTrue(play.aiming.draw() < 0, "there are no more");
        play.press(false);
    }

    @Test
    void aClickIsABlowWhenSomebodyStandsThereAndWorkWhenNot() {
        play.own.hand = new Item(Kind.PICK);
        player.pitch = -10;
        player.teleport(at[0] - 25, player.y, at[2] - 25); // whoever came before is still about
        player.yaw = 180;
        assertFalse(play.blade.faces(), "nobody there");
        partner("person", null);
        assertTrue(play.blade.faces());
    }

    @Test
    void aShoveSendsThemBack() {
        play.own.hand = new Item(Kind.SWORD);
        Person p = partner("person", null);
        double x = p.x();
        play.blade.shoves();
        run(1);
        assertTrue(p.x() - x > 0.4, "they went " + (p.x() - x));
        assertEquals(1, p.health(), 1e-4f, "it hurts nobody");
    }

    /** Sets somebody going at them who hits back, and says once it is so; false if it isn't within so many seconds. */
    private boolean until(double seconds, java.util.function.BooleanSupplier so) {
        for (int i = 0; i < seconds * 20; i++) {
            if (so.getAsBoolean()) {
                return true;
            }
            run(0.05);
        }
        return so.getAsBoolean();
    }

    /** Takes away or puts back the floor behind them, so many blocks deep. */
    private void pit(int deep, boolean gone) {
        int x = (int) Math.floor(at[0]) - 3;
        int z = (int) Math.floor(at[2]);
        for (int dx = -3; dx <= 0; dx++) {
            for (int dz = -6; dz <= 6; dz++) {
                for (int k = 1; k <= deep; k++) {
                    world.setBlock(x + dx, HIGH * Chunk.SIZE - k, z + dz, gone ? VoxelType.AIR : VoxelType.STONE);
                }
            }
        }
    }

    @Test
    void whoeverHasADropBehindThemIsPushedOverIt() {
        pit(5, true);
        try {
            play.own.hand = new Item(Kind.SWORD);
            player.teleport(at[0] - 1.2, HIGH * Chunk.SIZE, at[2]);
            Person p = partner("fight", Kind.AXE);
            assertTrue(until(12, () -> player.y < HIGH * Chunk.SIZE - 2), "they still stand at " + (player.x - at[0]));
            assertTrue(p.y() > HIGH * Chunk.SIZE - 1, "and whoever did it doesn't go along");
        } finally {
            pit(5, false);
        }
    }

    /** Down there nobody would come out of it: that isn't what they are after. */
    @Test
    void theyArePushedWhereItKillsThemToo() {
        pit(20, true);
        try {
            player.teleport(at[0] - 1.2, HIGH * Chunk.SIZE, at[2]);
            partner("fight", null);
            assertTrue(until(12, () -> player.y < HIGH * Chunk.SIZE - 2));
        } finally {
            pit(20, false);
        }
    }

    @Test
    void inTheDarkTheyGoForTheLight() {
        air.day.set(23, air.age());
        run(0.05); // so that they know it is night
        try {
            play.own.hooks.add(new Item(Kind.LAMP));
            partner("fight", null);
            assertTrue(until(40, () -> play.own.hooks.isEmpty()), "it still hangs there");
            assertTrue(play.lying.all().stream().anyMatch(l -> l.item.kind() == Kind.LAMP), "it lies somewhere");
        } finally {
            air.day.set(10, air.age());
        }
    }

    @Test
    void threeOfThemComeFromAllSides() {
        play.own.hand = new Item(Kind.SWORD);
        List<Person> before = List.copyOf(folk.near());
        partner("gang", Kind.AXE);
        List<Person> all = folk.near().stream().filter(p -> !before.contains(p) && Math.hypot(p.x() - player.x, p.z() - player.z) < 8 && Math.abs(p.y() - player.y) < 2).toList();
        assertEquals(3, all.size());
        assertTrue(until(8, () -> all.stream().anyMatch(p -> p.x() < player.x - 0.4)), "somebody gets behind them");
        assertTrue(all.stream().anyMatch(p -> p.x() > player.x), "and somebody stays before them");
    }

    @Test
    void whoHasHadEnoughGivesUpAndIsLeftAlone() {
        play.own.hand = new Item(Kind.SWORD);
        Person p = partner("fight", Kind.AXE);
        run(1.5);
        for (int i = 0; i < 6 && !p.yields(); i++) {
            lands(p, Kind.STAFF, PLACES[0], true, false, null);
        }
        assertTrue(p.yields(), "at " + p.health());
        assertTrue(p.health() > 0);
        assertTrue(play.lying.all().stream().anyMatch(l -> l.item.kind() == Kind.AXE), "what they had falls");
        run(5);
        assertTrue(p.yields(), "and it stays so");
    }

    /** What is long is no use so near: whoever fights with it keeps somebody off. */
    @Test
    void whoeverHasASpearStepsBack() {
        play.own.hand = new Item(Kind.SWORD);
        Person p = partner("fight", Kind.SPEAR);
        double near = Math.hypot(p.x() - player.x, p.z() - player.z);
        run(3); // of which they wait one before they begin
        double with = Math.hypot(p.x() - player.x, p.z() - player.z);
        assertTrue(with > near + 0.3, "from " + near + " to " + with);
    }

    @Test
    void withOneArmThereIsNoBowAndNothingForTwoHands() {
        play.own.hand = new Item(Kind.BOW);
        play.own.take(new Item(Kind.ARROW, 5, ""));
        assertTrue(play.aiming.bow());
        assertTrue(play.own.injuries.lose(Part.LEFT_ARM));
        play.lost(Part.LEFT_ARM);
        assertEquals(State.GONE, play.own.injuries.of(Part.LEFT_ARM));
        assertFalse(play.aiming.bow());
        play.own.hand = new Item(Kind.SWORD);
        assertTrue(play.own.injuries.lose(Part.RIGHT_ARM));
        play.lost(Part.RIGHT_ARM);
        assertNull(play.own.hand, "it goes with the arm");
        run(0.5);
        play.press(true);
        run(0.2);
        play.press(false);
        run(0.3);
        assertFalse(play.blade.swing().cuts(), "with no arms there are no blows");
    }

    @Test
    void whatIsGoneGrowsBackAStepAtATime() {
        Injuries i = new Injuries();
        assertFalse(i.lose(Part.HEAD), "nobody goes on without one");
        assertTrue(i.lose(Part.LEFT_LEG));
        assertFalse(i.lose(Part.LEFT_LEG));
        assertFalse(i.harm(Part.LEFT_LEG, 5), "it never kills");
        assertTrue(i.bind(Part.LEFT_LEG), "a stump can be bandaged");
        assertEquals(State.GONE, i.of(Part.LEFT_LEG), "which grows nothing");
        for (State s : new State[]{State.BROKEN, State.HURT, State.FINE}) {
            i.heal(Part.LEFT_LEG, 1);
            assertEquals(s, i.of(Part.LEFT_LEG));
        }
    }

    @Test
    void wordsForEveryPartInEveryState() {
        for (Part p : Part.values()) {
            for (int n = 1; n < 4; n++) {
                Injuries i = new Injuries();
                boolean is = n == 3 ? i.lose(p) : !i.harm(p, n);
                assertTrue(!is || !i.says(p).isBlank());
            }
        }
    }

    @Test
    void whatWasDoneToPeopleIsKeptAndOlderWorldsAreRead() throws IOException {
        byte[] fresh = written();
        // Before wounds were kept there was no mark ahead of it.
        folk.read(new DataInputStream(new ByteArrayInputStream(Arrays.copyOfRange(fresh, 4, fresh.length))));
        Person p = partner("person", null);
        lands(p, Kind.SWORD, PLACES[3], true, false, null);
        lands(p, Kind.SWORD, PLACES[3], true, false, null);
        lands(p, Kind.ARROW, PLACES[4], false, true, new Item(Kind.ARROW));
        assertEquals(3, p.wound(Part.RIGHT_ARM));
        byte[] now = written();
        assertTrue(now.length > fresh.length);
        folk.read(new DataInputStream(new ByteArrayInputStream(now)));
        assertEquals(3, p.wound(Part.RIGHT_ARM), "it is gone after that as well");
    }

    private byte[] written() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        folk.write(new DataOutputStream(out));
        return out.toByteArray();
    }
}
