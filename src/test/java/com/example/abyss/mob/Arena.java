package com.example.abyss.mob;

import com.example.abyss.item.Creature;
import com.example.abyss.item.Item;
import com.example.abyss.item.Loose;
import com.example.abyss.item.Lying;
import com.example.abyss.sound.Noises;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.World;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** A floor of stone somewhere down there, somebody on it, and whatever creatures are put before them. */
public final class Arena implements Keeper {

    static final float TICK = 1 / 60f;
    static final int S = Chunk.SIZE;

    public final World world = new World();
    public final Noises noises = new Noises();
    public final Pit pit = new Pit(42, noises);
    public final Somebody one = new Somebody();
    public final Lying lying = new Lying(k -> new double[]{0.3, 0.3});
    public final List<Sound> heard = new ArrayList<>();
    public final List<Bait> baits = new ArrayList<>();
    /** The top of the floor. */
    public final int floor;
    public double age = 100;
    /** The time of day: noon at first. */
    public double now;
    public float light = 1;
    public boolean rope = true;

    /** @param chunk which layer of chunks the floor is the top of */
    public Arena(int chunk, int wide) {
        floor = (chunk + 1) * S;
        for (int cx = -wide; cx < wide; cx++) {
            for (int cz = -wide; cz < wide; cz++) {
                world.putChunk(Chunk.uniform(cx, chunk, cz, VoxelType.STONE));
                world.putChunk(Chunk.uniform(cx, chunk + 1, cz, VoxelType.AIR));
                world.putChunk(Chunk.uniform(cx, chunk + 2, cz, VoxelType.AIR));
            }
        }
        one.y = floor;
        one.pit = pit;
        pit.keep(world, this);
        pit.joins(one);
        pit.empty();
        time(12);
    }

    public void time(double hour) {
        for (double t = 0; t < 2400; t += 10) {
            if (Math.abs(com.example.abyss.world.air.Day.hourOf(t) - hour) < 0.11) {
                now = t;
            }
        }
        light = com.example.abyss.world.air.Day.isNight(now) ? 0 : 1;
        one.lit = light;
    }

    /** Lets time pass. */
    public void run(double seconds) {
        for (int i = 0; i < Math.round(seconds * 60); i++) {
            age += TICK;
            one.x += one.vx * TICK;
            one.z += one.vz * TICK;
            lying.tick(world, TICK, one.x, one.y, one.z);
            pit.tick(TICK, now, age);
        }
    }

    /** What one of them is doing. */
    Pit.Seen seen(int nr) {
        return pit.all().get(nr);
    }

    double far(int nr) {
        Pit.Seen s = seen(nr);
        return Math.hypot(s.x() - one.x, s.z() - one.z);
    }

    public void noise(double x, double z, float loud) {
        noises.add(Sound.LAND_HARD, x, floor + 0.5, z, loud, age);
    }

    @Override
    public float lit(double x, double y, double z) {
        return light;
    }

    @Override
    public boolean kept(double x, double y, double z) {
        return false;
    }

    @Override
    public boolean safe(double x, double y, double z) {
        return false;
    }

    @Override
    public boolean roped(double x, double y, double z) {
        return rope;
    }

    @Override
    public void sound(Sound s, double x, double y, double z, float loud, float pitch) {
        heard.add(s);
    }

    @Override
    public Loose drop(Item item, double x, double y, double z, float vx, float vy, float vz) {
        return lying.drop(item, x, y, z, 0, vx, vy, vz, age);
    }

    @Override
    public List<Loose> lying() {
        return lying.all();
    }

    @Override
    public boolean take(Loose l) {
        return lying.take(l);
    }

    @Override
    public List<Bait> burning(double x, double y, double z, double within) {
        return baits;
    }

    /** Somebody who stands where they are put. */
    public static final class Somebody implements Quarry {
        /** Where they stand, if it is to be looked whether what hurts them is on them. */
        private Pit pit;
        /** What hurt them without any of it touching them. */
        public final List<String> apart = new ArrayList<>();
        public double x = 0.5;
        public double y;
        public double z = 0.5;
        public double vx;
        public double vz;
        public double yaw;
        public double pitch;
        public boolean there = true;
        public boolean quiet;
        public float lit = 1;
        public float glare;
        public boolean covered;
        public Way way = Way.GROUND;
        public Item hand;
        public float quills;
        public float hurt;
        /** What they hold in the way of everything, or null. */
        public Ward ward;
        public int hits;
        public final Map<Creature, Boolean> met = new EnumMap<>(Creature.class);

        @Override
        public double x() {
            return x;
        }

        @Override
        public double y() {
            return y;
        }

        @Override
        public double z() {
            return z;
        }

        @Override
        public double yaw() {
            return yaw;
        }

        @Override
        public double pitch() {
            return pitch;
        }

        @Override
        public double speed() {
            return Math.hypot(vx, vz);
        }

        @Override
        public boolean there() {
            return there;
        }

        @Override
        public boolean hidden() {
            return false;
        }

        @Override
        public boolean quiet() {
            return quiet;
        }

        @Override
        public float lit() {
            return lit;
        }

        @Override
        public float glare() {
            return glare;
        }

        @Override
        public boolean covered() {
            return covered;
        }

        @Override
        public Way way() {
            return way;
        }

        @Override
        public boolean leavesTrail() {
            return true;
        }

        @Override
        public float struck(Attack a, float how, double fromX, double fromZ, float push) {
            hurt += a.steps() * how;
            hits++;
            looks(a);
            return quills;
        }

        /** Whoever has that attack and is nearest did it: some of it has to be on them. */
        private void looks(Attack a) {
            Mob by = pit == null ? null : pit.mobs().stream().filter(m -> m.attacks().contains(a) || a == Mob.QUARREL).min(java.util.Comparator.comparingDouble(m -> Math.hypot(m.x - x, m.z - z))).orElse(null);
            if (by == null) {
                return;
            }
            Rig r = by.pose(0, 0, 0, 1);
            double least = 99;
            for (int j = 0; j < r.at.length; j++) {
                float[] miss = com.example.abyss.life.Touch.missing(r.figure, r.at[j], j, x, y, z, 0.2, 1.8);
                least = Math.min(least, Math.sqrt(miss[0] * miss[0] + miss[1] * miss[1] + miss[2] * miss[2]));
            }
            if (least > 0.2) {
                apart.add(String.format(java.util.Locale.ROOT, "%s %s from %.2f away", by.creature(), a.name(), least));
            }
        }

        @Override
        public Ward wards(Attack a, double fromX, double fromY, double fromZ) {
            return ward;
        }

        @Override
        public Item snuffed() {
            Item i = hand;
            hand = null;
            glare = 0;
            return i;
        }

        @Override
        public void dimmed(int wings) {
        }

        @Override
        public void meets(Creature c, boolean does) {
            met.merge(c, does, Boolean::logicalOr);
        }

        @Override
        public void notes(String words) {
        }
    }
}
