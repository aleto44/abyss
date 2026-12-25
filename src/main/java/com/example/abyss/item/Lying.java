package com.example.abyss.item;

import com.example.abyss.entity.Body;
import com.example.abyss.world.MovingGround;
import com.example.abyss.world.World;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** All that was dropped, set down or spilled anywhere in the world. Falls, comes to rest, and stays: it is saved with the world. */
public final class Lying {

    /** Further from the player than this nothing needs to fall. */
    private static final double NEAR = 160;

    private final List<Loose> all = new ArrayList<>();
    private final Function<Kind, double[]> size;

    /** @param size how wide and how tall a kind of thing is, in blocks */
    public Lying(Function<Kind, double[]> size) {
        this.size = size;
    }

    public List<Loose> all() {
        return all;
    }

    /** Puts a thing in the world, moving so fast. */
    public Loose drop(Item item, double x, double y, double z, float yaw, float vx, float vy, float vz, double age) {
        double[] s = size.apply(item.kind());
        Loose l = new Loose(item, x, y, z, yaw, s[0], s[1], age);
        l.vx = vx;
        l.vy = vy;
        l.vz = vz;
        all.add(l);
        return l;
    }

    public boolean take(Loose l) {
        return all.remove(l);
    }

    /** Something changed at a block: what lies near it may fall. */
    public void wake(int x, int y, int z) {
        for (Loose l : all) {
            if (!l.rides() && Math.abs(l.x - x) < 3 && Math.abs(l.z - z) < 3 && l.y - y > -2 && l.y - y < 4) {
                l.rests = false;
                l.checked = false;
                l.sticks = false;
            }
        }
    }

    /** How fast time goes by for what isn't at rest. */
    public com.example.abyss.world.power.Powers.Paced paced = (who, x, y, z, fast) -> 1;

    /** @param ground what moves and can be lain on, at so many seconds of the world's air; or null */
    public void tick(World world, float dt, double px, double py, double pz, MovingGround ground, float seconds) {
        for (Loose l : all) {
            if (l.rides()) {
                if (ground != null) {
                    l.ride(ground, seconds, dt, Math.abs(l.x - px) < 60 && Math.abs(l.y - py) < 60 && Math.abs(l.z - pz) < 60);
                }
                continue;
            }
            if (l.rests) {
                l.prevX = l.x;
                l.prevY = l.y;
                l.prevZ = l.z;
                continue;
            }
            if (Math.abs(l.x - px) > NEAR || Math.abs(l.y - py) > NEAR || Math.abs(l.z - pz) > NEAR) {
                continue;
            }
            if (!l.checked && !l.waitingForChunks) {
                // What the world grew or was built over comes out on top.
                l.checked = true;
                for (int up = 0; up < 8 && Body.overlapsSolid(world, l.x - 0.05, l.y + 0.02, l.z - 0.05, l.x + 0.05, l.y + 0.06, l.z + 0.05); up++) {
                    l.teleport(l.x, Math.floor(l.y * 4 + 1.01) / 4, l.z);
                }
            }
            double y = l.y;
            double flew = Math.abs(l.vx) + Math.abs(l.vz);
            double rose = l.vy;
            l.tick(world, dt * paced.at(l, l.x, l.y, l.z, 0), ground, seconds);
            if (l.rides()) {
                continue;
            }
            if (l.item.kind() == Kind.GLOWCAP && (flew > 1 && Math.abs(l.vx) + Math.abs(l.vz) < flew * 0.6 || rose > 1 && l.vy <= 0)) {
                l.vx = l.vy = l.vz = 0; // it sticks
                l.rests = true;
                continue;
            }
            l.rests = l.onGround && !l.waitingForChunks && Math.abs(l.vx) + Math.abs(l.vz) < 0.05 && Math.abs(l.y - y) < 1e-4;
        }
    }

    public void write(DataOutput out) throws IOException {
        out.writeInt(-3); // older worlds begin with how many there are
        out.writeInt(all.size());
        for (Loose l : all) {
            l.item.write(out);
            out.writeDouble(l.x);
            out.writeDouble(l.y);
            out.writeDouble(l.z);
            out.writeFloat(l.yaw);
            out.writeDouble(l.since);
            out.writeBoolean(l.sticks);
            out.writeFloat(l.pitch);
            out.writeLong(l.name);
            if (l.name != 0) {
                out.writeDouble(l.a);
                out.writeDouble(l.b);
                out.writeFloat(l.turned);
            }
        }
    }

    public void read(DataInput in) throws IOException {
        int first = in.readInt();
        for (int n = first < 0 ? in.readInt() : first; n > 0; n--) {
            Item item = Item.read(in);
            double x = in.readDouble();
            double y = in.readDouble();
            double z = in.readDouble();
            float yaw = in.readFloat();
            double since = in.readDouble();
            boolean sticks = first < 0 && in.readBoolean();
            float pitch = first < 0 ? in.readFloat() : 0;
            long name = first < -2 ? in.readLong() : 0;
            double a = name != 0 ? in.readDouble() : 0;
            double b = name != 0 ? in.readDouble() : 0;
            float turned = name != 0 ? in.readFloat() : 0;
            if (item != null) {
                Loose l = drop(item, x, y, z, yaw, 0, 0, 0, since);
                l.name = name;
                l.a = a;
                l.b = b;
                l.turned = turned;
                l.rests = name != 0;
                if (sticks) {
                    l.stick(yaw, pitch);
                }
            }
        }
    }
}
