package com.example.abyss.core;

import com.example.abyss.core.ViewCapture.View;
import com.example.abyss.entity.Body;
import com.example.abyss.entity.Gifts;
import com.example.abyss.entity.Player;
import com.example.abyss.entity.PlayerInput;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.play.Play;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.power.Powers;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Pictures of what grows into somebody: {@code grown-NAME} from before them, grown in altogether, {@code -half} and {@code -young} on the way there, and {@code -eyes} as
 * they see it themselves; {@code grown-does-something} at work; and {@code pair-NAME-NAME} for two of them together.
 */
final class GrownScenes implements Scenes {

    private static final float TICK = 1 / 60f;
    private static final int OUT = 1010;
    private static final int Y = -520;
    private static final double DAY = 86400;

    private static final Kind[] NEW = {Kind.SPARE_HANDS, Kind.BELL_THROAT, Kind.BOULDER, Kind.SPRING_SHINS, Kind.SPINNERET, Kind.TIDAL_BLOOD, Kind.RAM_BROW, Kind.STORM_VEIN, Kind.FEELERS, Kind.MOULT,
            Kind.MANTIS_ARMS, Kind.STING, Kind.LIMPET_GRIP, Kind.GLIDER_MEMBRANE, Kind.HEARTWOOD};

    private static final Kind[][] PAIRS = {{Kind.EMBER_HEART, Kind.BOULDER}, {Kind.MENDING_HANDS, Kind.BOULDER}, {Kind.BOULDER, Kind.FLOATER_SACS}, {Kind.FLOATER_SACS, Kind.GLIDER_MEMBRANE},
            {Kind.TIDAL_BLOOD, Kind.BRINE_GILLS}, {Kind.MENDING_HANDS, Kind.MOULT}, {Kind.SPRING_SHINS, Kind.RAM_BROW}, {Kind.RAM_BROW, Kind.HEARTWOOD}, {Kind.QUILLS, Kind.STORM_VEIN},
            {Kind.QUILLS, Kind.HEARTWOOD}, {Kind.SMALL_WEATHER, Kind.STORM_VEIN}, {Kind.SMALL_WEATHER, Kind.HEARTWOOD}, {Kind.BOULDER, Kind.LIMPET_GRIP}, {Kind.FLOATER_SACS, Kind.BRINE_GILLS},
            {Kind.HOLLOW_CHEST, Kind.BELL_THROAT}, {Kind.SWARM, Kind.HOLLOW_CHEST}, {Kind.PASSENGER, Kind.HOLLOW_CHEST}, {Kind.PASSENGER, Kind.SPARE_HANDS}, {Kind.EMBER_HEART, Kind.SWARM},
            {Kind.GLIDER_MEMBRANE, Kind.FEELERS}, {Kind.GLIDER_MEMBRANE, Kind.SPINNERET}, {Kind.SPARE_HANDS, Kind.SPINNERET}, {Kind.EMBER_HEART, Kind.HEARTWOOD}, {Kind.LIMPET_GRIP, Kind.HEARTWOOD},
            {Kind.EMBER_HEART, Kind.BRINE_GILLS}};

    /** At work: what it needs grown in. {@code cave} for what is done in a hollow dug for it. */
    private static final Map<String, Kind> DOES = new LinkedHashMap<>();

    static {
        DOES.put("grown-does-hold", Kind.SPARE_HANDS);
        DOES.put("grown-does-hold-eyes", Kind.SPARE_HANDS);
        DOES.put("grown-does-hang", Kind.SPARE_HANDS);
        DOES.put("grown-does-hang-eyes", Kind.SPARE_HANDS);
        DOES.put("grown-does-call", Kind.BELL_THROAT);
        DOES.put("grown-does-call-eyes", Kind.BELL_THROAT);
        DOES.put("grown-does-stone", Kind.BOULDER);
        DOES.put("grown-does-stone-eyes", Kind.BOULDER);
        DOES.put("grown-does-roll", Kind.BOULDER);
        DOES.put("grown-does-coil", Kind.SPRING_SHINS);
        DOES.put("grown-does-leap", Kind.SPRING_SHINS);
        DOES.put("grown-does-swing", Kind.SPINNERET);
        DOES.put("grown-does-swing-eyes", Kind.SPINNERET);
        DOES.put("grown-does-ram", Kind.RAM_BROW);
        DOES.put("grown-does-ram-wall", Kind.RAM_BROW);
        DOES.put("grown-does-strike-eyes", Kind.STORM_VEIN);
        DOES.put("grown-does-strike", Kind.STORM_VEIN);
        DOES.put("grown-does-feel-eyes", Kind.FEELERS);
        DOES.put("grown-does-shed", Kind.MOULT);
        DOES.put("grown-does-shed-eyes", Kind.MOULT);
        DOES.put("grown-does-cut", Kind.MANTIS_ARMS);
        DOES.put("grown-does-cut-eyes", Kind.MANTIS_ARMS);
        DOES.put("grown-does-sting", Kind.STING);
        DOES.put("grown-does-cling", Kind.LIMPET_GRIP);
        DOES.put("grown-does-glide", Kind.GLIDER_MEMBRANE);
    }

    private static String word(Kind k) {
        return k.name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    static List<String> names() {
        List<String> out = new ArrayList<>();
        for (Kind k : NEW) {
            for (String how : new String[]{"", "-half", "-young"}) {
                out.add("grown-" + word(k) + how);
                out.add("grown-" + word(k) + how + "-eyes");
            }
        }
        out.addAll(DOES.keySet());
        for (Kind[] p : PAIRS) {
            out.add("pair-" + word(p[0]) + "-" + word(p[1]));
        }
        return out;
    }

    static List<View> views() {
        List<View> out = new ArrayList<>();
        for (String name : names()) {
            out.add(new View(name, 0, Y, OUT, 0, 0, ViewCapture.Kind.MEET, 700));
        }
        return out;
    }

    static boolean has(String name) {
        return name.startsWith("grown-") || name.startsWith("pair-");
    }

    private final World world;
    private final Air air;
    private final Player player;
    private final Play play;
    private final Powers powers;
    private final PlayerInput input = new PlayerInput();
    private double[] feet;

    GrownScenes(World world, Air air, Player player, Play play, Powers powers) {
        this.powers = powers;
        this.world = world;
        this.air = air;
        this.player = player;
        this.play = play;
    }

    @Override
    public boolean behind() {
        return feet != null;
    }

    @Override
    public double[] films() {
        return feet;
    }

    private static boolean cave(String name) {
        return name.contains("does-swing") || name.contains("does-hang") || name.contains("does-call") || name.contains("does-roll") || name.contains("does-ram") || name.contains("does-cling");
    }

    private static int x(View v) {
        return 44 * (new ArrayList<>(DOES.keySet()).indexOf(v.place()) % 13) - 280;
    }

    private static int z(View v) {
        return -(int) Math.sqrt(OUT * OUT - x(v) * x(v));
    }

    @Override
    public View approach(View v) {
        play.grown.rests();
        play.arts.art.ends();
        play.close();
        play.spar("none", false);
        play.own.shed();
        play.own.hand = null;
        play.own.spare[0] = play.own.spare[1] = play.own.little = null;
        play.own.hooks.clear();
        for (Kind.Part p : Kind.Part.values()) {
            play.own.lose(play.own.clothed(p));
        }
        play.own.injuries.clear();
        play.lying.all().clear();
        input.forward = input.strafe = 0;
        input.jump = input.sprint = input.descend = false;
        feet = null;
        still(3); // whatever went on in the last one is over
        powers.debris().pieces().clear();
        powers.debris().beyond().clear();
        return cave(v.place()) ? new View(v.name(), x(v), Y + 2, z(v), 0, 0, v.kind(), v.time()) : new View(v.name(), 0, -430, 870, 0, 0, v.kind(), v.time());
    }

    private Runnable again;

    @Override
    public void again() {
        if (again != null) {
            again.run();
        }
    }

    @Override
    public View play(View v) {
        View from = plays(v);
        Gifts g = player.gifts;
        Gifts.Way way = g.way;
        boolean stone = g.stone;
        boolean line = g.line;
        float coil = g.coil;
        float rams = g.rams;
        boolean ground = player.onGround;
        float[] fast = {player.vx, player.vy, player.vz};
        float[] looks = {player.yaw, player.pitch};
        again = () -> {
            g.way = way;
            g.stone = stone;
            g.line = line;
            g.coil = coil;
            g.rams = rams;
            player.onGround = ground;
            player.flying = player.noclip = false;
            player.vx = fast[0];
            player.vy = fast[1];
            player.vz = fast[2];
            player.yaw = looks[0];
            player.pitch = looks[1];
        };
        return from;
    }

    private View plays(View v) {
        String name = v.place();
        boolean eyes = name.endsWith("-eyes");
        if (cave(name)) {
            hollow(x(v), Y, z(v), 13, 13, 7);
            stand(x(v) - 4, Y + 3, z(v) + 0.5, 0, 0);
            if (!name.contains("does-call")) {
                for (int i = 0; i < 5; i++) {
                    play.lying.drop(new Item(Kind.LAMP), player.x + 3.2 * i - 3, player.y + 0.1, player.z + (i % 2 == 0 ? 3.2 : -3), i, 0, 0, 0, air.age());
                }
            }
        } else {
            stand(0.5, -430, 870.5, 30, 0);
        }
        if (name.startsWith("pair-")) {
            for (Kind[] p : PAIRS) {
                if (name.equals("pair-" + word(p[0]) + "-" + word(p[1]))) {
                    grows(p[0], 1);
                    grows(p[1], 1);
                }
            }
            if (play.own.wears(Kind.PASSENGER) && play.own.wears(Kind.SPARE_HANDS)) {
                play.own.little = new Item(Kind.LAMP);
            }
            still(0.5);
            if (play.own.wears(Kind.STORM_VEIN)) {
                play.grown.shows(Kind.STORM_VEIN, 0.7f);
            }
            return stands(v, sides(name));
        }
        Kind k = DOES.get(name);
        if (k == null) {
            String what = name.substring(6).replace("-eyes", "").replace("-half", "").replace("-young", "");
            k = Kind.valueOf(what.toUpperCase(Locale.ROOT).replace('-', '_'));
            grows(k, name.contains("-half") ? 0.5 : name.contains("-young") ? 0.12 : 1);
            if (eyes) {
                play.own.hand = new Item(Kind.LAMP);
                player.pitch = -10;
            }
            still(0.5);
            return eyes ? from(v) : stands(v, sides(name));
        }
        grows(k, 1);
        still(0.3);
        switch (name.replace("-eyes", "").substring(11)) {
            case "hold" -> {
                play.own.spare[0] = new Item(Kind.LAMP);
                play.own.spare[1] = new Item(Kind.CANDLE);
                play.own.hand = new Item(Kind.SWORD);
                still(0.4);
            }
            case "hang" -> {
                block(-3, 0, -5, 0, 6, 5);
                player.teleport(x(v) + 1.32, player.y + 9.5, z(v) + 0.5);
                player.yaw = 180;
                for (int i = 0; i < 90 && player.gifts.way != Gifts.Way.HANG; i++) {
                    go(TICK);
                }
                go(0.6);
                if (!eyes) {
                    return beside(v, 2.6, 2.3, 0);
                }
                player.pitch = 25;
            }
            case "call" -> {
                player.yaw = 12;
                press();
                holds(0.75);
                play.grown.key(false);
                go(eyes ? 0.75 : 0.2);
                if (!eyes) {
                    return beside(v, 6, 1.1, 1);
                }
            }
            case "stone" -> {
                com.example.abyss.life.Boulder.now();
                press();
                holds(0.5);
                player.pitch = eyes ? -30 : 0;
            }
            case "roll" -> {
                press();
                player.vx = 9;
                holds(0.45);
                return beside(v, 5, 1.2, 0.5);
            }
            case "coil" -> {
                input.jump = true;
                go(0.6);
                return beside(v, 3.4, 1, 0);
            }
            case "leap" -> {
                input.jump = true;
                go(0.65);
                input.jump = false;
                input.forward = 1;
                go(0.35);
                return beside(v, 5.5, 1.4, 0.5);
            }
            case "swing" -> {
                player.teleport(x(v) - 6, player.y + 4, z(v) + 0.5);
                player.pitch = 38;
                press();
                holds(eyes ? 0.7 : 0.9);
                if (!eyes) {
                    return beside(v, 9, 1.5, 2);
                }
            }
            case "ram" -> {
                play.spar("person", true);
                player.teleport(player.x - 5.2, player.y, player.z);
                input.forward = 1;
                input.sprint = true;
                go(0.62);
                press();
                go(0.36);
                return beside(v, 5, 1.2, 0.8);
            }
            case "ram-wall" -> {
                block(2, 0, -5, 2, 5, 5);
                input.forward = 1;
                input.sprint = true;
                go(0.7);
                press();
                go(0.42);
                return beside(v, 5.5, 0.9, 1);
            }
            case "strike" -> {
                play.spar("person", true);
                play.grown.shows(Kind.STORM_VEIN, 1);
                play.shoves();
                for (int i = 0; i < 60 && play.grown.charge() > 0; i++) {
                    still(TICK);
                }
                still(0.03);
                if (!eyes) {
                    return beside(v, 4.4, 1.25, 0.8);
                }
            }
            case "feel" -> {
                play.spar("person", true);
                player.yaw += 40;
                still(1.5);
            }
            case "shed" -> {
                press();
                play.grown.key(false);
                play.grown.settles();
                double yaw = Math.toRadians(player.yaw);
                player.teleport(player.x - Math.cos(yaw) * 1.9, player.y, player.z - Math.sin(yaw) * 1.9);
                still(0.2);
                if (!eyes) {
                    return beside(v, 4.6, 0.9, 1);
                }
            }
            case "cut" -> {
                play.spar("person", true);
                player.pitch = -8;
                play.blade.act(new float[]{1, 0}, false);
                still(0.24);
                if (!eyes) {
                    return beside(v, 3.8, 1.2, 0.6);
                }
            }
            case "sting" -> {
                play.spar("fight", true);
                player.yaw += 180;
                for (int i = 0; i < 400 && play.grown.doing(0, 0, 0, 1).sting < 0.27f; i++) {
                    still(TICK);
                }
                return beside(v, 5, 1.4, -0.8);
            }
            case "cling" -> {
                block(4, 0, -5, 7, 11, 5);
                player.teleport(x(v) + 3.5, player.y + 3, z(v) + 0.5);
                input.jump = true;
                input.forward = 1;
                go(0.9);
                return beside(v, 4, 2.2, 0);
            }
            case "glide" -> {
                player.teleport(0.5, -440, 780);
                player.yaw = -90;
                input.jump = true;
                input.forward = 1;
                go(0.9);
                return beside(v, 4.6, 0.5, 0);
            }
            default -> {
            }
        }
        return eyes ? from(v) : before(v, 0.6, 3.2);
    }

    // ------------------------------------------------------------------ what every one of them needs

    private void grows(Kind k, double how) {
        // So long ago that it has come just so far.
        play.own.putOn(k, air.age() - (how - 0.12) / 0.88 * com.example.abyss.item.Numbers.GROWS_DAYS * 1200);
        if (how >= 1) {
            play.own.putOn(k, -100 * DAY);
        }
    }

    private View from(View v) {
        return new View(v.name(), (float) player.x, (float) player.y, (float) player.z, player.yaw, player.pitch, v.kind(), v.time());
    }

    /** How far round from where they look it is best seen, radians: in front, or where it sits on their back. */
    private static double sides(String name) {
        for (String back : new String[]{"sting", "moult", "floater-sacs", "chest-bell", "passenger"}) {
            if (name.contains(back)) {
                return name.contains("passenger") ? 0.9 : 2.3;
            }
        }
        return name.contains("glider") ? 0.35 : name.contains("spring") ? 1 : name.contains("tidal") ? 0.7 : name.contains("spare") ? 0.5 : 0.6;
    }

    /** All of them, from as near as somebody they talk to. */
    private View stands(View v, double round) {
        // Always from where the light is: it is they who turn round.
        player.yaw -= (float) Math.toDegrees(round - 0.6);
        View far = beside(v, v.place().equals("grown-sting") ? 2.9 : v.place().contains("glider") || v.place().contains("floater") || v.place().contains("sting") ? 2.2 : 1.75, round, 0);
        return new View(v.name(), far.x(), (float) (player.y - 0.52), far.z(), far.yaw(), -4, v.kind(), v.time());
    }

    private View before(View v, double round, double away) {
        return beside(v, away, round, 0);
    }

    /** Seen from so far off, that much round from where they look, and as much ahead of them. */
    private View beside(View v, double away, double round, double ahead) {
        feet = new double[]{player.x, player.y, player.z, player.yaw, player.pitch};
        double yaw = Math.toRadians(player.yaw);
        double ax = player.x + ahead * Math.cos(yaw);
        double az = player.z + ahead * Math.sin(yaw);
        double x = ax + away * Math.cos(yaw + round);
        double z = az + away * Math.sin(yaw + round);
        return new View(v.name(), (float) x, (float) (player.y + 0.25 + 0.06 * away), (float) z, (float) Math.toDegrees(Math.atan2(az - z, ax - x)), -10, v.kind(), v.time());
    }

    private void press() {
        double y = Math.toRadians(player.yaw);
        double p = Math.toRadians(player.pitch);
        play.gift(player.x, player.y + player.eyes(), player.z, (float) (Math.cos(p) * Math.cos(y)), (float) Math.sin(p), (float) (Math.cos(p) * Math.sin(y)));
    }

    private void holds(double seconds) {
        for (int i = 0; i < seconds * 60; i++) {
            play.holds();
            go(TICK);
        }
    }

    private void hollow(int x, int y, int z, double wide, double high, double deep) {
        for (int j = 0; j <= high + 1; j++) {
            for (int k = (int) -deep - 2; k <= deep + 2; k++) {
                for (int i = (int) -wide - 2; i <= wide + 2; i++) {
                    double uneven = 0.12 * Math.sin((x + i) * 1.3 + (y + j) * 0.9) + 0.10 * Math.sin((z + k) * 1.7 + (y + j) * 1.1 + 2);
                    if (1.15 * Math.pow(i / wide, 2) + Math.pow(k / deep, 2) + Math.pow(j / high, 2) + uneven < 1) {
                        world.setBlock(x + i, y + j, z + k, VoxelType.AIR);
                    }
                }
            }
        }
    }

    /** Rock in the middle of the hollow they are in, from one corner to the other, seen from its floor. */
    private void block(int a0, int u0, int r0, int a1, int u1, int r1) {
        int x = (int) Math.floor(player.x) + 4;
        int y = (int) Math.floor(player.y + 0.1);
        int z = (int) Math.floor(player.z);
        for (int a = a0; a <= a1; a++) {
            for (int u = u0; u <= u1; u++) {
                for (int r = r0; r <= r1; r++) {
                    world.setBlock(x + a, y + u, z + r, VoxelType.STONE);
                }
            }
        }
    }

    private void stand(double x, double y, double z, float yaw, float pitch) {
        double at = y;
        while (at > y - 40 && !Body.overlapsSolid(world, x - 0.3, at - 0.05, z - 0.3, x + 0.3, at, z + 0.3)) {
            at -= 0.05;
        }
        while (Body.overlapsSolid(world, x - 0.3, at + 0.02, z - 0.3, x + 0.3, at + 0.4, z + 0.3)) {
            at += 0.05;
        }
        player.teleport(x, at, z);
        player.flying = player.noclip = false;
        player.onGround = true;
        player.yaw = yaw;
        player.pitch = pitch;
    }

    /** So long goes by, and they move as they would. */
    private void go(double seconds) {
        for (int i = 0; i < Math.max(1, Math.round(seconds * 60)); i++) {
            air.tick(TICK);
            player.tick(world, input, TICK);
            play.own.injuries.clear();
            play.tick(TICK);
        }
    }

    /** So long goes by where they stand. */
    private void still(double seconds) {
        for (int i = 0; i < Math.max(1, Math.round(seconds * 60)); i++) {
            air.tick(TICK);
            play.own.injuries.clear();
            play.tick(TICK);
        }
    }
}
