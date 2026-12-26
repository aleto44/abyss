package com.example.abyss.play;

import com.example.abyss.entity.Player;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Loose;
import com.example.abyss.item.Numbers;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Breath;
import com.example.abyss.world.air.Day;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.cloud.CloudFloorGenerator;
import com.example.abyss.world.gen.island.TownMap;
import com.example.abyss.world.gen.places.Place;
import com.example.abyss.world.voxel.VoxelType;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;

/**
 * How cold the player is, and how wet ({@code docs/game/injuries.md}, "Cold"). A place is so cold, and in it a body gets as cold as that and
 * no colder: slower, trembling, with teeth that chatter. It never kills. How long and how hard everything is, is in {@link Numbers}.
 */
final class Chill {

    /** How far off a fire is felt, in blocks, and a torch or a flare that lies there. */
    private static final double FIRE = 8;
    private static final double TORCH = 3.5;
    /** Which ways one looks for walls that keep the wind off, and how far. */
    private static final int[][] WAYS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {-1, -1}, {1, -1}, {-1, 1}};
    private static final int WALLS = 7;

    private final Play play;
    private final float[] wind = new float[3];
    private double clock;
    private int ticks;
    /** 0 to 1: how cold their body is, and how wet they are. */
    float cold;
    float wet;
    /** How cold the air is where they are, whatever they bear of it: from some of it on, breath shows. */
    float air;
    /** How cold it is for them there: what their body comes to if they stay. */
    private float place;
    /** What of cloud, wind and warmth there is about them, looked for now and then. */
    private float fog;
    private float open = 1;
    private float fire;
    private double teeth = -1;

    Chill(Play play) {
        this.play = play;
    }

    /** As if they had just come out of a warm house. */
    void clear() {
        cold = wet = air = place = 0;
        teeth = -1;
    }

    void tick(Player p, float dt) {
        clock += dt;
        if (ticks++ % 20 == 0) {
            look(p);
        }
        Layer l = Layer.forY((int) Math.floor(p.y));
        float ember = play.own.growth(Kind.EMBER_HEART, play.air.age());
        play.air.wind((float) p.x, (float) p.y + 1, (float) p.z, wind);
        float blows = open * (float) Math.sqrt(wind[0] * wind[0] + wind[1] * wind[1] + wind[2] * wind[2]);
        boolean warm = l.ordinal() >= Layer.THE_DRAIN.ordinal(); // that is where the heat comes from
        soaks(p, blows, warm ? 1 : fire, ember, dt);

        air = warm ? 0 : Math.max(fog * Numbers.DECK_COLD, l == Layer.THE_THROAT ? open * throat() : 0);
        float out = 1 - Math.min(1, p.submerged); // what is under water no wind gets at
        float windy = warm ? 0 : Math.min(1, blows / Numbers.WIND_CHILLS) * wet * out;
        place = Math.clamp((air + windy) * (1 - play.own.warmth(wet)) - fire - sun(p, l), 0, 1) * (1 - ember);
        if (place > cold) {
            cold = Math.min(place, cold + Math.max(0.25f, place) * dt / Numbers.COLD_COMES);
        } else {
            float back = 1 + 2 * fire + ember + (warm ? 2 : 0) + (play.homes().home() ? 1 : 0);
            cold = Math.max(place, cold - back * dt / Numbers.COLD_GOES);
        }
        chatters(p);
    }

    /** Water makes them wet, and fog damp; wind, sun, warmth and time dry them. */
    private void soaks(Player p, float blows, float warmth, float ember, float dt) {
        float to = Math.min(1, p.submerged * 1.4f);
        float in = 2;
        boolean over = play.arts.handy.covered(); // an umbrella keeps off what comes from above
        if (to < 1 && !over && (falls(p, 0.3) || falls(p, 1.2) || falls(p, 1.7))) {
            to = 1;
            in = 1.5f;
        } else if (to < 1 && play.grown.rains() && !over) {
            to = 1;
            in = 4; // it rains on them
        } else if (to == 0 && fog > 0.3f) {
            to = Numbers.FOG_WETS * fog;
            in = Numbers.FOG_SOAKS;
        }
        if (wet < to) {
            wet = Math.min(to, wet + dt / in);
        } else if (to == 0) {
            wet = Math.max(0, wet - dt / Numbers.DRIES * (1 + blows / 8 + 5 * warmth + 3 * ember + (play.homes().home() ? 1 : 0)));
        }
    }

    private boolean falls(Player p, double up) {
        int b = play.world.getBlock((int) Math.floor(p.x), (int) Math.floor(p.y + up), (int) Math.floor(p.z));
        return b == VoxelType.FALLING_WATER.id() || b == VoxelType.WATERFALL.id();
    }

    /** The night's air, that the in-breath draws down from the surface. */
    private float throat() {
        float down = Math.max(0, -Breath.flow(play.air.time())) / Breath.IN_PEAK;
        float night = 1 - Math.min(1, Day.light(play.air.now()) * 2.5f);
        return Numbers.THROAT_COLD * Math.min(1, down * 1.6f) * night;
    }

    private float sun(Player p, Layer l) {
        return Day.light(play.air.now()) > 0.4f && l == Layer.SURFACE && play.body.sunlit() ? Numbers.SUN_WARMS : 0;
    }

    // ------------------------------------------------------------------ what is about them

    private void look(Player p) {
        World w = play.world;
        int bx = (int) Math.floor(p.x);
        int by = (int) Math.floor(p.y + 0.9);
        int bz = (int) Math.floor(p.z);
        fog = 0;
        if (by < CloudFloorGenerator.DECK_TOP + 40 && by > CloudFloorGenerator.DECK_BASE - 40) {
            int n = 0;
            for (int k = 0; k < 27; k++) {
                n += w.getBlock(bx + 2 * (k % 3 - 1), by + 2 * (k / 3 % 3 - 1), bz + 2 * (k / 9 - 1)) == VoxelType.CLOUD.id() ? 1 : 0;
            }
            fog = Math.min(1, n / 14f);
        }
        boolean roofed = play.homes().home() || play.ruins != null && play.ruins.has(Place.Good.ROOF);
        open = roofed ? 0 : open(w, bx, by, bz);
        fire = Math.min(Numbers.FIRE_WARMS, fires(p.x, p.y + 1, p.z)) + (play.homes().home() ? Numbers.HOME_WARMS : 0);
    }

    /** How much of the wind gets there, 0 to 1: none into a cave or a house, less by a wall. */
    private static float open(World w, int x, int y, int z) {
        int free = 0;
        for (int[] way : WAYS) {
            boolean stopped = false;
            for (int k = 1; k <= WALLS && !stopped; k++) {
                stopped = stops(w.getBlock(x + way[0] * k, y, z + way[1] * k));
            }
            free += stopped ? 0 : 1;
        }
        boolean under = false;
        for (int k = 2; k < 12 && !under; k++) {
            under = stops(w.getBlock(x, y + k, z));
        }
        return Math.clamp((free - (under ? 2 : 0)) / 4f, 0, 1);
    }

    private static boolean stops(int id) {
        return id == VoxelType.FINE.id() || id > 0 && VoxelType.isSolid(id);
    }

    private float fires(double x, double y, double z) {
        float most = play.own.hand != null && play.own.hand.kind() == Kind.TORCH || play.own.held(Kind.TORCH) != null ? Numbers.TORCH_WARMS : 0;
        for (Loose l : play.lying.all()) {
            if (l.item.kind() == Kind.TORCH || play.burns(l)) {
                most = Math.max(most, (float) (0.8 * near(x, y, z, l.x, l.y + 0.4, l.z, TORCH)));
            }
        }
        if (play.ruins != null) {
            most = Math.max(most, play.ruins.fire(f -> near(x, y, z, f.x(), f.y(), f.z(), FIRE)));
        }
        most = Math.max(most, play.fires.felt(f -> near(x, y, z, f[0], f[1], f[2], FIRE)));
        if (play.burning() != null) {
            float[] best = {0};
            play.burning().around(x, y, z, FIRE, (fx, fy, fz, far, strong, by) -> {
                if (by instanceof TownMap.Flame f && f.what().warms()) {
                    best[0] = Math.max(best[0], near(x, y, z, fx, fy, fz, FIRE));
                }
            });
            most = Math.max(most, best[0]);
        }
        return most;
    }

    /** What is felt of a fire: a little over all there is of it right beside it, nothing so far off or behind a wall. */
    private float near(double x, double y, double z, double fx, double fy, double fz, double far) {
        double dx = fx - x;
        double dy = fy - y;
        double dz = fz - z;
        double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (d >= far) {
            return 0;
        }
        for (double s = 0.6; s < d - 1.3; s += 0.4) { // what it burns in is about it
            int id = play.world.getBlock((int) Math.floor(x + dx * s / d), (int) Math.floor(y + dy * s / d), (int) Math.floor(z + dz * s / d));
            if (id > 0 && VoxelType.isOpaque(id)) {
                return 0;
            }
        }
        return (float) (1.3 * (1 - d / far));
    }

    // ------------------------------------------------------------------ what it does

    /** How fast they walk, climb and work with it, of what they could. */
    float slows() {
        return 1 - Numbers.COLD_SLOWS * stiff();
    }

    /** The same for what they do with their hands: something warm in them is enough for those. */
    float hands() {
        return play.arts.handy.warmHands() ? 1 : slows();
    }

    /** How much of the wind gets to where they are, 0 to 1. */
    float open() {
        return open;
    }

    /** How stiff they are, 0 to 1. */
    float stiff() {
        return Math.clamp((cold - 0.25f) / 0.7f, 0, 1);
    }

    /** How much they tremble, 0 to 1. */
    float shakes() {
        return play.arts.handy.warmHands() ? 0 : Math.clamp((cold - Numbers.SHAKES) / 0.45f, 0, 1);
    }

    /** How much breath shows, 0 to 1. */
    float breath() {
        return Math.clamp((Math.max(air, cold) - 0.12f) * 4, 0, 1);
    }

    private void chatters(Player p) {
        if (cold < Numbers.CHATTERS) {
            teeth = -1;
        } else if (teeth < 0) {
            teeth = clock + 2 + 4 * Math.random();
        } else if (clock > teeth) {
            play.heard(Sound.TEETH, p.x, p.y + 1.5, p.z, 0.5f + 0.5f * cold, 0.93f + 0.14f * (float) Math.random());
            teeth = clock + (4 + 7 * Math.random()) * (1.5 - cold);
        }
    }

    String says() {
        if (cold > 0.7f) {
            return "You are freezing. Find a fire" + (wet > 0.3f ? ", and get dry." : ".");
        }
        if (cold > 0.25f) {
            return wet > 0.3f ? "You are wet, and the wind is cold." : "It is cold here.";
        }
        return "";
    }

    // ------------------------------------------------------------------ keeping

    void write(DataOutput out) throws IOException {
        out.writeFloat(cold);
        out.writeFloat(wet);
    }

    void read(DataInput in) throws IOException {
        cold = in.readFloat();
        wet = in.readFloat();
    }
}
