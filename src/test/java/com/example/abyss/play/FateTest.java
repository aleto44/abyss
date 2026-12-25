package com.example.abyss.play;

import com.example.abyss.entity.Player;
import com.example.abyss.item.Hint;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Remains;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.edit.Regrowth;
import com.example.abyss.world.edit.WorldEdits;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.power.Powers;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Who is still there after somebody died, and what the next one gets of theirs. */
class FateTest {

    private final Air air = new Air(42);
    private final Play play = play();

    private Play play() {
        World world = new World();
        WorldEdits edits = new WorldEdits();
        world.keepEdits(edits, air::age);
        Regrowth regrowth = new Regrowth(world, edits, (x, y, z) -> false, (x, y, z) -> { });
        for (int cx = -1; cx <= 1; cx++) {
            for (int cz = -1; cz <= 1; cz++) {
                for (int cy = -1; cy <= 1; cy++) {
                    world.putChunk(Chunk.uniform(cx, cy, cz, cy < 0 ? VoxelType.STONE : VoxelType.AIR));
                }
            }
        }
        Play p = new Play(world, new Player(0.5, 0, 0.5), air, new Powers(world, air, regrowth, (x, y, z) -> false, regrowth::changed), 42);
        p.finds.close();
        return p;
    }

    /** They die, and nothing makes them again; the game was left meanwhile. */
    private void dies() {
        play.dies("You fell.");
        play.another(null);
    }

    private void lives() {
        play.give(new Item(Kind.JOINT_PICK));
        play.own.putOn(Kind.HEARTWOOD, -1e6);
        play.own.learn(Kind.NAIL);
        play.book.witnessed(Hint.EDGE_FALLS);
        play.book.note("THE_EDGE", "mind the gap");
    }

    @Test
    void inHardTheNextOneHasNothingAndFindsItWithTheDead() throws IOException {
        play.fate.begins(true);
        String first = play.fate.name();
        lives();
        dies();
        assertFalse(play.down());
        assertEquals(1, play.fate.nr());
        assertNotEquals(first, play.fate.name());
        assertEquals(first, play.fate.gone().getFirst().name);
        assertTrue(play.own.all().isEmpty() && !play.own.wears(Kind.HEARTWOOD) && !play.own.knows(Kind.NAIL));
        assertTrue(play.book.hints(Layer.THE_EDGE).isEmpty() && play.book.notes("THE_EDGE").isEmpty());
        // It is all with the body, over a save as well.
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        play.fate.write(new DataOutputStream(bytes));
        play.fate.read(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray())));
        Remains body = play.fallen.getFirst();
        assertTrue(body.all().stream().anyMatch(i -> i.kind() == Kind.JOINT_PICK));
        Item book = body.all().stream().filter(i -> i.kind() == Kind.BOOK).findFirst().orElseThrow();
        Fate.Gone g = play.fate.writer(body, book);
        assertEquals(first, g.name);
        play.fate.reads(play, g);
        assertTrue(play.own.knows(Kind.NAIL));
        assertFalse(play.own.wears(Kind.HEARTWOOD), "what had grown into them has not");
        assertEquals(1, play.book.notes("THE_EDGE").size());
        assertFalse(play.book.hints(Layer.THE_EDGE).isEmpty());
        assertNull(play.fate.writer(body, book), "it is read");
    }

    @Test
    void inNormalItGoesByWhetherTheyGaveTheirBlood() {
        play.fate.begins(false);
        assertFalse(play.fate.linked());
        lives();
        dies();
        assertEquals(1, play.fate.nr(), "nothing knew them");
        play.fate.bleeds();
        assertTrue(play.fate.linked() && !play.fate.hard());
        play.dies("You fell.");
        assertTrue(play.down() && play.fate.gone().size() == 1);
        assertEquals(2, play.fallen.size());
        Play old = play();
        assertTrue(old.fate.linked() && !old.fate.hard() && old.fate.nr() == 0, "who was there before anybody asked has given it long ago");
    }
}
