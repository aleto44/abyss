package com.example.abyss.life;

import com.example.abyss.item.Creature;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.zip.GZIPInputStream;

/**
 * The creatures of the layers as they were drawn in {@code docs/game/mockups/delver.html}, standing still: what the knowledge book's drawings are made from
 * until they live in the world and have joints to move with. Each is a file of cubes in {@code creatures/}: its size, its colours, and which of them
 * every cube has, layer by layer from below. Any thread may ask.
 */
final class Drawn {

    private Drawn() {
    }

    /** Its cubes, as one piece. Made anew each time: a drawing is made once. */
    static Figure figure(Creature c) {
        String file = "/creatures/" + c.name().toLowerCase(java.util.Locale.ROOT).replace("_", "") + ".vox";
        try (InputStream raw = Drawn.class.getResourceAsStream(file)) {
            if (raw == null) {
                throw new IllegalStateException("No " + file);
            }
            DataInputStream in = new DataInputStream(new GZIPInputStream(raw));
            int w = in.readUnsignedByte();
            int h = in.readUnsignedByte();
            int d = in.readUnsignedByte();
            int[] colours = new int[in.readUnsignedByte()];
            for (int i = 0; i < colours.length; i++) {
                colours[i] = in.readInt();
            }
            byte[] cubes = in.readNBytes(w * h * d);
            Sculpt q = new Sculpt();
            q.joint(0, 0, 0);
            q.put(Sculpt.field(0, 0, 0, w, h, d, (x, y, z) -> at(cubes, w, h, d, x, y, z) != 0), (x, y, z) -> colours[at(cubes, w, h, d, x, y, z) - 1]);
            return q.finish(1);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static int at(byte[] cubes, int w, int h, int d, float x, float y, float z) {
        int i = (int) Math.floor(x);
        int j = (int) Math.floor(y);
        int k = (int) Math.floor(z);
        return i < 0 || j < 0 || k < 0 || i >= w || j >= h || k >= d ? 0 : cubes[(j * d + k) * w + i];
    }

    /** The side it shows best. */
    static float yaw(Creature c) {
        return switch (c) {
            case CLIFF_TERN, LAMPMOTH -> 0.6f;
            case SNUFFER, PACKWEARER, FOLLOWER -> 0.65f;
            case STUMP -> 0.35f;
            case MOSS_OX, LISTENER, LEAFWHALE -> 0.75f;
            case CURTAIN_CAT, LIMPET, SEAMSNAKE, UNDERSWINGER -> 0.35f;
            case ISLEHOPPER -> 1f;
            case TUMBLER, FLOATER, PODFALL, VENT_WORMS -> 0.4f;
            case GLIDER, STILTWALKER -> 0.6f;
            case NET_SPINNER, GLASS_CRAB -> 0.5f;
            case FALSE_SHELF -> 0.55f;
            case LOGBACK -> 0.7f;
            case SECOND_SHORE -> 0.45f;
            case HOLDFAST -> -0.45f;
            case KETTLEBACK -> 0.8f;
            default -> 0.9f;
        };
    }

    /** How far from above it is seen. */
    static float pitch(Creature c) {
        return switch (c) {
            case STAIRGOAT, MOSS_OX, TUMBLER, STILTWALKER -> 0.2f;
            case CURTAIN_CAT, UNDERSWINGER -> 0.1f;
            case ISLEHOPPER, SEAMSNAKE -> 0.12f;
            case LIMPET, FLOATER, LISTENER, LEAFWHALE -> 0.25f;
            case GLIDER, CLIFF_TERN, LAMPMOTH -> 0.75f;
            case NET_SPINNER -> 0.62f;
            case FALSE_SHELF, LOGBACK -> 0.4f;
            case PODFALL -> 0.05f;
            case SECOND_SHORE -> 0.45f;
            case HOLDFAST -> 0.15f;
            case VENT_WORMS -> 0.3f;
            case GLASS_CRAB -> 0.35f;
            case KETTLEBACK -> 0.28f;
            default -> 0.2f;
        };
    }
}
