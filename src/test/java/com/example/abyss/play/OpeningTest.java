package com.example.abyss.play;

import com.example.abyss.entity.Player;
import com.example.abyss.entity.PlayerInput;
import com.example.abyss.item.Kind;
import com.example.abyss.life.Folk;
import com.example.abyss.life.Life;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.edit.Regrowth;
import com.example.abyss.world.edit.WorldEdits;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.gen.island.TownMap;
import com.example.abyss.world.power.Powers;
import com.example.abyss.world.voxel.VoxelData;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The first minutes of a world, with whoever fits the helmets, in a real town. */
@Tag("slow")
class OpeningTest {

    private static final long SEED = 7;
    private static final float TICK = 1 / 60f;

    private final World world = new World();
    private final Air air = new Air(SEED);
    private final PlayerInput input = new PlayerInput();
    private final TownMap map = TownMap.of(SEED);
    private Player player;
    private Play play;

    private void run(double seconds) {
        for (int i = 0; i < seconds * 60; i++) {
            air.tick(TICK);
            player.tick(world, input, TICK);
            play.tick(TICK);
        }
    }

    private static double off(double[] a, double[] b) {
        return Math.hypot(Math.hypot(a[0] - b[0], a[1] - b[1]), a[2] - b[2]);
    }

    private static String temper(Play p) {
        return p.opening.state().split(" ")[1];
    }

    @Test
    void theySitUntilTheyMoveAndWalkingOutIsRemembered() throws Exception {
        WorldEdits edits = new WorldEdits();
        world.keepEdits(edits, air::age);
        Regrowth regrowth = new Regrowth(world, edits, (x, y, z) -> false, (x, y, z) -> { });
        Powers powers = new Powers(world, air, regrowth, (x, y, z) -> false, (x, y, z) -> { });
        Life life = new Life(SEED);
        while (!life.ready()) {
            Thread.sleep(20);
        }
        Folk folk = life.folk(world);
        folk.patient = true;
        for (int i = 0; i < 1800; i++) {
            air.tick(0.5f);
        }
        double[] in = map.headquarters().at(60, 40);
        ProceduralGenerator generator = new ProceduralGenerator(SEED);
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                for (int y = -1; y <= 1; y++) {
                    int cx = ((int) Math.floor(in[0]) >> 5) + x;
                    int cy = (map.headquarters().y() >> 5) + y;
                    int cz = ((int) Math.floor(in[1]) >> 5) + z;
                    VoxelData d = generator.generateChunk(cx, cy, cz);
                    world.putChunk(Chunk.fromBlocks(cx, cy, cz, d.getBlocks(), d.fine().finish(d.getBlocks())));
                }
            }
        }
        player = new Player(0, 0, 0);
        play = new Play(world, player, air, powers, SEED);
        play.begins(false, map);
        play.arrive(folk, SEED);
        assertTrue(play.own.bagless() && play.own.all().isEmpty() && !play.fate.linked());
        run(9);
        assertTrue(play.opening.seated());
        assertTrue(play.opening.fitted(), "the helmet is on");
        assertFalse(play.town.spoken().isEmpty());
        // They tell of the helmet, clean the next one meanwhile, and go on to the bag: it is picked up once and put back, and never jumps.
        double[] was = play.opening.spare(map.headquarters(), 1);
        double[] table = was;
        double most = 0;
        int lifts = 0;
        for (int i = 0; i < 60 * 60 && !play.opening.state().contains("at BAG 2"); i++) {
            run(TICK);
            double[] now = play.opening.spare(map.headquarters(), 1);
            most = Math.max(most, Math.sqrt(Math.pow(now[0] - was[0], 2) + Math.pow(now[1] - was[1], 2) + Math.pow(now[2] - was[2], 2)));
            if (off(was, table) < 0.01 && off(now, table) >= 0.01) {
                lifts++;
            }
            was = now;
        }
        assertTrue(play.opening.state().contains("at BAG 2"), play.opening.state());
        assertEquals(1, lifts, "times the next helmet was picked up");
        assertTrue(most < 0.08, "the next helmet jumped " + most);
        assertTrue(off(was, table) < 0.01, "it is back on the table");
        // Nobody holds them; and the bag is theirs whenever they take it.
        play.opening.up();
        run(1.2);
        assertTrue(!play.opening.seated() && play.opening.view() == 1);
        assertEquals("NONE", temper(play));
        play.opening.takes();
        assertTrue(!play.own.bagless() && play.own.bag.coins() > 0 && play.own.all().stream().anyMatch(i -> i.kind() == Kind.LAMP));
        // Out of the door in the middle of a sentence.
        double[] out = map.headquarters().at(55.5, -10);
        player.teleport(out[0], map.headquarters().y() + 0.1, out[1]);
        run(1);
        String took = temper(play);
        assertFalse(took.equals("NONE"));
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        play.writeOpening(new DataOutputStream(bytes));
        folk.leave(play.town);
        play.finds.close();
        play = new Play(world, player, air, powers, SEED);
        play.readOpening(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray())), map);
        play.arrive(folk, SEED);
        run(1);
        assertEquals(took, temper(play), "they are like that for good");
        assertFalse(play.opening.seated());
        play.finds.close();
        life.close();
    }
}
