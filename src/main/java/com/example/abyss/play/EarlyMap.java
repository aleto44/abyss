package com.example.abyss.play;

import com.badlogic.gdx.graphics.Color;
import com.example.abyss.build.Cubes;
import com.example.abyss.build.Work;
import com.example.abyss.item.Kind;
import com.example.abyss.render.SmallCubes;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Day;
import com.example.abyss.world.edit.Foresight;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.voxel.VoxelType;
import com.example.abyss.world.water.OceaniaSea;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * The Early Map, unrolled: what will have grown over the place some days from now stands over the real one in small pale cubes, and what will be gone by then
 * is marked with crosses of tiny red-brown ones. What comes is worked out by the same rules as what then does come ({@link Foresight}), on a thread of its own;
 * what will grow on things they built, here, one of them a tick ({@code build/Overgrowth}). In Oceania the sea's highest line is on it too.
 */
final class EarlyMap {

    /** How far round them it shows the place, in blocks. */
    static final int FAR = 24;
    /** Seconds between two times it is worked out, if they stay where they are. */
    private static final double AGAIN = 4;
    /** So far they go before it is worked out anew, and the least time between two. */
    private static final double MOVED = 5;
    private static final double LEAST = 0.5;
    /** Blocks a second it spreads over the place when it is unrolled. */
    private static final float SPREADS = 26;
    /** Most cubes at once. */
    private static final int MOST = 9000;
    /** How much of what lies behind it a cube covers. */
    private static final float THIN = 0.5f;
    private static final int[][] SIDES = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    /** One small cube of it: its middle in the world, half its width and its colour. */
    record Mark(double x, double y, double z, float half, float r, float g, float b, boolean goes) {
    }

    private final Play play;
    private boolean open;
    private float spread;
    private double clock;
    private double worked = -99;
    private double atX;
    private double atY;
    private double atZ;
    private CompletableFuture<List<Mark>> coming;
    private List<Mark> place = List.of();
    private final Map<Integer, List<Mark>> built = new HashMap<>();
    private int turn;
    /** Whether it still has to be said what it shows. */
    private boolean tells;
    private float seen;

    EarlyMap(Play play) {
        this.play = play;
    }

    boolean open() {
        return open;
    }

    /** Unrolls it, or rolls it up. */
    void turn() {
        open = !open;
        play.heard(com.example.abyss.sound.Sound.PAGE, play.player.x, play.player.y + 1.2, play.player.z, 0.6f, 0.9f);
        if (open) {
            spread = 0;
            seen = 0;
            worked = -99;
            tells = true;
            place = List.of();
            built.clear();
        }
    }

    void tick(float dt) {
        clock += dt;
        if (open && (play.own.hand == null || play.own.hand.kind() != Kind.EARLY_MAP)) {
            open = false;
        }
        if (!open) {
            coming = null;
            return;
        }
        if (coming != null && coming.isDone()) {
            place = coming.join();
            coming = null;
        } else if (coming == null) {
            double off = Math.abs(play.player.x - atX) + Math.abs(play.player.y - atY) + Math.abs(play.player.z - atZ);
            if (clock - worked > (off > MOVED ? LEAST : AGAIN)) {
                looks();
            }
        }
        builds();
        if (worked > 0 && coming == null) {
            spread += dt * SPREADS;
            if (tells) {
                tells = false;
                play.say(words());
            }
            seen = place.isEmpty() && grown().isEmpty() ? 0 : seen + dt;
            if (seen > 1 && !play.own.knows(Kind.EARLY_MAP)) {
                play.knows(Kind.EARLY_MAP);
            }
        }
    }

    /** All of it at once: for a picture or a test. */
    void settle() {
        if (!open) {
            return;
        }
        looks();
        place = coming.join();
        coming = null;
        for (int i = 0; i < play.works.all().size(); i++) {
            builds();
        }
        spread = FAR * 2;
        tells = false;
        play.say(words());
    }

    /** Has the place worked out, from a copy of it. */
    private void looks() {
        worked = clock;
        atX = play.player.x;
        atY = play.player.y;
        atZ = play.player.z;
        Foresight ahead = play.powers.foresee((int) Math.floor(atX), (int) Math.floor(atY), (int) Math.floor(atZ), FAR);
        int x = (int) Math.floor(atX);
        int y = (int) Math.floor(atY);
        int z = (int) Math.floor(atZ);
        coming = CompletableFuture.supplyAsync(() -> {
            List<Mark> out = new ArrayList<>();
            List<Foresight.Change> changes = ahead.changes();
            Map<Long, Foresight.Change> by = new HashMap<>();
            for (Foresight.Change c : changes) {
                by.put(Cubes.key(c.x(), c.y(), c.z()), c);
            }
            for (Foresight.Change c : changes) {
                marks(out, c, ahead, by);
            }
            sea(out, ahead, x, y, z);
            return out;
        }, work -> Thread.ofPlatform().name("early map").daemon().priority(Thread.MIN_PRIORITY).start(work));
    }

    // ------------------------------------------------------------------ what is shown of each

    private static void marks(List<Mark> out, Foresight.Change c, Foresight ahead, Map<Long, Foresight.Change> by) {
        boolean stood = c.was().isSolid() && c.wasCubes() == null;
        boolean stands = c.then().isSolid() && c.cubes() == null;
        if (stood && (!stands || c.built())) {
            for (int[] s : SIDES) {
                if (open(c, s, ahead, by)) {
                    if (stands) {
                        stain(out, c, s);
                    }
                    cross(out, c.x() + 0.5 + s[0] * 0.53, c.y() + 0.5 + s[1] * 0.53, c.z() + 0.5 + s[2] * 0.53, s, 0.17, 0.04f);
                }
            }
        } else if (stood) {
            for (int[] s : SIDES) {
                if (open(c, s, ahead, by)) {
                    stain(out, c, s);
                }
            }
        } else if (stands) {
            add(out, c.x() + 0.5, c.y() + 0.5, c.z() + 0.5, 0.2f, c.then());
        } else {
            octants(out, c);
        }
    }

    /** Whether one can see a side of a block that stands now. */
    private static boolean open(Foresight.Change c, int[] s, Foresight ahead, Map<Long, Foresight.Change> by) {
        Foresight.Change beside = by.get(Cubes.key(c.x() + s[0], c.y() + s[1], c.z() + s[2]));
        int block = beside != null ? beside.was().ordinal() : ahead.block(c.x() + s[0], c.y() + s[1], c.z() + s[2]);
        return block != World.UNLOADED && !VoxelType.isOpaque(block);
    }

    /** Something else creeps over a block that stays: some thin flecks of it on a side. */
    private static void stain(List<Mark> out, Foresight.Change c, int[] s) {
        for (int k = 0; k < 4; k++) {
            if ((c.x() * 31 + c.y() * 17 + c.z() * 13 + k * 7 + s[0] * 3 + s[1] * 5 + s[2] * 11 & 3) == 0) {
                continue;
            }
            double u = (k & 1) * 0.5 - 0.25;
            double v = (k >> 1) * 0.5 - 0.25;
            double x = s[0] != 0 ? s[0] * 0.51 : u;
            double y = s[1] != 0 ? s[1] * 0.51 : s[0] != 0 ? u : v;
            double z = s[2] != 0 ? s[2] * 0.51 : v;
            add(out, c.x() + 0.5 + x, c.y() + 0.5 + y, c.z() + 0.5 + z, 0.05f, c.then());
        }
    }

    /** Young growth is thin: a small cube for each eighth of the block where some of it will be that isn't there yet, and a cross where some of it goes. */
    private static void octants(List<Mark> out, Foresight.Change c) {
        boolean went = false;
        for (int o = 0; o < 8; o++) {
            int more = 0;
            int less = 0;
            byte of = 0;
            for (int k = 0; k < 8; k++) {
                int sub = (((o >> 1 & 1) * 2 + (k >> 1 & 1)) * 4 + (o >> 2) * 2 + (k >> 2)) * 4 + (o & 1) * 2 + (k & 1);
                byte had = c.wasCubes() == null ? 0 : c.wasCubes()[sub];
                byte has = c.cubes() == null ? 0 : c.cubes()[sub];
                if (has != 0 && had == 0) {
                    more++;
                    of = has;
                } else if (has == 0 && had != 0) {
                    less++;
                }
            }
            if (more > 0) {
                add(out, c.x() + 0.25 + (o & 1) * 0.5, c.y() + 0.25 + (o >> 1 & 1) * 0.5, c.z() + 0.25 + (o >> 2) * 0.5, more > 3 ? 0.1f : 0.065f, VoxelType.byId(of & 0xFF));
            }
            went |= less > 4 && more == 0;
        }
        if (went) {
            cross(out, c.x() + 0.5, c.y() + 0.5, c.z() + 0.5, SIDES[2], 0.17, 0.04f);
        }
    }

    /** Five tiny cubes, flat on a side. */
    private static void cross(List<Mark> out, double x, double y, double z, int[] s, double arm, float half) {
        for (int k = 0; k < 5; k++) {
            double u = k == 1 ? arm : k == 2 ? -arm : 0;
            double v = k == 3 ? arm : k == 4 ? -arm : 0;
            double dx = s[0] != 0 ? 0 : u;
            double dy = s[1] != 0 ? 0 : s[0] != 0 ? u : v;
            double dz = s[2] != 0 ? 0 : v;
            out.add(new Mark(x + dx, y + dy, z + dz, half, 0.62f, 0.17f, 0.08f, true));
        }
    }

    /** One of something that will be there, in a paler colour than it will have. */
    private static void add(List<Mark> out, double x, double y, double z, float half, VoxelType of) {
        Color c = of.getBaseColor();
        out.add(new Mark(x, y, z, half, 0.34f + 0.80f * c.r, 0.36f + 0.80f * c.g, 0.32f + 0.80f * c.b, false));
    }

    /** How high the sea comes when the abyss has breathed out: a line of small cubes along whatever stands in its way. */
    private static void sea(List<Mark> out, Foresight ahead, int x, int y, int z) {
        if (Layer.forY(y) != Layer.OCEANIA || Math.abs(y - OceaniaSea.LEVEL) > FAR) {
            return;
        }
        for (int i = -FAR; i <= FAR; i++) {
            for (int k = -FAR; k <= FAR; k++) {
                double line = OceaniaSea.LEVEL + OceaniaSea.TIDE - OceaniaSea.funnel((float) Math.hypot(x + i, z + k), 0);
                int at = (int) Math.floor(line);
                if (i * i + k * k > FAR * FAR || solid(ahead.block(x + i, at, z + k))) {
                    continue;
                }
                for (int[] s : SIDES) {
                    if (s[1] == 0 && solid(ahead.block(x + i + s[0], at, z + k + s[2]))) {
                        for (int n = 0; n < 2; n++) {
                            double along = n * 0.5 - 0.25;
                            add(out, x + i + 0.5 + s[0] * 0.44 + (s[0] == 0 ? along : 0), line, z + k + 0.5 + s[2] * 0.44 + (s[2] == 0 ? along : 0), 0.05f, VoxelType.WATER);
                        }
                    }
                }
            }
        }
    }

    private static boolean solid(int block) {
        return block != World.UNLOADED && VoxelType.isSolid(block);
    }

    // ------------------------------------------------------------------ what they built

    /** The next of what is built near, in turn: what will be on it, and whether it goes. */
    private void builds() {
        List<Work> all = new ArrayList<>(play.works.all());
        if (all.isEmpty()) {
            built.clear();
            return;
        }
        Work w = all.get(Math.floorMod(turn++, all.size()));
        if (turn % all.size() == 0) {
            HashSet<Integer> there = new HashSet<>();
            all.forEach(a -> there.add(a.id()));
            built.keySet().retainAll(there);
        }
        double off = Math.abs(w.ax - play.player.x) + Math.abs(w.ay - play.player.y) + Math.abs(w.az - play.player.z);
        double then = play.air.age() + Foresight.ahead((int) Math.floor(w.ay));
        Cubes c = off > FAR * 1.5 ? null : play.overgrowth.ahead(w, then);
        if (c == null) {
            built.remove(w.id());
            return;
        }
        List<Mark> out = new ArrayList<>();
        for (int i = 0; i < c.size(); i++) {
            long k = c.at(i);
            // One in three, not in rows: enough to see how it lies, and what it lies on stays to be seen.
            if (((Cubes.x(k) * 73 ^ Cubes.y(k) * 179 ^ Cubes.z(k) * 283) >> 2) % 3 == 0) {
                add(out, (Cubes.x(k) + 0.5) / 4, (Cubes.y(k) + 0.5) / 4, (Cubes.z(k) + 0.5) / 4, 0.042f, VoxelType.byId(c.what.get(i) & 0xFF));
            }
        }
        if (play.overgrowth.carries(w, then)) {
            for (int i = 0; i < w.cubes().size(); i += 9) {
                long k = w.cubes().at(i);
                cross(out, (Cubes.x(k) + 0.5) / 4, (Cubes.y(k) + 1.1) / 4, (Cubes.z(k) + 0.5) / 4, SIDES[2], 0.09, 0.025f);
            }
        }
        if (out.isEmpty()) {
            built.remove(w.id());
        } else {
            built.put(w.id(), out);
        }
    }

    private List<Mark> grown() {
        List<Mark> out = new ArrayList<>();
        built.values().forEach(out::addAll);
        return out;
    }

    // ------------------------------------------------------------------ what one is told of it

    /** What it shows, in a line. */
    String words() {
        double days = Foresight.ahead((int) Math.floor(play.player.y)) / Day.LENGTH;
        String when = "As it will be in " + Math.max(1, Math.round(days)) + " days.";
        boolean shuts = false;
        boolean over = false;
        boolean off = false;
        for (Work w : play.works.all()) {
            List<Mark> on = built.get(w.id());
            if (on != null) {
                over = true;
                off |= on.stream().anyMatch(Mark::goes);
                shuts |= w.sort == Work.Sort.DOOR;
            }
        }
        if (over) {
            return when + " What you built is overgrown" + (shuts ? ", the door with it" : "") + (off ? ", and a beam has come down." : ".");
        }
        return place.isEmpty() ? when + " Nothing here is any different." : when;
    }

    // ------------------------------------------------------------------ drawing

    /** Puts its cubes among those that are drawn over the scene. They keep out of the way right before the camera, and are as dim as the place is. */
    void fill(SmallCubes to, double cx, double cy, double cz, float light) {
        if (!open) {
            return;
        }
        put(to, place, cx, cy, cz, light);
        for (List<Mark> on : built.values()) {
            put(to, on, cx, cy, cz, light);
        }
    }

    private void put(SmallCubes to, List<Mark> marks, double cx, double cy, double cz, float light) {
        for (Mark m : marks) {
            if (to.count() >= MOST) {
                return;
            }
            float x = (float) (m.x - cx);
            float y = (float) (m.y - cy);
            float z = (float) (m.z - cz);
            float off = (float) Math.sqrt(x * x + y * y + z * z);
            float size = m.half * Math.clamp((off - 0.7f) / 0.9f, 0, 1) * Math.clamp((spread - off) / 3, 0, 1) * Math.clamp((FAR + 4 - off) / 4, 0, 1);
            if (size > 0.004f) {
                to.put(x, y, z, size, m.r * light, m.g * light, m.b * light, m.goes ? 0.8f : THIN);
            }
        }
    }

    /** What it shows of the place now: for a test. */
    List<Mark> marks() {
        return place;
    }
}
