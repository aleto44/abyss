package com.example.abyss.core;

import com.example.abyss.core.ViewCapture.View;
import com.example.abyss.entity.Body;
import com.example.abyss.entity.Gifts;
import com.example.abyss.entity.Player;
import com.example.abyss.entity.PlayerInput;
import com.example.abyss.item.Device;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.life.Person;
import com.example.abyss.play.Play;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayList;
import java.util.List;

/**
 * Pictures of what the first artifacts do to whoever and whatever is there: use-something, in a hollow of the Edge with somebody or something a step off. {@code -side} is seen
 * from beside, {@code -behind} from behind them.
 */
final class AroundScenes implements Scenes {

    private static final float TICK = 1 / 60f;
    private static final int Y = -470;
    private static final int OUT = 1010;

    private static final List<String> NAMES = List.of("use-anchor", "use-anchor-side", "use-nail", "use-nail-side", "use-nail-goat-side", "use-pick-side",
            "use-water-side", "use-water", "use-noon", "use-noon-side", "use-torch", "use-torch-draw", "use-torch-draw-side", "use-torch-lands", "use-torch-flies-side",
            "use-rope", "use-rope-hangs", "use-thorn", "use-thorn-lands");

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
    private final PlayerInput input = new PlayerInput();
    private double[] feet;
    private boolean behind;
    private boolean held;

    AroundScenes(World world, Air air, Player player, Play play) {
        this.world = world;
        this.air = air;
        this.player = player;
        this.play = play;
    }

    static boolean has(String name) {
        return name.startsWith("use-");
    }

    @Override
    public boolean behind() {
        return behind;
    }

    @Override
    public double[] films() {
        if (held) {
            player.gifts.way = Gifts.Way.HELD; // nothing keeps them there while the picture waits for the world
        }
        return feet;
    }

    private Person partner() {
        return play.town() == null ? null : play.town().folk.sparring();
    }

    private static int x(View v) {
        return 40 * (NAMES.indexOf(v.place()) % 14) - 280;
    }

    private static int z(View v) {
        return -(int) Math.sqrt(OUT * OUT - x(v) * x(v)) - (NAMES.indexOf(v.place()) >= 14 ? 45 : 0);
    }

    @Override
    public View approach(View v) {
        play.close();
        play.own.shed();
        for (Person p = partner(); p != null && !p.dead(); p = partner()) {
            play.town().folk.gone(play.town(), p, false); // or they walk through the next picture
        }
        play.spar("none", false);
        play.own.hand = null;
        play.arts.around.tied.off();
        play.own.hooks.clear();
        play.own.injuries.clear();
        play.devices.clear();
        play.pit().empty();
        play.lit("");
        input.jump = false;
        feet = null;
        behind = held = false;
        return cave(v.place().substring(4)) ? new View(v.name(), x(v), Y + 2, z(v), 0, 0, v.kind(), v.time()) : new View(v.name(), 0, -430, 870, 0, 0, v.kind(), v.time());
    }

    /** Whether it is in a hollow dug for it, in the dark, and not on the ledge. */
    private static boolean cave(String what) {
        return what.startsWith("noon") || what.startsWith("torch") || what.startsWith("rope") || what.startsWith("thorn");
    }

    @Override
    public View play(View v) {
        String what = v.place().substring(4);
        String thing = what.split("-")[0];
        int x = x(v);
        int z = z(v);
        if (cave(what)) {
            hollow(x + 6, Y, z, 13, 9, 7);
            stand(x - 1, Y + 1.5, z + 0.5, 0, -8);
            if (!thing.equals("noon")) {
                play.own.hooks.add(new Item(Kind.LAMP));
            }
        } else {
            stand(0.5, -430, 870.5, 30, -8);
        }
        switch (thing) {
            case "anchor" -> {
                player.teleport(player.x + 3, player.y + 4.5, player.z);
                player.onGround = false;
                play.own.hand = new Item(Kind.BREATH_ANCHOR);
                moves(0.5);
                held = true;
            }
            case "nail" -> {
                play.own.hand = new Item(Kind.NAIL);
                play.spar(what.contains("goat") ? "goat" : "person", true, null);
                double pitch = -18;
                if (what.contains("goat")) {
                    double[] by = ahead(3.3, 0);
                    var it = play.pit().all().stream().filter(s -> s.kind().equals("GOATS")).min(java.util.Comparator.comparingDouble(s -> Math.hypot(s.x() - by[0], s.z() - by[1]))).orElseThrow();
                    // Within an arm's length of it, at its side.
                    double x0 = it.x() - 1.5 * Math.cos(Math.toRadians(player.yaw));
                    double z0 = it.z() - 1.5 * Math.sin(Math.toRadians(player.yaw));
                    double stands = com.example.abyss.life.Footing.ground(world, x0, it.y(), z0, 2, 4);
                    player.teleport(x0, stands, z0);
                    pitch = Math.toDegrees(Math.atan2(it.y() + 0.95 - stands - player.eyes(), 1.5));
                }
                pass(0.2);
                for (int i = 0; i < 6 && play.devices.isEmpty(); i++) {
                    player.pitch = (float) pitch;
                    look();
                    play.strike();
                    pass(0.8);
                }
                pass(1.2);
            }
            case "pick" -> {
                play.own.hand = new Item(Kind.JOINT_PICK);
                play.spar("guard", true, null);
                pass(0.2);
                look();
                play.strike();
                pass(0.8);
            }
            case "water" -> {
                double[] at = ahead(5, 0);
                play.devices.add(new Device(new Item(Kind.UPWARD_BUCKET), at[0], player.y, at[1], 0, air.age(), player.y + 11));
                double[] was = {player.x, player.z};
                double[] by = ahead(3.65, 0);
                player.teleport(by[0], player.y, by[1]);
                play.spar("person", true, null);
                player.teleport(was[0], player.y, was[1]);
                for (Kind k : List.of(Kind.APPLE, Kind.CRATE, Kind.BOTTLE)) {
                    play.lying.drop(new Item(k), at[0] + 0.4, player.y + 0.4 + k.ordinal() % 3, at[1] - 0.3, 0, 0, 0, 0, air.age());
                }
                pass(0.75);
                player.pitch = 12;
            }
            case "noon" -> {
                play.lit("noon");
                play.spar("fight", false, Kind.SWORD);
                pass(1.5); // it is uncorked already
            }
            case "torch", "rope", "thorn" -> {
                play.own.hand = new Item(Kind.BOW);
                play.own.bag.put(new Item(Kind.ARROW, 9, ""));
                for (Kind k : List.of(Kind.TORCH, Kind.COIL, Kind.QUICKTHORN)) {
                    Item had = play.own.all().stream().filter(i -> i.kind() == k).findFirst().orElse(null);
                    if (had != null) {
                        play.own.part(had, had.count());
                    }
                }
                play.own.bag.put(new Item(thing.equals("torch") ? Kind.TORCH : thing.equals("rope") ? Kind.COIL : Kind.QUICKTHORN));
                for (int i = 0; i < 6; i++) { // something that burns, and that an arrow stays in
                    for (int j = 1; j < 9; j++) {
                        world.setBlock(x + 13, Y + j, z - 2 + i, VoxelType.PLANK);
                    }
                }
                pass(0.1);
                player.pitch = thing.equals("rope") ? 24 : thing.equals("thorn") ? -12 : 4;
                use();
                if (what.contains("draw")) {
                    play.press(true);
                    pass(0.9);
                } else if (what.contains("lands") || what.contains("hangs") || what.contains("flies")) {
                    play.aiming.shoots(1);
                    pass(what.contains("flies") ? 0.18 : what.contains("lands") && thing.equals("torch") ? 2.4 : 1.6);
                } else {
                    pass(0.2);
                }
            }
            default -> {
            }
        }
        behind = what.endsWith("behind");
        if (what.endsWith("side")) {
            boolean far = thing.equals("water") || what.contains("flies");
            return beside(v, far ? 9 : thing.equals("noon") ? 5 : 3.6, thing.equals("water") ? 1.9 : 1.3, far ? 4.5 : thing.equals("anchor") ? 0 : 1);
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
        return new View(v.name(), (float) x, (float) (player.y + (held ? -0.6 : 0.1)), (float) z, (float) Math.toDegrees(Math.atan2(at[1] - z, at[0] - x)), away > 6 ? 10 : -4, v.kind(), v.time());
    }

    private double[] ahead(double far, double left) {
        double yaw = Math.toRadians(player.yaw);
        return new double[]{player.x + far * Math.cos(yaw) + left * Math.sin(yaw), player.z + far * Math.sin(yaw) - left * Math.cos(yaw)};
    }

    private float[] dir() {
        double y = Math.toRadians(player.yaw);
        double p = Math.toRadians(player.pitch);
        return new float[]{(float) (Math.cos(p) * Math.cos(y)), (float) Math.sin(p), (float) (Math.cos(p) * Math.sin(y))};
    }

    private void use() {
        float[] d = dir();
        play.use(true, true, player.x, player.y + player.eyes(), player.z, d[0], d[1], d[2], TICK);
        play.use(false, false, player.x, player.y + player.eyes(), player.z, d[0], d[1], d[2], TICK);
    }

    private void look() {
        float[] d = dir();
        play.look(player.x, player.y + player.eyes(), player.z, d[0], d[1], d[2]);
    }

    private void hollow(int x, int y, int z, double wide, double high, double deep) {
        for (int j = 0; j <= high + 1; j++) {
            for (int k = (int) -deep - 2; k <= deep + 2; k++) {
                for (int i = (int) -wide - 2; i <= wide + 2; i++) {
                    double uneven = 0.12 * Math.sin((x + i) * 1.3 + (y + j) * 0.9) + 0.10 * Math.sin((z + k) * 1.7 + (y + j) * 1.1 + 2);
                    if (1.15 * Math.pow(i / wide, 2) + Math.pow(k / deep, 2) + Math.pow(j / high, 2) + uneven < 1) {
                        world.setBlock(x + i, y + j, z + k, j < 1 ? VoxelType.STONE : VoxelType.AIR);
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
        player.teleport(x, at, z);
        player.flying = player.noclip = false;
        player.onGround = true;
        player.yaw = yaw;
        player.pitch = pitch;
    }

    /** Time goes by, and they stand still. */
    private void pass(double seconds) {
        for (int i = 0; i < Math.max(1, Math.round(seconds * 60)); i++) {
            air.tick(TICK);
            play.looks(TICK);
            play.own.injuries.clear();
            play.tick(TICK);
        }
    }

    /** And they move as their body does. */
    private void moves(double seconds) {
        for (int i = 0; i < Math.max(1, Math.round(seconds * 60)); i++) {
            air.tick(TICK);
            player.tick(world, input, TICK);
            play.tick(TICK);
        }
    }
}
