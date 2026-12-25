package com.example.abyss.core;

import com.example.abyss.build.Work;
import com.example.abyss.entity.Player;
import com.example.abyss.life.Footing;
import com.example.abyss.mob.Pit;
import com.example.abyss.sound.Noises;
import com.example.abyss.entity.PlayerInput;
import com.example.abyss.play.Play;
import com.example.abyss.world.gen.island.Lift;
import com.example.abyss.world.gen.island.TownMap;
import com.example.abyss.world.gen.island.TownPlan;
import com.example.abyss.world.power.Powers;
import com.example.abyss.world.voxel.VoxelType;

import com.example.abyss.world.gen.Layer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

/** What {@link FlythroughBenchmark} times, by name: places looked round from, and pieces of play. */
final class BenchmarkScenes {

    private BenchmarkScenes() {
    }

    /** Something whose frames are timed. */
    abstract static class Scene {
        final String name;
        /** How long it is timed, once it has loaded. */
        final float seconds;

        Scene(String name, float seconds) {
            this.name = name;
            this.seconds = seconds;
        }

        /** Puts the player where it is: each frame until everything there has loaded. */
        abstract void hold(AbyssGame game);

        /** Timing begins. */
        void begin(AbyssGame game) {
        }

        /** Each frame from then on, {@code t} seconds after. */
        void frame(AbyssGame game, float t, float dt) {
        }

        /** What the player does in a tick. */
        void input(PlayerInput input, Player player, float dt) {
        }

        /** The power used now, or null. */
        Powers.Power use() {
            return null;
        }

        /** Timing is over; what there is to say besides the times, or null. */
        String end(AbyssGame game) {
            return null;
        }
    }

    /** Names that stand for several. */
    private static final Map<String, List<String>> GROUPS = new LinkedHashMap<>();
    private static final Map<String, Supplier<Scene>> SCENES = new LinkedHashMap<>();

    static {
        // Round the town, in the air: the oldest of these, and never changed, to be held against.
        put("square", () -> {
            TownMap.Building square = map().all(TownPlan.Kind.SQUARE).getFirst();
            double[] middle = square.at(square.front() / 2.0, square.deep() / 2.0);
            return new Round("square", middle[0], square.y() + 9, middle[1], 26);
        });
        put("station", () -> {
            Lift lift = map().lifts.getFirst();
            return new Round("station", lift.topX, lift.topY + 7, lift.topZ, 22);
        });
        put("port", () -> new Round("port", map().site.quay().x(), 16, map().site.quay().z(), 45));
        // On foot.
        put("stand", () -> {
            double[] at = square();
            return new Spot("stand", at[0], at[1], at[2], 90, -4, true);
        });
        put("walk", Walk::new);
        // Falling down the middle of the pit, from over the town.
        put("fall", Fall::new);
        // Fast, level and turning: over the island and the town, and far below with blocks in the way.
        put("over-island", () -> new Flight("over-island", 0, 230, 1000, 250, 14, false));
        put("fast", () -> new Flight("fast", 1590, -9250, 0, 2500, 90, true));
        put("fast-rock", () -> new Flight("fast-rock", 1590, -6300, 0, 2500, 90, false));
        // One place in every layer, down to the bottom.
        put("sky", () -> new Spot("sky", 0, 1700, 3000, 270, -33, false));
        put("rim", () -> new Spot("rim", 0, 140, 1080, 270, -20, false));
        put("edge", () -> new Spot("edge", 0, -436, 870, 30, -4, true));
        put("forest", () -> new Spot("forest", 0, -1080, 250, 90, -12, false));
        put("gardens", () -> new Spot("gardens", 222, -1721.6, 140, 0, -7, false));
        put("throat", () -> new Spot("throat", 0, -3200, 0, 30, -30, false));
        put("clouds", () -> new Spot("clouds", 300, -4310, 200, 30, -4, false));
        put("splinters", () -> new Spot("splinters", 1900, -6540, 480, 194, 8, true));
        put("giants", () -> new Spot("giants", 0, -7400, -2600, 90, 6, false));
        put("oceania", () -> new Spot("oceania", 0, -9385, -5450, 90, -4, false));
        put("drain", () -> new Spot("drain", 0, -10500, 0, 30, -30, false));
        put("boiler", () -> new Spot("boiler", 0, -11900, -650, 90, -16, false));
        put("source", () -> new Spot("source", 0, -12520, -240, 90, -12, false));
        // What people built down there: the Tide House, whose hammer moves, and a rock room in the Splinters whose people died in it.
        put("shelter", () -> new Spot("shelter", 504.7, -9392.1, 5564.7, 136, -14, false));
        put("ruin", () -> new Spot("ruin", -106.9, -6698, 57, -167, -27, false));
        // Pieces of play.
        put("base", Base::new);
        put("rubble", Rubble::new);
        put("eruption", () -> new Spot("eruption", -640, -9352, 0, 0, 15, false) {
            @Override
            void begin(AbyssGame game) {
                game.air().setTime(606);
            }
        });
        put("bag", () -> new Open("bag"));
        put("book", () -> new Open("book"));
        put("start", Start::new);

        GROUPS.put("town", List.of("square", "station", "port"));
        put("wild-edge", () -> new Wilds("wild-edge", "GOATS", 14, true));
        put("wild-forest", () -> new Wilds("wild-forest", "OXEN", 22, true));
        put("wild-forest-empty", () -> new Wilds("wild-forest-empty", "OXEN", 22, false));
        GROUPS.put("wild", List.of("wild-edge", "wild-forest", "wild-forest-empty"));
        List<String> deep = new ArrayList<>();
        for (Layer l : List.of(Layer.THE_THROAT, Layer.CLOUD_FLOOR, Layer.OCEANIA, Layer.THE_BOILER)) {
            String name = "deep-" + l.name().toLowerCase(java.util.Locale.ROOT).replace("the_", "").replace('_', '-');
            put(name, () -> new Deeps(name, l, true));
            put(name + "-empty", () -> new Deeps(name + "-empty", l, false));
            deep.add(name);
            deep.add(name + "-empty");
        }
        GROUPS.put("deep", deep);
        GROUPS.put("foot", List.of("stand", "walk"));
        GROUPS.put("fly", List.of("fall", "over-island", "fast", "fast-rock"));
        GROUPS.put("layers", List.of("sky", "rim", "edge", "forest", "gardens", "throat", "clouds", "splinters", "giants", "oceania", "drain", "boiler", "source"));
        GROUPS.put("places", List.of("shelter", "ruin"));
        GROUPS.put("play", List.of("base", "rubble", "eruption", "bag", "book"));
        GROUPS.put("all", List.of("town", "foot", "fly", "layers", "places", "play", "wild", "deep"));
    }

    private static void put(String name, Supplier<Scene> scene) {
        SCENES.put(name, scene);
    }

    /** The scenes with these names, separated by commas; a group's name stands for all in it. */
    static List<Scene> named(String names) {
        List<Scene> out = new ArrayList<>();
        for (String name : names.split(",")) {
            name = name.trim().toLowerCase(Locale.ROOT);
            if (GROUPS.containsKey(name)) {
                out.addAll(named(String.join(",", GROUPS.get(name))));
            } else if (SCENES.containsKey(name)) {
                out.add(SCENES.get(name).get());
            } else {
                throw new IllegalArgumentException("No scene " + name + "; there are " + SCENES.keySet() + " and the groups " + GROUPS.keySet());
            }
        }
        return out;
    }

    private static TownMap map() {
        return TownMap.of(AbyssGame.SEED);
    }

    /** On the square, a few steps from its edge. */
    private static double[] square() {
        TownMap.Building square = map().all(TownPlan.Kind.SQUARE).getFirst();
        double[] at = square.at(62, 8);
        return new double[]{at[0], square.y() + 0.7, at[1]};
    }

    private static void hover(Player p, double x, double y, double z, float yaw, float pitch) {
        p.noclip = true;
        p.flying = true;
        p.teleport(x, y, z);
        p.yaw = yaw;
        p.pitch = pitch;
    }

    /** Puts the player on their feet on the first ground under where they are. */
    private static void drop(AbyssGame game) {
        Player p = game.player();
        int x = (int) Math.floor(p.x);
        int z = (int) Math.floor(p.z);
        for (int y = (int) Math.floor(p.y); y > p.y - 60; y--) {
            int id = game.world().getBlock(x, y, z);
            if (id > 0 && VoxelType.isSolid(id)) {
                p.teleport(p.x, y + 1.01, p.z);
                break;
            }
        }
        p.noclip = false;
        p.flying = false;
    }

    /** Circles a place once, looking at it from above. */
    private static final class Round extends Scene {
        private final double x;
        private final double y;
        private final double z;
        private final double radius;
        private double angle;

        Round(String name, double x, double y, double z, double radius) {
            super(name, 12);
            this.x = x;
            this.y = y;
            this.z = z;
            this.radius = radius;
        }

        @Override
        void hold(AbyssGame game) {
            hover(game.player(), x + Math.cos(angle) * radius, y, z + Math.sin(angle) * radius, (float) Math.toDegrees(angle) + 180, -18);
        }

        @Override
        void frame(AbyssGame game, float t, float dt) {
            angle += 2 * Math.PI / seconds * dt;
            hold(game);
        }
    }

    /** Stands (or hangs in the air) somewhere and looks once all round. */
    private static class Spot extends Scene {
        private final double x;
        private final double y;
        private final double z;
        private final float yaw;
        private final float pitch;
        private final boolean stands;

        Spot(String name, double x, double y, double z, float yaw, float pitch, boolean stands) {
            super(name, 12);
            this.x = x;
            this.y = y;
            this.z = z;
            this.yaw = yaw;
            this.pitch = pitch;
            this.stands = stands;
        }

        @Override
        void hold(AbyssGame game) {
            hover(game.player(), x, y, z, yaw, pitch);
        }

        @Override
        void begin(AbyssGame game) {
            if (stands) {
                drop(game);
            }
        }

        @Override
        void frame(AbyssGame game, float t, float dt) {
            game.player().yaw += 360 / seconds * dt;
        }

        @Override
        String end(AbyssGame game) {
            Player p = game.player();
            List<Pit.Seen> all = game.play().pit().all();
            long near = all.stream().filter(m -> Math.hypot(m.x() - p.x, m.z() - p.z) < 30).count();
            return all.isEmpty() ? null : all.size() + " creatures, " + near + " within 30 blocks";
        }
    }

    /** On a ledge with more than twice as much living round one as came together in simulated walks: the forest's at night, when it hunts. Or with none of it, to hold against. */
    private static final class Wilds extends Spot {
        private static final List<String> EDGE = List.of("GOATS", "GOATS", "TERNS", "SNUFFER", "PACKWEARER", "GLIMS");
        private static final List<String> FOREST = List.of("OXEN", "GOATS", "MOTHS", "MOTHS", "CAT", "CAT", "STUMP", "STUMP", "FOLLOWER", "SNUFFER", "PACKWEARER", "GLIMS");
        private final String home;
        private final double hour;
        private final boolean lives;

        Wilds(String name, String home, double hour, boolean lives) {
            this(name, home, hour, lives, WildScenes.find(new Pit(AbyssGame.SEED, new Noises()), home));
        }

        private Wilds(String name, String home, double hour, boolean lives, Pit.Seen at) {
            super(name, at.x(), at.y() + 3, at.z(), 0, -6, true);
            this.home = home;
            this.hour = hour;
            this.lives = lives;
        }

        @Override
        void begin(AbyssGame game) {
            super.begin(game);
            game.air().day.hold(hour, false);
            Pit pit = game.play().pit();
            pit.empty();
            if (hour > 20) {
                game.play().lit("lamp");
            }
            Player p = game.player();
            List<String> all = home.equals("GOATS") ? EDGE : FOREST;
            for (int i = 0; lives && i < all.size(); i++) {
                double a = 2 * Math.PI * i / all.size();
                double x = p.x + Math.cos(a) * (9 + i % 3 * 5);
                double z = p.z + Math.sin(a) * (9 + i % 3 * 5);
                double g = Footing.ground(game.world(), x, p.y, z, 8, 12);
                if (!Double.isNaN(g)) {
                    pit.put(all.get(i), x, g, z, a, i);
                }
            }
        }
    }

    /** Among those who live below the forest, where most of them live close together in a layer, and the same place without them: the Throat at dusk, the rest at noon. */
    private static final class Deeps extends Spot {
        private final double hour;
        private final boolean lives;
        private boolean set;

        Deeps(String name, Layer l, boolean lives) {
            this(name, l == Layer.THE_THROAT ? 20.8 : 12, lives, busiest(l));
        }

        private Deeps(String name, double hour, boolean lives, double[] at) {
            super(name, at[0], at[1], at[2], 0, -10, false);
            this.hour = hour;
            this.lives = lives;
        }

        /** Before the home in a layer that has the most others round it, on the side the shaft is on. */
        private static double[] busiest(Layer l) {
            Pit pit = new Pit(AbyssGame.SEED, new Noises());
            List<Pit.Seen> all = pit.homes(0, (l.getYStart() + l.getYEnd()) / 2.0, 0, 9000, (l.getYStart() - l.getYEnd()) / 2.0);
            double[] best = {0, 0, 0};
            int most = 0;
            for (Pit.Seen s : all) {
                List<Pit.Seen> near = all.stream().filter(o -> Math.hypot(o.x() - s.x(), o.z() - s.z()) < 90 && Math.abs(o.y() - s.y()) < 45).toList();
                if (near.size() > most) {
                    most = near.size();
                    double r = Math.max(1, Math.hypot(s.x(), s.z()));
                    double in = Math.max(0, 1 - 6 / r);
                    best = new double[]{s.x() * in, s.y() + 3, s.z() * in};
                }
            }
            return best;
        }

        /** While it loads already: the birds' ways at that time are found then, as they are long before in a world that runs. */
        @Override
        void hold(AbyssGame game) {
            super.hold(game);
            if (!set) {
                set = true;
                game.air().day.hold(hour, false);
                game.air().setAge(300 * 40 + 10);
            }
        }

        @Override
        void begin(AbyssGame game) {
            super.begin(game);
            game.renderer().swarming = lives;
            Pit pit = game.play().pit();
            pit.empty();
            if (lives) {
                pit.natural();
            }
        }
    }

    /** Walks from the square along Gate Street and Lip Row, among the people. */
    private static final class Walk extends Scene {
        private final List<double[]> way = new ArrayList<>();
        private int next = 1;
        private double x;
        private double z;
        private float stuck;
        private int jumps;
        private double walked;

        Walk() {
            super("walk", 30);
            way.add(square());
            for (String street : List.of("Gate Street", "Lip Row")) {
                for (double[] p : TownMap.along(TownMap.street(map().townStreets, street), 6)) {
                    way.add(p);
                }
            }
        }

        @Override
        void hold(AbyssGame game) {
            double[] at = way.getFirst();
            hover(game.player(), at[0], at[1], at[2], 0, -4);
        }

        @Override
        void begin(AbyssGame game) {
            drop(game);
            x = game.player().x;
            z = game.player().z;
        }

        @Override
        void input(PlayerInput input, Player player, float dt) {
            double[] to = way.get(next);
            double dx = to[0] - player.x;
            double dz = to[2] - player.z;
            if (Math.hypot(dx, dz) < 1.5 && next < way.size() - 1) {
                next++;
            }
            float turn = (float) Math.toDegrees(Math.atan2(dz, dx)) - player.yaw;
            turn -= 360 * Math.round(turn / 360);
            player.yaw += Math.clamp(turn, -200 * dt, 200 * dt);
            input.forward = 1;
            double moved = Math.hypot(player.x - x, player.z - z);
            walked += moved;
            stuck = moved < 0.4 * 4.6 * dt ? stuck + dt : 0;
            x = player.x;
            z = player.z;
            if (stuck > 0.8f) { // something stands in the way: over it
                input.jump = true;
                if (stuck > 2.5f) {
                    player.teleport(to[0], to[1] + 1.5, to[2]);
                    x = player.x;
                    z = player.z;
                    jumps++;
                    stuck = 0;
                }
            }
        }

        @Override
        String end(AbyssGame game) {
            return String.format(Locale.ROOT, "walked %.0f blocks%s", walked, jumps == 0 ? "" : ", and was put past an obstacle " + jumps + " times");
        }
    }

    /** Falls down the middle of the pit from the height of the town. */
    private static final class Fall extends Scene {
        Fall() {
            super("fall", 16);
        }

        @Override
        void hold(AbyssGame game) {
            hover(game.player(), 40, 60, 0, 0, -40);
        }

        @Override
        void begin(AbyssGame game) {
            game.player().noclip = false;
            game.player().flying = false;
        }

        @Override
        void frame(AbyssGame game, float t, float dt) {
            game.player().yaw += 20 * dt;
        }

        @Override
        String end(AbyssGame game) {
            return String.format(Locale.ROOT, "fell to y %.0f", game.player().y);
        }
    }

    /** Flies level at a speed, turning all the while, with or without being stopped by blocks. */
    private static final class Flight extends Scene {
        private static final float SPRINT = 60f / 14f;
        private final double x;
        private final double y;
        private final double z;
        private final float speed;
        private final float turn;
        private final boolean collides;
        private double far;
        private double lastX;
        private double lastZ;
        private int ticks;
        private int late;

        Flight(String name, double x, double y, double z, float speed, float turn, boolean collides) {
            super(name, 12);
            this.x = x;
            this.y = y;
            this.z = z;
            this.speed = speed;
            this.turn = turn;
            this.collides = collides;
        }

        @Override
        void hold(AbyssGame game) {
            // So that it goes round the middle of the world.
            hover(game.player(), x, y, z, (float) Math.toDegrees(Math.atan2(z, x)) + 90, -8);
        }

        @Override
        void begin(AbyssGame game) {
            Player p = game.player();
            p.noclip = !collides;
            p.setFlySpeed(speed / SPRINT);
            lastX = p.x;
            lastZ = p.z;
        }

        @Override
        void input(PlayerInput input, Player player, float dt) {
            input.forward = 1;
            input.sprint = true;
            player.yaw += turn * dt;
            far += Math.hypot(player.x - lastX, player.z - lastZ);
            lastX = player.x;
            lastZ = player.z;
            ticks++;
            late += player.waitingForChunks ? 1 : 0;
        }

        @Override
        String end(AbyssGame game) {
            game.player().setFlySpeed(Player.FLY_SPEED);
            return String.format(Locale.ROOT, "flew %.0f of %.0f blocks a second, stopped by missing chunks in %.1f%% of ticks", far / ticks * 60, speed, 100.0 * late / ticks);
        }
    }

    /** Stands in a base that was just built, with as many lamps as there is room for. */
    private static final class Base extends Scene {
        private static final List<String> STEPS = List.of("beam", "frame", "gap", "front", "drawn", "door", "inside", "open");
        private int lamps;

        Base() {
            super("base", 12);
        }

        @Override
        void hold(AbyssGame game) {
            hover(game.player(), BaseScenes.IN_X, BaseScenes.Y + 2, BaseScenes.IN_Z, 0, 0);
        }

        @Override
        void begin(AbyssGame game) {
            Player p = game.player();
            Play play = game.hands().play;
            BaseScenes base = new BaseScenes(p, play);
            for (ViewCapture.View v : BaseScenes.views()) {
                String step = v.name().substring("base-".length());
                if (STEPS.contains(step)) {
                    if (step.equals(STEPS.getFirst())) {
                        base.approach(v);
                    }
                    base.play(v);
                }
            }
            hover(p, BaseScenes.IN_X, BaseScenes.Y + 2, BaseScenes.IN_Z, 0, 0);
            drop(game);
            if (!play.builds()) {
                play.pouch();
            }
            play.builds(Work.Sort.LAMP);
            for (int i = 0; i < 40; i++) { // all round, at the walls and overhead
                double yaw = i * 2.4;
                double pitch = -0.2 + 0.09 * (i % 13);
                float dx = (float) (Math.cos(pitch) * Math.cos(yaw));
                float dy = (float) Math.sin(pitch);
                float dz = (float) (Math.cos(pitch) * Math.sin(yaw));
                play.look(p.x, p.y + Player.EYE_HEIGHT, p.z, dx, dy, dz);
                play.use(true, true, p.x, p.y + Player.EYE_HEIGHT, p.z, dx, dy, dz, 0);
            }
            play.pouch();
            play.said();
            lamps = (int) play.works.all().stream().filter(w -> w.sort == Work.Sort.LAMP).count();
        }

        @Override
        void frame(AbyssGame game, float t, float dt) {
            game.player().yaw += 30 * dt;
        }

        @Override
        String end(AbyssGame game) {
            return lamps + " lamps, " + game.hands().play.works.all().size() + " things built";
        }
    }

    /** Blows craters into the wall of the Throat, a second and a half apart: the rubble falls and settles. */
    private static final class Rubble extends Scene {
        private float next;
        private float time;

        Rubble() {
            super("rubble", 12);
        }

        @Override
        void hold(AbyssGame game) {
            hover(game.player(), 18, -3000, 0, 0, 0);
        }

        @Override
        void frame(AbyssGame game, float t, float dt) {
            time = t;
            game.player().yaw += 30 * dt;
            game.player().pitch = -20 + 20 * (float) Math.cos(t);
        }

        @Override
        Powers.Power use() {
            if (time < next) {
                return null;
            }
            next += 1.5f;
            return Powers.Power.BLAST;
        }
    }

    /** Stands on the square with the bag laid out, or leafs through a book with everything in it. */
    private static final class Open extends Scene {
        private float next = 1;

        Open(String name) {
            super(name, 10);
        }

        @Override
        void hold(AbyssGame game) {
            double[] at = square();
            hover(game.player(), at[0], at[1], at[2], 90, -8);
        }

        @Override
        void begin(AbyssGame game) {
            drop(game);
            game.hands().scene(name.equals("bag") ? "hands-bag" : "book-many");
        }

        @Override
        void frame(AbyssGame game, float t, float dt) {
            if (name.equals("book") && t > next) {
                next++;
                game.hands().play.reading.leaf(1);
            }
        }

        @Override
        String end(AbyssGame game) {
            game.hands().play.close();
            return null;
        }
    }

    /** A new game's first minute, from its first frame, where it begins: nothing has loaded and nobody is there yet. */
    static final class Start extends Scene {
        private float loaded = -1;
        private float people = -1;

        Start() {
            super("start", 60);
        }

        @Override
        void hold(AbyssGame game) {
            game.player().noclip = false;
            game.toSpawn();
        }

        @Override
        void frame(AbyssGame game, float t, float dt) {
            game.player().yaw += 12 * dt;
            if (loaded < 0 && t > 0.5f && game.loaded()) {
                loaded = t;
            }
            if (people < 0 && game.life().ready()) {
                people = t;
            }
        }

        @Override
        String end(AbyssGame game) {
            return String.format(Locale.ROOT, "all of the terrain there after %.1f s, the people after %.1f s", loaded, people);
        }
    }
}
