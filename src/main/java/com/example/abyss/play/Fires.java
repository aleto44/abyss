package com.example.abyss.play;

import com.example.abyss.delve.Legs;
import com.example.abyss.delve.Life;
import com.example.abyss.delve.Who;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Loose;
import com.example.abyss.item.Numbers;
import com.example.abyss.life.Flames;
import com.example.abyss.life.Person;
import com.example.abyss.life.Stage;
import com.example.abyss.life.Stranger.Pose;
import com.example.abyss.light.Lights;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Day;
import com.example.abyss.world.edit.WorldEdits;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.voxel.VoxelType;

import com.badlogic.gdx.math.Vector3;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.ToDoubleFunction;

/**
 * The fires the other delvers light for the night, in whatever hollow or abandoned place they are in by then: a few stones, something that burns, and somebody beside it. Whoever comes by can sit
 * there, get warm, and sleep while they keep watch, which passes the night and mends nothing. Not everybody who says they will means it. And a light of the player's own that lies about in the dark
 * draws company too ({@code docs/game/keepers.md}).
 */
final class Fires {

    /** They light one when the light goes, and leave it when it comes back. */
    private static final double EVENING = 20.5;
    private static final double MORNING = 5.5;
    /** How far it is seen by, and how near one has to be for whoever sits there to look after one. */
    private static final float FAR = 15;
    private static final double BESIDE = 7;
    /** How far from it they sit. */
    private static final double SITS = 1.35;
    /** Seconds the player has to stay about a light of theirs before somebody has seen it, and from how far off they come. */
    private static final float SEEN = 45;
    private static final double[] FROM = {26, 44};
    /** How many nights in ten somebody comes. */
    private static final int COMES = 6;

    /** One that burns. */
    private static final class Fire {
        final double x;
        final double y;
        final double z;
        /** Whose it is; null for one from before the world was left. */
        final Other of;
        /** Where they sit. */
        double[] seat;
        /** Whether they have said that they will sit up. */
        boolean watch;

        Fire(double x, double y, double z, Other of) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.of = of;
        }
    }

    private final Play play;
    private final List<Fire> fires = new ArrayList<>();
    private int ticks;
    /** Where the player has been with their light since, and the last night somebody was drawn by it. */
    private double heldX;
    private double heldY;
    private double heldZ;
    private float held;
    private long drawn = Long.MIN_VALUE;
    /** For clips and checks: whoever could, comes. */
    boolean sure;

    Fires(Play play) {
        this.play = play;
    }

    static boolean night(double hour) {
        return hour >= EVENING || hour < MORNING;
    }

    /**
     * Whether somebody goes on through the night with their lamp instead of sitting down by a fire: robbers, and one in three of the rest where they are now. Whoever goes with
     * somebody is at the same place and does the same. Those who are guests in a shelter ({@link Others}) aren't among them, nor is anybody who is hurt.
     */
    static boolean walks(Life l) {
        return l != null && l.temper != Who.Temper.NEEDY && (l.temper == Who.Temper.ROBBER || Math.floorMod(l.spot() / 7, 3) == 1);
    }

    private Fire of(Other o) {
        for (Fire f : fires) {
            if (f.of == o) {
                return f;
            }
        }
        return null;
    }

    /** Whether somebody sits by a fire of theirs. */
    boolean by(Other o) {
        return of(o) != null;
    }

    // ------------------------------------------------------------------ somebody beside theirs

    /**
     * They have nothing else on their mind and it is night: they light one if there is none, and sit by it. Whether they do.
     *
     * @param d how far off the player is
     */
    boolean sits(Other o, double d, float dt) {
        Fire f = of(o);
        if (!night(play.air.hour()) || o.who.temper() == Who.Temper.ROBBER || walks(o.life)) {
            if (f != null) {
                out(f);
            }
            return false;
        }
        if (f == null) {
            f = d < 70 ? lights(o) : null;
            if (f == null) {
                return false;
            }
        }
        Person p = o.self.person();
        double off = Math.hypot(p.x() - f.seat[0], p.z() - f.seat[2]);
        if (off > 0.6) {
            o.walk(f.seat[0], f.seat[1], f.seat[2], 0.35, false, dt);
            return true;
        }
        o.stands(dt);
        o.self.settles(f.seat[0], f.seat[1], f.seat[2], Math.atan2(f.z - f.seat[2], f.x - f.seat[0]));
        o.self.stands(p.talking() ? Pose.SITS_TALKING : Pose.SITS);
        return true;
    }

    /** They get one going a step from where they are, if there is level ground for it and room to sit. */
    private Fire lights(Other o) {
        Person p = o.self.person();
        World w = play.world;
        for (int k = 0; k < 8; k++) {
            double a = p.yaw() + k * Math.PI / 4;
            double x = Math.floor(p.x() + Math.cos(a) * SITS) + 0.5;
            double z = Math.floor(p.z() + Math.sin(a) * SITS) + 0.5;
            int y = (int) Math.floor(p.y() + 0.1);
            if (Math.hypot(x - p.x(), z - p.z()) < 0.8 || !bare(w, x, y, z)) {
                continue;
            }
            // They sit on a stone they have rolled up to it.
            double u = Math.atan2(p.z() - z, p.x() - x);
            double sx = x + Math.cos(u) * SITS;
            double sz = z + Math.sin(u) * SITS;
            if (!bare(w, sx, y, sz)) {
                continue;
            }
            Fire f = new Fire(x, y, z, o);
            f.seat = new double[]{sx, y, sz};
            builds(f, u, new Random((long) x * 31 + (long) z));
            fires.add(f);
            play.heard(Sound.CHISEL, x, y + 0.3, z, 0.4f, 1.5f); // flint
            return f;
        }
        return null;
    }

    private static boolean bare(World w, double x, int y, double z) {
        int bx = (int) Math.floor(x);
        int bz = (int) Math.floor(z);
        return VoxelType.isSolid(w.getBlock(bx, y - 1, bz)) && w.getBlock(bx, y, bz) == VoxelType.AIR.id() && w.getBlock(bx, y + 1, bz) == VoxelType.AIR.id();
    }

    /** A ring of stones that nobody laid out with a line, embers in it, and a stone or two to sit on. */
    private void builds(Fire f, double seat, Random r) {
        Map<List<Integer>, byte[]> cubes = new HashMap<>();
        for (int i = -3; i <= 3; i++) {
            for (int j = -3; j <= 3; j++) {
                double off = Math.hypot(i + 0.5, j + 0.5) + r.nextGaussian() * 0.25;
                double x = f.x + (i + 0.5) / 4;
                double z = f.z + (j + 0.5) / 4;
                if (off < 1.3) {
                    cube(cubes, x, f.y + 0.1, z, VoxelType.LAMP);
                } else if (off < 2) {
                    cube(cubes, x, f.y + 0.1, z, VoxelType.DEADWOOD);
                } else if (off < 2.9 && r.nextInt(5) > 0) {
                    cube(cubes, x, f.y + 0.1, z, VoxelType.BASALT);
                }
            }
        }
        // Sticks lean into it; the flames are drawn over it.
        for (int k = 0; k < 3; k++) {
            double a = r.nextDouble() * 6.28;
            cube(cubes, f.x + Math.cos(a) * 0.45, f.y + 0.35, f.z + Math.sin(a) * 0.45, VoxelType.DEADWOOD);
        }
        for (double a : new double[]{seat, seat + 2 + r.nextDouble()}) {
            double sx = f.x + Math.cos(a) * SITS;
            double sz = f.z + Math.sin(a) * SITS;
            for (int i = -1; i <= 1; i++) {
                for (int j = -1; j <= 1; j++) {
                    for (int k = 0; k < 2; k++) {
                        if (k == 0 || Math.abs(i) + Math.abs(j) < 2 || a == seat) {
                            cube(cubes, sx + i * 0.25, f.y + 0.1 + k * 0.25, sz + j * 0.25, VoxelType.BASALT);
                        }
                    }
                }
            }
        }
        World w = play.world;
        cubes.forEach((at, c) -> w.change(at.get(0), at.get(1), at.get(2), VoxelType.FINE, c, WorldEdits.BY_HAND, w.age()));
    }

    private void cube(Map<List<Integer>, byte[]> cubes, double x, double y, double z, VoxelType what) {
        World w = play.world;
        int bx = (int) Math.floor(x);
        int by = (int) Math.floor(y);
        int bz = (int) Math.floor(z);
        int id = w.getBlock(bx, by, bz);
        if (id != VoxelType.AIR.id() && id != VoxelType.FINE.id()) {
            return;
        }
        byte[] c = cubes.computeIfAbsent(List.of(bx, by, bz), k -> {
            byte[] was = new byte[FineBlocks.CUBES];
            for (int s = 0; s < was.length; s++) {
                was[s] = (byte) w.getCube(bx, by, bz, s);
            }
            return was;
        });
        int s = FineBlocks.sub((int) Math.floor((x - bx) * 4), (int) Math.floor((y - by) * 4), (int) Math.floor((z - bz) * 4));
        if (c[s] == VoxelType.AIR.id()) {
            c[s] = what.id();
        }
    }

    /** It is left to go out: the stones stay, with what is black between them. */
    private void out(Fire f) {
        World w = play.world;
        int y = (int) Math.floor(f.y + 0.1);
        for (int bx = (int) Math.floor(f.x - 1); bx <= f.x + 1; bx++) {
            for (int bz = (int) Math.floor(f.z - 1); bz <= f.z + 1; bz++) {
                if (w.getBlock(bx, y, bz) != VoxelType.FINE.id()) {
                    continue;
                }
                byte[] c = new byte[FineBlocks.CUBES];
                boolean any = false;
                for (int s = 0; s < c.length; s++) {
                    c[s] = (byte) w.getCube(bx, y, bz, s);
                    if (c[s] == VoxelType.LAMP.id()) {
                        c[s] = VoxelType.BASALT.id();
                        any = true;
                    }
                }
                if (any) {
                    w.change(bx, y, bz, VoxelType.FINE, c, WorldEdits.BY_HAND, w.age());
                }
            }
        }
        fires.remove(f);
    }

    // ------------------------------------------------------------------ what it does for whoever sits there

    /** What is felt most of those that burn, or 0. */
    float felt(ToDoubleFunction<double[]> felt) {
        double most = 0;
        for (Fire f : fires) {
            most = Math.max(most, felt.applyAsDouble(new double[]{f.x, f.y + 0.3, f.z}));
        }
        return (float) most;
    }

    /** The flames over them. */
    void show(Stage stage, Vector3 camera) {
        for (Fire f : fires) {
            for (int k = 0; k < 3; k++) {
                double a = k * 2.1 + f.x;
                Flames.fire(stage, (float) (f.x + 0.2 * Math.cos(a) - camera.x), (float) (f.y + 0.2 - camera.y), (float) (f.z + 0.2 * Math.sin(a) - camera.z), k == 0 ? 2.6f : 1.8f, 11 + 17 * k);
            }
        }
    }

    void lights(Lights to) {
        for (Fire f : fires) {
            to.still(f, f.x, f.y + 0.6, f.z, 0.62f, 0.4f, 0.2f, FAR, 1.1, f); // its embers glow because of it
            // And the part of it that is never still.
            double t = play.air.age();
            float k = (float) (0.13 + 0.07 * Math.sin(t * 7.3 + f.x) + 0.05 * Math.sin(t * 12.7 + f.z));
            to.moving(f.x, f.y + 0.75, f.z, k, 0.55f * k, 0.22f * k, FAR * 0.7f, f);
        }
    }

    /** Somebody has been asked to sit up, and says that they will; the player lies down. */
    void watches(Other o) {
        Fire f = of(o);
        if (f != null) {
            fires.forEach(k -> k.watch = false);
            f.watch = true;
        }
    }

    /** Whether somebody beside the player has said that they will sit up. */
    boolean watched() {
        return watcher() != null;
    }

    private Fire watcher() {
        for (Fire f : fires) {
            if (f.watch && f.of != null && !f.of.self.person().dead() && !f.of.self.fights() && f.of.away() < BESIDE) {
                return f;
            }
        }
        return null;
    }

    /** Whether whoever sits up only waits for the player to sleep. */
    boolean betrayed() {
        Fire f = watcher();
        return f != null && f.of.who.temper() == Who.Temper.FALSE && !f.of.over();
    }

    /** The player is asleep. Whoever is false goes through their bag, and is gone with it, but not far yet. What the player is told when they wake. */
    String slept() {
        Fire f = watcher();
        if (f == null) {
            return null;
        }
        f.watch = false;
        Other o = f.of;
        if (o.who.temper() != Who.Temper.FALSE || o.over()) {
            o.self.says(o.says("Morning. Nothing came. Something looked.", "You talk. Nothing I'd repeat.", "Up you get. Quiet night, as they go."));
            return "It is getting light. Nobody has touched your things.";
        }
        List<Item> best = play.own.bag.items().stream().filter(i -> i.kind() != Kind.BLOOD_RELIC).sorted(Comparator.comparingDouble((Item i) -> -Numbers.worth(i.kind()) * i.count())).toList();
        List<Item> takes = new ArrayList<>();
        for (Item i : best.subList(0, (best.size() + 1) / 2)) {
            Item got = play.own.part(i, i.count());
            if (got != null) {
                takes.add(got);
            }
        }
        out(f);
        o.robs(takes);
        return takes.isEmpty() ? "You wake in the dark. The fire is out, and you are alone. There was nothing in your bag to take." : "You wake in the dark. The fire is out. Your bag is open, and lighter.";
    }

    // ------------------------------------------------------------------ the player's own

    void tick(float dt) {
        for (Fire f : List.copyOf(fires)) {
            if (f.of == null ? loaded(f) : f.of.self.person().dead() || !play.others.near.contains(f.of)) {
                out(f);
            }
        }
        if (ticks++ % 30 == 0) {
            draws(dt * 30);
        }
    }

    private boolean loaded(Fire f) {
        return play.world.getBlock((int) Math.floor(f.x), (int) Math.floor(f.y), (int) Math.floor(f.z)) != World.UNLOADED;
    }

    /** Whoever is about sees a light that stays in one place all evening, and has a look who it is. */
    private void draws(float dt) {
        double x = play.player.x;
        double y = play.player.y;
        double z = play.player.z;
        if (Math.hypot(Math.hypot(x - heldX, z - heldZ), y - heldY) > 9 || !light(x, y, z)) {
            heldX = x;
            heldY = y;
            heldZ = z;
            held = 0;
            return;
        }
        held += dt;
        long night = Day.dayOf(play.air.now() + 12 * Day.HOUR);
        if (held < SEEN || night == drawn || !Day.isNight(play.air.now()) || y > Layer.THE_EDGE.getYStart() - 20 || play.down() || !fires.isEmpty()
                || play.others.near.stream().anyMatch(o -> !o.self.person().dead()) || play.homes.home() || play.ruins != null && play.ruins.refuge(x, y, z) != null) {
            return;
        }
        drawn = night;
        Random r = new Random(night * 7919 + play.own.bag.items().size());
        if (!sure && r.nextInt(10) >= COMES) {
            return;
        }
        for (int k = 0; k < 24; k++) {
            double a = r.nextDouble() * 6.28;
            double far = FROM[0] + r.nextDouble() * (FROM[1] - FROM[0]);
            double[] at = Legs.stand(play.world, x + Math.cos(a) * far, y, z + Math.sin(a) * far);
            if (at != null && Math.abs(at[1] - y) < 9 && !play.town.folk.sees(at[0], at[1] + 1.6, at[2], x, y + 1.6, z) && play.others.drawn(at, r)) {
                return;
            }
        }
    }

    /** Whether a light of theirs lies or stands about: a torch stuck in the ground, a lamp that was set down. */
    private boolean light(double x, double y, double z) {
        for (Loose l : play.lying.all()) {
            if (Math.abs(l.x - x) < 9 && Math.abs(l.y - y) < 5 && Math.abs(l.z - z) < 9 && Numbers.lights(l.item.kind()) > 0) {
                return true;
            }
        }
        return play.works.all().stream().anyMatch(w -> w.sort == com.example.abyss.build.Work.Sort.LAMP && Math.abs(w.ax - x) < 9 && Math.abs(w.ay - y) < 5 && Math.abs(w.az - z) < 9);
    }

    // ------------------------------------------------------------------ kept with the world

    void write(DataOutput out) throws IOException {
        out.writeByte(Math.min(100, fires.size()));
        for (Fire f : fires.subList(0, Math.min(100, fires.size()))) {
            out.writeDouble(f.x);
            out.writeDouble(f.y);
            out.writeDouble(f.z);
        }
        out.writeLong(drawn);
    }

    /** Whoever sat there has gone on: they have burnt down. */
    void read(DataInput in) throws IOException {
        for (int n = in.readByte(); n > 0; n--) {
            fires.add(new Fire(in.readDouble(), in.readDouble(), in.readDouble(), null));
        }
        drawn = in.readLong();
    }

    /** Whose they are and where, for checks. */
    List<String> state() {
        return fires.stream().map(f -> String.format(java.util.Locale.ROOT, "%s's fire at %.1f %.1f %.1f", f.of == null ? "nobody" : f.of.self.person().name(), f.x, f.y, f.z)).toList();
    }
}
