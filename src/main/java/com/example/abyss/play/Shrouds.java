package com.example.abyss.play;

import com.example.abyss.item.Remains;
import com.example.abyss.life.Person;
import com.example.abyss.world.edit.Regrowth;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * The layers growing over whoever died in them ({@code docs/game/modes_and_death.md}). First it creeps over the body itself, and can be torn off by hand. Long
 * after that the ground closes over it too, and it has to be dug out. Nothing that lies there is ever lost, and what was cleared away comes back.
 * <p>
 * All that is kept of it is since when it grows, one moment for each body: the rest follows from the world's age and the layer.
 */
public final class Shrouds {

    /** From here on it holds what lies under it. */
    static final double HOLDS = 0.36;
    /** How much comes off with a pull by hand, with something sharp, and with a block that is dug away over them. */
    private static final double PULLS = 0.22;
    private static final double SLICES = 0.45;
    private static final double DUG = 0.3;
    /** How many of the places beside a body the ground closes over too. */
    private static final float BESIDE = 0.45f;

    /** Somebody who lies there, their middle and where their feet point; what is grown over them began at {@code from}. */
    record Lies(Object who, double x, double y, double z, double yaw, double from) {
    }

    /** Where the ground will close: over the body, and with what is beside it. */
    private record Mound(Lies lies, long[] over, long[] all) {
    }

    private final Play play;
    private final Map<Object, Mound> mounds = new IdentityHashMap<>();
    private int slow;

    Shrouds(Play play) {
        this.play = play;
    }

    // ------------------------------------------------------------------ who lies there

    static Lies of(Remains r) {
        return new Lies(r, r.x, r.y, r.z, r.yaw, r.grows);
    }

    /** Null while they live, and for the town's people, who are fetched. */
    Lies of(Person p) {
        Others.Past past = p.dead() ? play.others.past(p) : null;
        return past == null || Double.isNaN(past.grows) ? null : new Lies(past, p.x(), p.y(), p.z(), p.fell(), past.grows);
    }

    private List<Lies> all() {
        List<Lies> out = new ArrayList<>();
        for (Remains r : play.fallen) {
            if (r.lain()) {
                out.add(of(r));
            }
        }
        for (Other o : play.others.near) {
            Lies l = of(o.self.person());
            if (l != null) {
                out.add(l);
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ growing

    /** What grows over somebody there, or null where nothing does. */
    Regrowth.Cover cover(Lies l) {
        return l == null ? null : play.powers.covers((int) Math.floor(l.x), (int) Math.floor(l.y + 0.1), (int) Math.floor(l.z));
    }

    /** How far it has closed over them, 0 to 1. */
    double grown(Lies l) {
        Regrowth.Cover c = cover(l);
        return c == null ? 0 : Math.clamp((play.air.age() - l.from) / c.seconds(), 0, 1);
    }

    /** Whether it has to come off before anybody gets at what they had. */
    boolean holds(Lies l) {
        return grown(l) > HOLDS;
    }

    /** What somebody has their hands in just now, whether something sharp is in one of them, and how many ticks until it gives. */
    private Lies gripped;
    private boolean sharply;
    private int gives;

    /** They get hold of what grows over somebody there; a moment later a handful of it comes off. */
    void grips(Lies l, boolean sharp) {
        gripped = l;
        sharply = sharp;
        gives = Math.round(com.example.abyss.life.Effort.GRIPS * 60);
    }

    void tick() {
        if (gripped != null && --gives <= 0) {
            tears(gripped, sharply);
            gripped = null;
        }
        if (slow++ % 30 != 0) {
            return;
        }
        Map<Object, Boolean> there = new IdentityHashMap<>();
        for (Lies l : all()) {
            there.put(l.who, true);
            Mound m = mounds.get(l.who);
            if (m == null || !m.lies.equals(l)) {
                lay(l, m);
            }
        }
        mounds.entrySet().removeIf(e -> {
            if (!there.containsKey(e.getKey())) {
                play.powers.unburies(e.getValue().all);
                return true;
            }
            return false;
        });
    }

    private void lay(Lies l, Mound before) {
        if (before != null) {
            play.powers.unburies(before.all);
        }
        HashSet<Long> over = new HashSet<>();
        HashSet<Long> all = new HashSet<>();
        int y = (int) Math.floor(l.y + 0.05);
        double c = Math.cos(l.yaw);
        double s = Math.sin(l.yaw);
        for (double k = -0.9; k <= 0.9; k += 0.3) {
            for (double w = -0.24; w < 0.3; w += 0.24) {
                over.add(Regrowth.key((int) Math.floor(l.x + c * k - s * w), y, (int) Math.floor(l.z + s * k + c * w)));
            }
        }
        for (long at : over) {
            all.add(at);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    int bx = Regrowth.keyX(at) + dx;
                    int bz = Regrowth.keyZ(at) + dz;
                    if (com.example.abyss.life.Sculpt.hash(bx, y, bz) < BESIDE) {
                        all.add(Regrowth.key(bx, y, bz));
                    }
                }
            }
        }
        Mound m = new Mound(l, longs(over), longs(all));
        mounds.put(l.who, m);
        Regrowth.Cover cover = cover(l);
        if (cover != null) {
            play.powers.buries(m.all, l.from + cover.seconds());
        }
    }

    private static long[] longs(HashSet<Long> of) {
        return of.stream().mapToLong(k -> k).toArray();
    }

    /** Whether nothing may grow there because somebody lies under it: a hollow stays over them, so that whoever looks for them finds them. */
    boolean above(int x, int y, int z) {
        for (Mound m : mounds.values()) {
            int up = y - (int) Math.floor(m.lies.y + 0.05);
            if (up > 0 && up < 4 && Math.abs(m.lies.x - x) < 3 && Math.abs(m.lies.z - z) < 3) {
                long at = Regrowth.key(x, y - up, z);
                for (long k : m.over) {
                    if (k == at) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ clearing it away

    /** They pull at it. */
    void tears(Lies l, boolean sharp) {
        Regrowth.Cover c = cover(l);
        if (c == null) {
            return;
        }
        comesOff(l, c, sharp ? SLICES : PULLS);
        double k = (com.example.abyss.life.Sculpt.hash((int) (play.air.age() * 60), 5, 9) - 0.5) * 1.4;
        double x = l.x + Math.cos(l.yaw) * k;
        double z = l.z + Math.sin(l.yaw) * k;
        double away = Math.max(0.3, Math.hypot(play.player.x - x, play.player.z - z));
        double vx = 1.8 * (play.player.x - x) / away;
        double vz = 1.8 * (play.player.z - z) / away;
        play.powers.shreds(x, l.y + 0.35, z, c.leaf(), sharp ? 44 : 32, 0.45, vx, vz);
        play.powers.shreds(x, l.y + 0.3, z, c.mat(), sharp ? 30 : 22, 0.5, vx, vz);
        play.heard(switch (c.way()) {
            case STRANDS -> com.example.abyss.sound.Sound.DIG_LEAVES;
            case CRUST -> com.example.abyss.sound.Sound.DIG_SAND;
            case SHARDS -> com.example.abyss.sound.Sound.DIG_STONE;
        }, x, l.y + 0.3, z, 0.8f, 0.95f + 0.1f * (float) Math.abs(k));
    }

    private void comesOff(Lies l, Regrowth.Cover c, double much) {
        double from = play.air.age() - Math.max(0, grown(l) - much) * c.seconds();
        if (l.who instanceof Remains r) {
            r.grows = from;
        } else {
            ((Others.Past) l.who).grows = from;
        }
    }

    /** Something changed at a block: what was dug away over a body takes some of what holds it along. */
    void changed(int x, int y, int z) {
        if (mounds.isEmpty() || play.world.getBlock(x, y, z) != VoxelType.AIR.id()) {
            return;
        }
        long at = Regrowth.key(x, y, z);
        for (Mound m : mounds.values()) {
            for (long k : m.over) {
                if (k == at) {
                    Lies now = m.lies.who instanceof Remains r ? of(r) : new Lies(m.lies.who, m.lies.x, m.lies.y, m.lies.z, m.lies.yaw, ((Others.Past) m.lies.who).grows);
                    Regrowth.Cover c = cover(now);
                    if (c != null) {
                        comesOff(now, c, DUG);
                    }
                }
            }
        }
    }
}
