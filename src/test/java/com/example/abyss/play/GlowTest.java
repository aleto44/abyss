package com.example.abyss.play;

import com.example.abyss.entity.Player;
import com.example.abyss.entity.PlayerInput;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Loose;
import com.example.abyss.item.Numbers;
import com.example.abyss.light.Lights;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.air.Day;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.edit.Regrowth;
import com.example.abyss.world.edit.WorldEdits;
import com.example.abyss.world.power.Powers;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What a player has to see by at night: on a floor of stone, at eleven, without a moon. */
class GlowTest {

    private static final float TICK = 1 / 60f;

    private World world;
    private Air air;
    private Player player;
    private Play play;
    private Lights lights;
    private final PlayerInput input = new PlayerInput();
    private final List<Cue> heard = new ArrayList<>();
    private final Lights.Lit lit = new Lights.Lit();

    @BeforeEach
    void make() {
        world = new World();
        air = new Air(42);
        air.day.hold(23, true);
        WorldEdits edits = new WorldEdits();
        world.keepEdits(edits, air::age);
        Regrowth regrowth = new Regrowth(world, edits, (x, y, z) -> false, (x, y, z) -> { });
        Powers powers = new Powers(world, air, regrowth, (x, y, z) -> false, regrowth::changed);
        fill(0, VoxelType.AIR);
        fill(1, VoxelType.AIR);
        fill(-1, VoxelType.STONE);
        player = new Player(0.5, 0, 0.5);
        player.yaw = 0;
        play = new Play(world, player, air, powers, 42);
        play.hears((cue, x, y, z) -> heard.add(cue));
        lights = new Lights(world, null, null);
        run(0.2);
    }

    /** Nobody looks for what lies about there any more. */
    @AfterEach
    void leave() {
        play.finds.close();
    }

    private void fill(int cy, VoxelType what) {
        for (int cx = -3; cx <= 3; cx++) {
            for (int cz = -3; cz <= 3; cz++) {
                world.putChunk(Chunk.uniform(cx, cy, cz, what));
            }
        }
    }

    private void run(double seconds) {
        for (int i = 0; i < seconds * 60; i++) {
            air.tick(TICK);
            player.tick(world, input, TICK);
            play.tick(TICK);
        }
    }

    /** How lit it is so many blocks ahead of them. */
    private float ahead(double far) {
        lights.begin();
        play.lights(lights, 1);
        lights.begin();
        return lights.at(player.x + far, 1, player.z, lit).level;
    }

    @Test
    void eachLightReachesAsFarAsItSays() {
        float last = 0;
        for (Kind k : List.of(Kind.GLOWCAP, Kind.LAMP, Kind.TORCH)) {
            play.own.hand = new Item(k);
            float now = ahead(5);
            assertTrue(now > last, k + " is no stronger than the one before");
            assertEquals(0, ahead(Numbers.lights(k) + 2), k + " reaches too far");
            last = now;
        }
        play.own.hand = null;
        assertEquals(0, ahead(1));
        play.own.clothe(new Item(Kind.CAP_LAMP));
        assertTrue(ahead(4) > 0, "a candle on the head leaves both hands free");
    }

    @Test
    void aCoveredLanternLightsTheirFeetAndGivesNobodyAway() {
        play.own.hand = new Item(Kind.LAMP);
        assertTrue(play.glare() > Numbers.lights(Kind.LAMP), "it is seen from further than it lights");
        play.glow.cover();
        assertEquals(List.of(Cue.SHUTTER), heard);
        assertEquals(0, play.glare());
        assertEquals(0, ahead(5));
        assertTrue(ahead(0.8) > 0);
        play.glow.cover();
        assertTrue(ahead(5) > 0);
        play.own.hand = new Item(Kind.TORCH);
        play.glow.cover();
        assertFalse(play.glow.covered, "there is no covering a torch");
    }

    @Test
    void byDayNoLightGivesAnybodyAway() {
        air.day.hold(12, false);
        play.own.hand = new Item(Kind.TORCH);
        assertEquals(0, play.glare());
    }

    @Test
    void aTorchBurnsDownAndDrowns() {
        play.own.hand = new Item(Kind.TORCH);
        run(5);
        assertEquals(Numbers.TORCH_BURNS - 5, play.glow.torch, 0.5);
        play.glow.torch = 0.5f;
        run(1);
        assertNull(play.own.hand);
        assertEquals(Numbers.TORCH_BURNS, play.glow.torch);
        play.own.hand = new Item(Kind.TORCH);
        fill(0, VoxelType.WATER);
        run(1);
        assertNull(play.own.hand);
        assertTrue(heard.contains(Cue.HISS));
    }

    @Test
    void aThrownTorchGoesOnBurningWhereItLies() {
        play.own.hand = new Item(Kind.TORCH);
        run(1);
        play.glow.torch = 20;
        play.glow.thrown();
        assertNull(play.own.hand);
        run(3);
        Loose l = play.lying.all().getFirst();
        lights.begin();
        play.lights(lights, 1);
        lights.begin();
        assertTrue(lights.at(l.x + 2, 1, l.z, lit).level > 0.1f);
        assertEquals(l, lit.by);
        run(18);
        assertTrue(play.lying.all().isEmpty(), "it had twenty seconds left in it");
    }

    @Test
    void aFlareLightsAWideCircleForAShortWhile() {
        play.own.hand = new Item(Kind.FLARE);
        assertTrue(play.glow.use(play.own.hand, null));
        assertTrue(heard.contains(Cue.FLARE));
        run(4);
        Loose l = play.lying.all().getFirst();
        assertTrue(play.burns(l));
        lights.begin();
        play.lights(lights, 1);
        lights.begin();
        assertTrue(lights.at(l.x, 1, l.z + 25, lit).level > 0.02f);
        run(Numbers.FLARE_BURNS);
        assertTrue(play.lying.all().isEmpty());
    }

    @Test
    void theBottleFillsInTheSunAndEmptiesInTheDark() {
        play.own.hand = new Item(Kind.BOTTLED_NOON);
        play.glow.use(play.own.hand, null);
        assertFalse(play.glow.noon.on, "one that is found is empty");
        air.day.hold(12, false);
        run(Numbers.NOON_FILLS / 2 + 5);
        float half = play.glow.noon.left;
        assertTrue(half > Numbers.NOON_LASTS * 0.35f && half < Numbers.NOON_LASTS * 0.75f, half + " after half the time");
        air.day.hold(23, true);
        play.glow.use(play.own.hand, null);
        run(0.5);
        assertTrue(play.glow.noon.on);
        assertTrue(ahead(20) > 0.05f);
        run(Numbers.NOON_LASTS);
        assertFalse(play.glow.noon.on);
        assertEquals(0, play.glow.noon.left, 0.01);
    }

    @Test
    void theDarkLanternHidesWhoeverCarriesItAndEveryLightOfTheirs() {
        play.own.hand = new Item(Kind.DARK_LANTERN);
        play.own.clothe(new Item(Kind.CAP_LAMP));
        assertTrue(ahead(4) > 0);
        play.glow.use(play.own.hand, null);
        assertTrue(play.hidden());
        assertEquals(0, ahead(4));
        assertEquals(0, play.glare());
        float[] pool = new float[4];
        play.darkness(pool, 1);
        assertEquals(Numbers.DARK_FAR, pool[3]);
        play.own.hand = null;
        run(0.1);
        assertFalse(play.hidden(), "it stays with the lantern");
    }

    /** Out on bare rock nobody sleeps; between four walls of their own they do, and it is morning. */
    @Test
    void oneSleepsWhereItIsSafeUntilItGetsLight() {
        air.day.hold(Double.NaN, false);
        air.day.set(22, air.age());
        play.sleep.lie();
        assertFalse(play.sleep.on());
        assertFalse(play.note().isEmpty());
        long day = Day.dayOf(air.now());
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                for (int y = 0; y <= 4; y++) {
                    if (Math.abs(x) == 4 || Math.abs(z) == 4 || y == 4) {
                        world.setBlock(x, y, z, VoxelType.STONE);
                    }
                }
            }
        }
        // A room is one because something of theirs is built in it.
        play.own.pouch.put(com.example.abyss.item.Stuff.WOOD, 20);
        play.pouch();
        play.builds(com.example.abyss.build.Work.Sort.SHELF);
        double p = Math.toRadians(-40);
        play.look(player.x, player.y + Player.EYE_HEIGHT, player.z, (float) Math.cos(p), (float) Math.sin(p), 0);
        play.use(true, true, player.x, player.y + Player.EYE_HEIGHT, player.z, (float) Math.cos(p), (float) Math.sin(p), 0, TICK);
        assertEquals(1, play.works.all().size(), play.said());
        play.pouch();
        run(3);
        assertTrue(play.homes.home());
        run(12); // until they are calm
        double age = air.age();
        play.sleep.lie();
        assertTrue(play.sleep.on(), play.said());
        run(8);
        assertFalse(play.sleep.on());
        assertNotNull(play.note());
        assertTrue(air.hour() > 5 && air.hour() < 8, "it is " + air.hour());
        assertEquals(day + 1, Day.dayOf(air.now()));
        assertTrue(air.age() - age < 20, "nothing else went on meanwhile");
    }
}
