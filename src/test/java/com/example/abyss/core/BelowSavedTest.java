package com.example.abyss.core;

import com.example.abyss.entity.Player;
import com.example.abyss.item.Bag;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.life.Below;
import com.example.abyss.play.Play;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.edit.Regrowth;
import com.example.abyss.world.edit.WorldEdits;
import com.example.abyss.world.power.Powers;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** That what was opened in the shelters and abandoned places is saved with the rest. What opening one does is {@code RuinsTest}'s. */
class BelowSavedTest {

    private static final long SEED = 42;

    private static PlayMode mode() {
        World world = new World();
        Air air = new Air(SEED);
        WorldEdits edits = new WorldEdits();
        world.keepEdits(edits, air::age);
        Regrowth regrowth = new Regrowth(world, edits, (x, y, z) -> false, (x, y, z) -> { });
        return new PlayMode(new Play(world, new Player(0, 10, 0), air, new Powers(world, air, regrowth, (x, y, z) -> false, regrowth::changed), SEED));
    }

    /** One that knows what lies below, as the game does before it reads a save. */
    private static PlayMode knowing() {
        PlayMode m = mode();
        m.play.below(new Below(SEED));
        return m;
    }

    /** One box opened, with a coil of rope left in it. */
    private static byte[] opened() throws IOException {
        Bag box = new Bag(3, 2, false);
        box.add(new Item(Kind.COIL));
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            out.writeByte(1);
            out.writeInt(1);
            out.writeLong(1234567890123L);
            out.writeInt(box.wide);
            out.writeInt(box.high);
            box.write(out);
        }
        return bytes.toByteArray();
    }

    @Test
    void whatWasOpenedIsSavedWithTheRest() throws IOException {
        PlayMode m = knowing();
        m.restore(Map.of("below", opened()), 42);
        assertArrayEquals(opened(), m.keep().get("below"));
    }

    @Test
    void anOlderSaveHasNothingOpened() {
        Map<String, byte[]> saved = knowing().keep();
        byte[] none = saved.remove("below");
        PlayMode m = knowing();
        m.restore(saved, 42);
        assertArrayEquals(none, m.keep().get("below"));
    }

    @Test
    void untilItIsKnownWhatThereIsNothingIsSavedOfIt() {
        Map<String, byte[]> saved = mode().keep();
        assertFalse(saved.containsKey("below"));
        mode().restore(saved, 42);
    }
}
