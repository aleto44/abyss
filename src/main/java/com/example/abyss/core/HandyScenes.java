package com.example.abyss.core;

import com.example.abyss.core.ViewCapture.View;
import com.example.abyss.entity.Body;
import com.example.abyss.entity.Gifts;
import com.example.abyss.entity.Player;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Loose;
import com.example.abyss.play.Play;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayList;
import java.util.List;

/** Pictures of the artifacts that aren't weapons, at work: handy-something, on a ledge of the Edge or in a hollow dug for it. {@code -behind} is seen from behind them, {@code -side} from beside. */
final class HandyScenes implements Scenes {

    private static final float TICK = 1 / 60f;
    private static final int OUT = 1010;
    private static final int Y = -470;

    private static final List<String> NAMES = List.of("handy-umbrella", "handy-umbrella-behind", "handy-umbrella-side", "handy-umbrella-shut", "handy-umbrella-fall", "handy-umbrella-fall-side",
            "handy-candle", "handy-candle-behind", "handy-candle-lies", "handy-candle-out",
            "handy-air", "handy-air-behind", "handy-bottle", "handy-bottle-behind",
            "handy-shell", "handy-shell-lies", "handy-stair", "handy-stair-side", "handy-stair-up", "handy-stair-up-side", "handy-stair-half", "handy-stair-folds",
            "handy-compass", "handy-compass-lies", "handy-coat-behind", "handy-coat-side", "handy-marble", "handy-match", "handy-match-behind", "handy-coin", "handy-sock", "handy-whistle-side", "handy-spoon-behind");

    static List<View> views() {
        List<View> out = new ArrayList<>();
        for (String name : NAMES) {
            out.add(new View(name, 0, Y, OUT, 0, 0, ViewCapture.Kind.MEET, 700));
        }
        return out;
    }

    private final World world;
    private final Air air;
    private final Player player;
    private final Play play;
    private double[] feet;
    private boolean behind;

    HandyScenes(World world, Air air, Player player, Play play) {
        this.world = world;
        this.air = air;
        this.player = player;
        this.play = play;
    }

    static boolean has(String name) {
        return name.startsWith("handy-");
    }

    @Override
    public boolean behind() {
        return behind;
    }

    @Override
    public double[] films() {
        return feet;
    }

    /** Whether it is in a hollow of its own, in the dark, and not on the ledge. */
    private static boolean cave(String what) {
        return what.startsWith("candle") || what.startsWith("match");
    }

    @Override
    public View approach(View v) {
        play.close();
        play.own.shed();
        play.own.hand = null;
        play.own.hooks.clear();
        for (Kind.Part p : Kind.Part.values()) {
            play.own.lose(play.own.clothed(p));
        }
        play.own.injuries.clear();
        play.own.open = false;
        play.pit().empty();
        play.lit("");
        play.lying.all().clear();
        for (com.example.abyss.build.Work w : List.copyOf(play.works.all())) {
            play.works.remove(w);
        }
        pass(2.5); // whatever went on in the last one is over
        feet = null;
        behind = false;
        String what = v.place().substring(6);
        return cave(what) ? new View(v.name(), x(v), Y + 2, z(v), 0, 0, v.kind(), v.time()) : new View(v.name(), 0, -430, 870, 0, 0, v.kind(), v.time());
    }

    private static int x(View v) {
        return 40 * (NAMES.indexOf(v.place()) % 14) - 280;
    }

    private static int z(View v) {
        return -(int) Math.sqrt(OUT * OUT - x(v) * x(v));
    }

    @Override
    public View play(View v) {
        String what = v.place().substring(6);
        String thing = what.split("-")[0];
        if (cave(what)) {
            int x = x(v);
            int z = z(v);
            hollow(x + 4, Y, z, 9, 5, 6, what.startsWith("match") ? VoxelType.WATER : VoxelType.AIR, 1);
            stand(x + 4, Y + 1.5, z + 0.5, 0, -8);
        } else if (thing.equals("stair")) {
            stand(0.5, -430, 856.5, -90, -8);
        } else {
            stand(0.5, -430, 870.5, 30, -8);
        }
        switch (thing) {
            case "umbrella" -> umbrella(what);
            case "candle" -> candle(what);
            case "air" -> {
                play.own.hand = new Item(Kind.THICK_AIR);
                double[] a = ahead(4, 0);
                play.pit().put("CAT", a[0], player.y, a[1], Math.toRadians(player.yaw) + Math.PI, 1);
                for (int i = 0; i < 40; i++) {
                    use(i == 0);
                    pass(TICK);
                }
            }
            case "bottle" -> {
                play.own.hand = new Item(Kind.BOTTLE_OF_BREATH).keeping(100);
                pass(0.2);
                use(true);
                pass(0.18);
            }
            case "shell" -> {
                play.own.hand = new Item(Kind.ECHO_SHELL).keeping("TOWN_HAMMER");
                if (what.endsWith("lies")) {
                    player.pitch = -45;
                    use(true);
                    pass(0.62);
                }
            }
            case "stair" -> stair(what);
            case "compass" -> {
                play.own.hand = new Item(Kind.HOMESICK_COMPASS).keeping((player.x + 40) + " " + player.y + " " + player.z);
                if (what.endsWith("lies")) {
                    player.pitch = -48;
                    use(true);
                }
                pass(0.4);
            }
            case "coat" -> play.own.clothe(new Item(Kind.OTHERS_COAT));
            case "marble" -> {
                play.own.hand = new Item(Kind.DOWNHILL_MARBLE);
                player.pitch = -30;
                use(true);
                pass(1.1);
                for (com.example.abyss.art.Going g : play.arts.art.all()) {
                    if (g instanceof com.example.abyss.art.Rolling r) { // they look after it
                        double dx = r.x() - player.x;
                        double dz = r.z() - player.z;
                        player.yaw = (float) Math.toDegrees(Math.atan2(dz, dx));
                        player.pitch = (float) Math.toDegrees(Math.atan2(r.y() - player.y - player.eyes(), Math.hypot(dx, dz)));
                    }
                }
            }
            case "match" -> {
                play.own.hand = new Item(Kind.WET_MATCH);
                player.submerged = 0.4f;
                pass(0.4);
            }
            case "coin" -> {
                play.own.hand = new Item(Kind.LOYAL_COIN);
                player.pitch = -20;
                use(true);
                pass(0.3);
            }
            case "sock" -> {
                play.own.hand = new Item(Kind.DRY_SOCK);
                pass(0.2);
            }
            case "whistle" -> play.own.hand = new Item(Kind.FRIENDS_WHISTLE);
            case "spoon" -> play.own.hand = new Item(Kind.WARM_SPOON);
            default -> {
            }
        }
        behind = what.endsWith("behind");
        if (what.endsWith("side")) {
            return beside(v, thing.equals("stair") ? 11 : 3.4, thing.equals("stair") ? 1.2 : 0.9, thing.equals("stair") ? 5 : 0);
        }
        return new View(v.name(), (float) player.x, (float) player.y, (float) player.z, player.yaw, player.pitch, v.kind(), v.time());
    }

    /** Seen from so far off, that much round from where they look, and as much ahead of them. */
    private View beside(View v, double away, double round, double ahead) {
        behind = true;
        feet = new double[]{player.x, player.y, player.z, player.yaw, player.pitch};
        double side = Math.toRadians(player.yaw) + round;
        double[] at = ahead(ahead, 0);
        double x = at[0] + away * Math.cos(side);
        double z = at[1] + away * Math.sin(side);
        return new View(v.name(), (float) x, (float) (player.y + 0.3 + 0.12 * away), (float) z, (float) Math.toDegrees(Math.atan2(at[1] - z, at[0] - x)), away > 6 ? 6 : -2, v.kind(), v.time());
    }

    private void umbrella(String what) {
        play.own.hand = new Item(Kind.UMBRELLA);
        if (what.equals("umbrella-shut")) {
            return;
        }
        if (what.contains("fall")) { // out over the pit
            player.yaw = -90;
            player.teleport(0.5, -440, 780);
            player.onGround = false;
            player.pitch = -25;
        }
        pass(0.05);
        use(true);
        pass(0.3);
        if (what.contains("fall")) {
            player.onGround = false;
            player.gifts.way = Gifts.Way.FLOAT;
        }
    }

    private void candle(String what) {
        play.own.hand = new Item(Kind.SLOW_CANDLE).keeping(430);
        if (!what.endsWith("out")) {
            play.press(true);
            pass(0.05);
            play.press(false);
        }
        if (what.endsWith("lies")) {
            player.pitch = -32;
            use(true);
            player.pitch = -14;
            double[] a = ahead(3, 0.8);
            for (int i = 0; i < 5; i++) { // a handful of things that fall through its light
                Loose l = play.lying.drop(new Item(i % 2 == 0 ? Kind.APPLE : Kind.ARROW), a[0] - 0.8 + 0.4 * i, player.y + 1.2 + 0.2 * (i % 3), a[1] + 0.3 * i, i, 0, 0, 0, air.age());
                l.vy = 1;
            }
        }
        pass(0.3);
    }

    private void stair(String what) {
        play.own.hand = new Item(Kind.FOLDING_STAIR);
        player.pitch = what.startsWith("stair-up") ? 33 : 2;
        use(true);
        pass(what.endsWith("half") ? 0.5 : 2);
        if (what.endsWith("folds")) {
            player.pitch = -50;
            for (float p = -80; p < -10 && play.own.hand == null; p += 3) {
                player.pitch = p;
                look();
                play.interact();
            }
            player.pitch = 0;
            pass(0.16);
        }
    }

    // ------------------------------------------------------------------ what every one of them needs

    private double[] ahead(double far, double left) {
        double yaw = Math.toRadians(player.yaw);
        return new double[]{player.x + far * Math.cos(yaw) + left * Math.sin(yaw), player.z + far * Math.sin(yaw) - left * Math.cos(yaw)};
    }

    private float[] dir() {
        double y = Math.toRadians(player.yaw);
        double p = Math.toRadians(player.pitch);
        return new float[]{(float) (Math.cos(p) * Math.cos(y)), (float) Math.sin(p), (float) (Math.cos(p) * Math.sin(y))};
    }

    private void use(boolean just) {
        float[] d = dir();
        play.use(true, just, player.x, player.y + player.eyes(), player.z, d[0], d[1], d[2], TICK);
    }

    private void look() {
        float[] d = dir();
        play.look(player.x, player.y + player.eyes(), player.z, d[0], d[1], d[2]);
    }

    private void hollow(int x, int y, int z, double wide, double high, double deep, VoxelType with, int full) {
        for (int j = 0; j <= high + 1; j++) {
            for (int k = (int) -deep - 2; k <= deep + 2; k++) {
                for (int i = (int) -wide - 2; i <= wide + 2; i++) {
                    double uneven = 0.12 * Math.sin((x + i) * 1.3 + (y + j) * 0.9) + 0.10 * Math.sin((z + k) * 1.7 + (y + j) * 1.1 + 2);
                    if (1.15 * Math.pow(i / wide, 2) + Math.pow(k / deep, 2) + Math.pow(j / high, 2) + uneven < 1) {
                        world.setBlock(x + i, y + j, z + k, j < full ? with : VoxelType.AIR);
                    }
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

    private void pass(double seconds) {
        for (int i = 0; i < Math.max(1, Math.round(seconds * 60)); i++) {
            air.tick(TICK);
            play.own.injuries.clear();
            play.tick(TICK);
        }
    }
}
