package com.example.abyss.world.edit;

import com.badlogic.gdx.utils.LongMap;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.VoxelType;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.channels.Channels;
import java.nio.channels.FileChannel;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * A saved world in one gzipped file: the seed, the world's age and clock, where the player is,
 * the levels of flowing water, every edit, what was left lying about, rubble still in the air, and named sections for whoever
 * else has something to keep: a player's things are one, apart from the world's. The terrain itself isn't saved: the seed makes
 * it again.
 */
public final class SaveFile {

    private static final int MAGIC = 0x41425953; // "ABYS"
    private static final int VERSION = 4;

    /** Everything in a save besides the edits and the water. */
    public record State(long seed, double age, float clock, double x, double y, double z,
                        float yaw, float pitch, boolean flying) {
    }

    /** What {@link #read} gives back. {@code water} maps {@code WaterFlow}'s packed blocks to levels. */
    public record Loaded(State state, WorldEdits edits, LongMap<Integer> water, List<Lying> lying,
                         List<Falling> falling, Map<String, byte[]> sections) {
    }

    /** Something left lying in the world: where, turned which way, and the world's age when it came to rest. */
    public record Lying(double x, double y, double z, float yaw, double since) {
    }

    /** A piece of rubble in the air: how it moves, where it broke off, how it looks, and the world's age then. */
    public record Falling(VoxelType type, double x, double y, double z, float vx, float vy, float vz,
                          double fromX, double fromY, double fromZ, int texels, int seed, float open,
                          float age, float hangs, double time) {
    }

    /** A save as it was at one moment, in the pieces it is written from one after the other. Nothing writes to them any more, so any thread can have it. */
    public record Encoded(List<byte[]> pieces) {
    }

    private SaveFile() {
    }

    /** The save as of now, before compression. Main thread: it reads the live edits. */
    public static Encoded encode(State s, WorldEdits edits, LongMap<Integer> water, List<Lying> lying,
                                List<Falling> falling) {
        return encode(s, edits, water, lying, falling, Map.of());
    }

    /** With {@code sections}, by name: what they hold is the business of whoever wrote them. */
    public static Encoded encode(State s, WorldEdits edits, LongMap<Integer> water, List<Lying> lying,
                                 List<Falling> falling, Map<String, byte[]> sections) {
        List<byte[]> pieces = new ArrayList<>();
        List<byte[]> chunks = edits.packed();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream(1 << 12);
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            out.writeInt(MAGIC);
            out.writeInt(VERSION);
            out.writeLong(s.seed);
            out.writeDouble(s.age);
            out.writeFloat(s.clock);
            out.writeDouble(s.x);
            out.writeDouble(s.y);
            out.writeDouble(s.z);
            out.writeFloat(s.yaw);
            out.writeFloat(s.pitch);
            out.writeBoolean(s.flying);
            out.writeInt(water.size);
            for (LongMap.Entry<Integer> e : new LongMap.Entries<Integer>(water)) {
                out.writeLong(e.key);
                out.writeByte(e.value);
            }
            // A chunk: where, how many, and for each its index, what was and is there, since when, its stage, and the cubes of a fine one.
            out.writeInt(chunks.size());
            pieces.add(bytes.toByteArray());
            pieces.addAll(chunks);
            bytes.reset();
            out.writeInt(lying.size());
            for (Lying l : lying) {
                out.writeDouble(l.x);
                out.writeDouble(l.y);
                out.writeDouble(l.z);
                out.writeFloat(l.yaw);
                out.writeDouble(l.since);
            }
            out.writeInt(falling.size());
            for (Falling f : falling) {
                out.writeByte(f.type.id());
                out.writeDouble(f.x);
                out.writeDouble(f.y);
                out.writeDouble(f.z);
                out.writeFloat(f.vx);
                out.writeFloat(f.vy);
                out.writeFloat(f.vz);
                out.writeDouble(f.fromX);
                out.writeDouble(f.fromY);
                out.writeDouble(f.fromZ);
                out.writeByte(f.texels);
                out.writeInt(f.seed);
                out.writeFloat(f.open);
                out.writeFloat(f.age);
                out.writeFloat(f.hangs);
                out.writeDouble(f.time);
            }
            out.writeInt(sections.size());
            for (Map.Entry<String, byte[]> e : sections.entrySet()) {
                out.writeUTF(e.getKey());
                out.writeInt(e.getValue().length);
                out.write(e.getValue());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e); // memory doesn't fail
        }
        pieces.add(bytes.toByteArray());
        return new Encoded(pieces);
    }

    /** Writes a save beside the old one and then swaps it in, so a crash never leaves half a file, nor does the power going out. */
    public static void write(Path file, Encoded save) throws IOException {
        Files.createDirectories(file.toAbsolutePath().getParent());
        Path next = file.resolveSibling(file.getFileName() + ".new");
        try (FileChannel to = FileChannel.open(next, StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING)) {
            GZIPOutputStream out = new GZIPOutputStream(new BufferedOutputStream(Channels.newOutputStream(to), 1 << 16), 1 << 13);
            for (byte[] piece : save.pieces) {
                out.write(piece);
            }
            out.finish();
            out.flush();
            to.force(true); // before the old one goes
        }
        try {
            Files.move(next, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(next, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    public static Loaded read(Path file) throws IOException {
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(
                new GZIPInputStream(Files.newInputStream(file))))) {
            if (in.readInt() != MAGIC) {
                throw new IOException("Not a saved world: " + file);
            }
            int version = in.readInt();
            if (version < 1 || version > VERSION) {
                throw new IOException("Saved world has format " + version + ", this game reads " + VERSION);
            }
            State state = new State(in.readLong(), in.readDouble(), in.readFloat(), in.readDouble(),
                    in.readDouble(), in.readDouble(), in.readFloat(), in.readFloat(), in.readBoolean());
            LongMap<Integer> water = new LongMap<>();
            for (int n = in.readInt(); n > 0; n--) {
                long block = in.readLong();
                water.put(block, (int) in.readByte());
            }
            WorldEdits edits = new WorldEdits();
            for (int c = in.readInt(); c > 0; c--) {
                long pos = in.readLong();
                for (int n = in.readInt(); n > 0; n--) {
                    int index = in.readShort();
                    byte was = in.readByte();
                    byte now = in.readByte();
                    double time = in.readDouble();
                    // Version 1 had no stages and no fine blocks.
                    byte stage = version == 1 ? WorldEdits.BY_HAND : in.readByte();
                    byte[] cubes = null;
                    if (now == VoxelType.FINE.id()) {
                        cubes = new byte[FineBlocks.CUBES];
                        in.readFully(cubes);
                    }
                    edits.put(pos, index, new WorldEdits.Edit(was, now, cubes, stage, time));
                }
            }
            List<Lying> lying = new ArrayList<>();
            for (int n = version == 1 ? 0 : in.readInt(); n > 0; n--) {
                lying.add(new Lying(in.readDouble(), in.readDouble(), in.readDouble(), in.readFloat(), in.readDouble()));
            }
            List<Falling> falling = new ArrayList<>();
            for (int n = version < 3 ? 0 : in.readInt(); n > 0; n--) {
                falling.add(new Falling(VoxelType.byId(in.readUnsignedByte()), in.readDouble(), in.readDouble(),
                        in.readDouble(), in.readFloat(), in.readFloat(), in.readFloat(), in.readDouble(),
                        in.readDouble(), in.readDouble(), in.readByte(), in.readInt(), in.readFloat(),
                        in.readFloat(), in.readFloat(), in.readDouble()));
            }
            Map<String, byte[]> sections = new LinkedHashMap<>();
            for (int n = version < 4 ? 0 : in.readInt(); n > 0; n--) {
                String name = in.readUTF();
                sections.put(name, in.readNBytes(in.readInt()));
            }
            return new Loaded(state, edits, water, lying, falling, sections);
        }
    }
}
