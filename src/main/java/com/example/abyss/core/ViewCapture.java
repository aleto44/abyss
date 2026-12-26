package com.example.abyss.core;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.example.abyss.world.gen.island.IslandShape;
import com.example.abyss.world.gen.island.IslandSites;
import com.example.abyss.world.gen.island.Lift;
import com.example.abyss.world.gen.island.Town;
import com.example.abyss.world.gen.island.TownMap;
import com.example.abyss.world.gen.island.TownPlan;
import com.example.abyss.world.gen.island.Waterfalls;
import com.example.abyss.entity.Player;
import com.example.abyss.item.Finds;
import com.example.abyss.life.Life;
import com.example.abyss.world.air.Day;
import com.example.abyss.render.RenderStats;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.voxel.VoxelType;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.Locale;

/**
 * Renders fixed views to PNG files without anyone at the screen, then exits. Each view waits
 * until near and distant terrain have finished loading and uploading, so the picture is the
 * finished scene and not whatever streamed in first.
 * <p>
 * With a baseline folder it also compares each picture against the one of the same name
 * there and fails when too many pixels changed: a quick check that a change didn't break
 * rendering, usable on a machine with no monitor (under {@code xvfb-run} on Linux).
 */
final class ViewCapture {

    /** How a view's camera is placed. */
    enum Kind {
        /** Exactly where the view says. */
        FREE,
        /** A player standing on the ground under (x, y, z): the camera at their eyes. */
        EYE,
        /**
         * A player standing on the ground under (x, y, z), drawn as a figure, and the camera
         * behind and above them looking the view's way: to judge the size of things.
         */
        THIRD,
        /**
         * A model ({@code Models.mushroomWalker}) standing on the ground under (x, y, z), facing
         * the camera, which stands behind and above it as for {@link #THIRD}.
         */
        MODEL,
        /**
         * Free, by someone at their work: x is how far in front of them, y how high over their feet, z how far to their right.
         * Who it is comes from the name: life-with-carter-2 is the second of them.
         */
        WITH,
        /** Free, a few steps from an artifact lying in the abyss: the one nearest to (x, y, z). */
        FIND,
        /** Free, before or in a shelter or an abandoned place: which comes from the name ({@link PlaceViews}). */
        PLACE,
        /** As {@link #EYE}, with something in the hands or the bag laid out: which comes from the name ({@link PlayMode#scene}). */
        HANDS,
        /** As {@link #EYE}, but as seen in third person: the game's own camera behind the player ({@code entity/CameraRig}). */
        BEHIND,
        /** Something between the player and the town, seen with their eyes, after what led to it ({@link TownScenes}). */
        MEET
    }

    /**
     * A camera position to capture. For {@link Kind#EYE} and {@link Kind#THIRD} views y is
     * where to start looking down for the ground (up, if it starts inside rock).
     * People and what they work are where they are at {@code time}, in seconds.
     * A name that ends in @ and an hour is of that hour, under a full moon at night, or with an n after it under none: {@code crater@22n}.
     */
    record View(String name, float x, float y, float z, float yaw, float pitch, Kind kind, float time) {
        View(String name, float x, float y, float z, float yaw, float pitch, Kind kind) {
            this(name, x, y, z, yaw, pitch, kind, 10);
        }

        View(String name, float x, float y, float z, float yaw, float pitch) {
            this(name, x, y, z, yaw, pitch, Kind.FREE);
        }

        /** The same view at an hour. */
        View at(String when) {
            return new View(name + '@' + when, x, y, z, yaw, pitch, kind, time);
        }

        /** Its name without the hour. */
        String place() {
            int at = name.indexOf('@');
            return at < 0 ? name : name.substring(0, at);
        }

        /** Holds the world at this view's hour; {@code otherwise} that for one that has none. */
        void hold(Day day, double otherwise) {
            String at = name.substring(name.indexOf('@') + 1);
            boolean dark = at.endsWith("n");
            day.hold(name.indexOf('@') < 0 ? otherwise : Double.parseDouble(dark ? at.substring(0, at.length() - 1) : at), dark && name.indexOf('@') >= 0);
        }
    }

    /** How far behind the figure the third-person camera stands, and how high over its feet. */
    static final float THIRD_BACK = 6f;
    static final float THIRD_UP = 2.4f;
    /** Furthest a view looks for the ground. */
    private static final int GROUND_SEARCH = 600;

    /**
     * The standard set: the island from the sea and from above, down the pit, then a view across
     * the shaft and one by its wall in each layer below.
     */
    static List<View> standardViews() {
        List<View> views = new ArrayList<>(List.of(
                new View("island-from-sea", 0, 1700, 7000, 270, -17),
                new View("crater", 0, 1700, 3000, 270, -33),
                new View("ring", 1250, 150, 0, 180, 0),
                // In the rim mountains' shadow, which must reach the camera and not stop short of it.
                new View("ring-shade", 1150, 170, 600, 180, -35),
                new View("coast", 4200, 25, 0, 180, 4),
                new View("open-sea", 4200, 25, 0, 0, -6),
                new View("pit-from-rim", 0, 140, 1080, 270, -35),
                new View("edge-ledges", 0, -380, 350, 90, -8),
                new View("forest-ledges", 0, -1080, 250, 90, -12),
                new View("forest-funnel", 0, -1380, -100, 90, -20),
                new View("edge-path", 0, -436, 870, 30, -4),
                new View("model-walker", 0, -436, 870, 30, 4, Kind.MODEL),
                new View("edge-grotto", 626, -222, 644, 47, -6),
                new View("grotto-mouth", 669, -230, 680, 45, -4),
                new View("shaft-upper", 0, -900, 0, 90, -20),
                new View("shaft-middle", 0, -2600, 0, 90, -20),
                new View("shaft-deep", 0, -3700, 0, 90, -20),
                new View("shaft-bottom", 0, -6000, 0, 90, -20),
                new View("looking-up", 0, -3000, 0, 0, 85),
                // One pair per lower layer: across the shaft, and close to its wall.
                new View("gardens-dome", 0, -1720, -250, 90, 25),
                new View("gardens-shaft", 0, -1700, 0, 30, -30),
                new View("gardens-wall", 420, -2000, 0, 0, -8),
                new View("gardens-foot", 0, -2150, -300, 90, -35),
                // Islands under islands: the shade of those overhead, from above and standing in it.
                new View("gardens-shade", 0, -1500, 0, 90, -65),
                new View("gardens-under", -160, -2268, -210, 45, -6),
                new View("throat-shaft", 0, -3200, 0, 30, -70),
                new View("throat-wall", 42, -3300, 0, 0, -6),
                new View("throat-cave", -11.4f, -3257, 19.3f, 49, -6),
                new View("throat-cave-room", 47.8f, -3264, 85.6f, 267, -4),
                new View("cloud-above", 300, -4310, 200, 30, -4),
                new View("cloud-below", 300, -4450, 200, 30, -18),
                new View("cloud-banks", 2400, -4560, -500, 160, -6),
                // A player's eye and a player seen from behind, for the size of things.
                new View("player-eye-spires", 1900, -6540, 480, 194, 16, Kind.EYE),
                new View("player-third-spires", 1900, -6540, 480, 194, 10, Kind.THIRD),
                new View("player-third-open", -2763, -6540, -873, 135, -16, Kind.THIRD),
                new View("player-eye-blocks", 1613, -6530, 1150, 225, 8, Kind.EYE),
                new View("player-third-blocks", 1640, -6530, 1096, 225, 8, Kind.THIRD),
                new View("player-third-pile", 1596, -6530, 1140, 300, 12, Kind.THIRD),
                new View("find-edge", 300, -430, 800, 0, 0, Kind.FIND),
                new View("find-forest", 0, -1100, 300, 0, 0, Kind.FIND),
                new View("find-gardens", 300, -2000, 0, 0, 0, Kind.FIND),
                new View("find-splinters", -1900, -6150, 1900, 0, 0, Kind.FIND),
                new View("find-boiler", 0, -11900, -650, 0, 0, Kind.FIND),
                new View("hands-lantern", 0, -436, 870, 30, -4, Kind.HANDS),
                new View("hands-pick", 0, -436, 870, 200, -4, Kind.HANDS),
                new View("hands-crate", 0, -436, 870, 30, -4, Kind.HANDS),
                // The knowledge book, as it fills: nothing in it, after a few trips, with all there is; layers, tools, and the pen at work.
                new View("book-empty", 0, -436, 870, 30, -14, Kind.HANDS),
                new View("book-copied-lights", 0, -436, 870, 30, -14, Kind.HANDS),
                new View("book-copied-town", 0, -436, 870, 30, -14, Kind.HANDS),
                new View("book-copied-edge", 0, -436, 870, 30, -14, Kind.HANDS),
                new View("book-copied-tools", 0, -436, 870, 30, -14, Kind.HANDS),
                new View("book-trips", 0, -436, 870, 30, -14, Kind.HANDS),
                new View("book-many", 0, -436, 870, 30, -14, Kind.HANDS),
                new View("book-arms", 0, -436, 870, 30, -14, Kind.HANDS),
                new View("book-small", 0, -436, 870, 30, -14, Kind.HANDS),
                new View("book-grown", 0, -436, 870, 30, -14, Kind.HANDS),
                new View("book-rare", 0, -436, 870, 30, -14, Kind.HANDS),
                new View("book-tools", 0, -436, 870, 30, -14, Kind.HANDS),
                new View("book-layer", 0, -436, 870, 30, -14, Kind.HANDS),
                new View("book-writing", 0, -436, 870, 30, -14, Kind.HANDS),
                new View("book-striking", 0, -436, 870, 30, -14, Kind.HANDS),
                new View("book-creatures", 0, -436, 870, 30, -14, Kind.HANDS),
                new View("book-deep", 0, -436, 870, 30, -14, Kind.HANDS),
                new View("book-behind", 0, -436, 870, 30, -14, Kind.HANDS),
                // A lantern in a cave and the same cave without; a rope tied to a peg, over an edge.
                new View("hands-dark", 47.8f, -3264, 85.6f, 87, -4, Kind.HANDS),
                new View("hands-lamp", 47.8f, -3264, 85.6f, 87, -4, Kind.HANDS),
                new View("hands-rope", -932.6f, -651.3f, -328.2f, -28, -42, Kind.HANDS),
                new View("hands-close", 0, -436, 870, 30, -4, Kind.HANDS),
                new View("hands-bag", 0, -436, 870, 30, -8, Kind.HANDS),
                new View("hands-behind", 0, -436, 870, 30, -14, Kind.HANDS),
                new View("light-lamp", 0, -436, 870, 30, -12, Kind.HANDS),
                new View("light-covered", 0, -436, 870, 30, -12, Kind.HANDS),
                new View("light-torch", 0, -436, 870, 30, -12, Kind.HANDS),
                new View("light-candle", 0, -436, 870, 30, -12, Kind.HANDS),
                new View("light-cap", 0, -436, 870, 30, -12, Kind.HANDS),
                new View("light-glowcap", 0, -436, 870, 30, -12, Kind.HANDS),
                new View("light-flare", 0, -436, 870, 30, -12, Kind.HANDS),
                new View("light-noon", 0, -436, 870, 30, -12, Kind.HANDS),
                new View("light-shade", 0, -436, 870, 30, -12, Kind.HANDS),
                new View("light-laid", 0, -436, 870, 30, -12, Kind.HANDS),
                new View("light-lamp-behind", 0, -436, 870, 30, -12, Kind.HANDS),
                new View("light-torch-behind", 0, -436, 870, 30, -12, Kind.HANDS),
                new View("light-cap-behind", 0, -436, 870, 30, -12, Kind.HANDS),
                new View("light-shade-behind", 0, -436, 870, 30, -12, Kind.HANDS),
                // The game's third-person camera: with room, looking down, up from the ground, so close that the player fades, in a cave.
                new View("behind-open", 0, -436, 870, 30, -14, Kind.BEHIND),
                new View("behind-down", 0, -436, 870, 30, -70, Kind.BEHIND),
                new View("behind-up", 0, -436, 870, 30, 35, Kind.BEHIND),
                new View("behind-fades", 0, -436, 870, 30, 62, Kind.BEHIND),
                new View("behind-room", 47.8f, -3264, 85.6f, 87, -4, Kind.BEHIND),
                new View("behind-blocks", 1613, -6530, 1150, 45, 8, Kind.BEHIND),
                // Cold: on a ledge of the wall inside the deck, and somebody wet at the port.
                new View("cold-breath", 3007, -4362, 1094, 100, -4, Kind.HANDS),
                new View("cold-shakes", 3007, -4362, 1094, 100, -4, Kind.HANDS),
                new View("cold-freezing", 3007, -4362, 1094, 100, -4, Kind.HANDS),
                new View("cold-torch", 3007, -4362, 1094, 100, -4, Kind.HANDS),
                new View("cold-breath-before", 3007, -4362, 1094, 190, -8, Kind.HANDS),
                new View("cold-freezing-before", 3007, -4362, 1094, 190, -8, Kind.HANDS),
                new View("cold-wet-before", 0, -436, 870, 30, -8, Kind.HANDS),
                // Mending: what does it, in the hand and at work.
                new View("mend-spool", 0, -436, 870, 30, -12, Kind.HANDS),
                new View("mend-glove", 0, -436, 870, 30, -12, Kind.HANDS),
                new View("mend-hands", 0, -436, 870, 30, -12, Kind.HANDS),
                new View("mend-winding", 0, -436, 870, 30, -12, Kind.HANDS),
                new View("mend-leg", 0, -436, 870, 30, -12, Kind.HANDS),
                new View("mend-splint", 0, -436, 870, 30, -12, Kind.HANDS),
                new View("mend-wound-before", 0, -436, 870, 30, -12, Kind.HANDS),
                new View("mend-early-before", 0, -436, 870, 30, -12, Kind.HANDS),
                new View("mend-hands-before", 0, -436, 870, 30, -12, Kind.HANDS),
                new View("mend-leg-before", 0, -436, 870, 30, -12, Kind.HANDS),
                new View("cloud-gorge", 1950, -6480, 0, 0, -38),
                new View("splinters-mountain", -2200, -6000, -900, 22, 6),
                new View("splinters-stump", -205, -5880, 600, 290, -24),
                new View("splinters-stump-foot", -60, -6085, 340, 280, 16),
                new View("splinters-roots", -1900, -6150, 1900, 315, -20),
                new View("splinters-ground", -1780, -6250, 420, 0, 6),
                new View("splinters-tubes", 600, -5450, 600, 225, -12),
                new View("cloud-spires", 2600, -5180, -1800, 145, -10),
                new View("splinters-pillars", -1700, -6330, 700, 338, 14),
                new View("splinters-tunnel", 560, -6440, -1370, 225, -8),
                new View("forest-tunnel", 310, -7480, -1250, 270, 38),
                new View("cloud-spires-low", -1900, -6300, 1500, 320, 14),
                new View("splinters-root-inside", -120, -7100, 0, 0, -35),
                new View("forest-dome", 0, -7400, -2600, 90, 6),
                new View("forest-giant", -1500, -7550, -1866, 180, 10),
                new View("forest-ceiling", -600, -7280, 600, 135, 40),
                new View("forest-roots", -1100, -7320, -300, 30, 14),
                new View("forest-bridges", 2200, -7500, 1000, 200, 0),
                new View("forest-canopy", 1400, -7780, -800, 160, -10),
                new View("hollow-trunk", 1000, -7600, 0, 180, 8),
                new View("hollow-inside", -150, -7280, 20, 0, -38),
                new View("oceania-under-canopy", 0, -8700, -3000, 90, 12),
                new View("oceania-crown", 2600, -9000, 300, 180, 16),
                new View("oceania-trunk-end", 760, -8230, 320, 203, 16),
                new View("oceania-shore", 0, -9385, -5450, 90, -4),
                new View("oceania-whirlpool", 0, -9370, -230, 90, -30),
                SeaScenes.rafts(),
                new View("drain-shaft", 0, -10500, 0, 30, -65),
                new View("drain-wall", -28, -10800, 0, 0, -12),
                new View("boiler-floor", 0, -11900, -650, 90, -16),
                new View("boiler-crystals", 350, -12050, 0, 0, -4),
                new View("source-core", 0, -12520, -240, 90, -12)));
        waterViews(views);
        PlaceViews.add(views);
        PlaceViews.ways(views);
        views.addAll(townViews());
        views.addAll(TownScenes.views());
        views.addAll(BaseScenes.views());
        views.addAll(WildScenes.views());
        views.addAll(LampScenes.views());
        views.addAll(KeeperScenes.views());
        views.addAll(HandyScenes.views());
        views.addAll(GrownScenes.views());
        views.addAll(GraveScenes.views());
        views.addAll(AroundScenes.views());
        views.addAll(DeepScenes.views());
        views.addAll(SeaScenes.views());
        return views;
    }

    /** The lakes and their streams, and the falls: wherever this seed has them. */
    private static void waterViews(List<View> views) {
        IslandShape shape = new IslandShape(AbyssGame.SEED);
        int n = 0;
        for (float[] at : shape.lakeBasins()) {
            // From down the slope and to one side, high enough to see the stream run in and out.
            double r = Math.hypot(at[0], at[1]);
            double ux = at[0] / r;
            double uz = at[1] / r;
            float level = shape.height(at[0], at[1]);
            if (++n <= 4) {
                look(views, "lake-" + n, at[0] - ux * 100 - uz * 110, level + 75, at[1] - uz * 100 + ux * 110, at[0], level, at[1], 10);
            }
            if (n == 1) {
                double x = at[0] - uz * 110;
                double z = at[1] + ux * 110;
                look(views, "lake-shore", x, shape.height((float) x, (float) z) + 4, z, at[0], level + 6, at[1], 10);
                // A quarter of the slope from above, as when flying over it.
                x = at[0] - ux * 60 - uz * 700;
                z = at[1] - uz * 60 + ux * 700;
                look(views, "lake-vale", x, 330, z, at[0], level, at[1], 10);
                look(views, "lake-vale-back", at[0] - ux * 60 + uz * 700, 330, at[1] - uz * 60 - ux * 700, at[0], level, at[1], 10);
            }
        }
        List<Waterfalls.Sheet> sheets = Waterfalls.forSeed(AbyssGame.SEED);
        sheets.stream().filter(s -> !s.rapid() && s.top() > 20).findFirst().ifPresent(s -> {
            // Up on the bank: the stream comes to its lip in a cut.
            float bank = shape.height((float) (s.ox() - s.ux() * 28 + s.px() * 12), (float) (s.oz() - s.uz() * 28 + s.pz() * 12));
            fall(views, "waterfall-lip", s, -28, 12, Math.max(s.top() + 11, bank + 8), 0, s.top());
            fall(views, "waterfall-close", s, 55, 22, s.top() - 6, 4, s.top() - 16);
            fall(views, "waterfall-far", s, 420, 160, s.top() + 30, 0, s.top() - 90);
        });
        sheets.stream().filter(s -> !s.rapid() && !s.frays() && s.top() < 20 && s.top() > -500 && s.top() - s.bottom() > 40).findFirst().ifPresent(s -> {
            fall(views, "waterfall-landing", s, 42, 18, s.bottom() + 12, 6, s.bottom() + 6);
            fall(views, "waterfall-stream", s, 30, 30, s.bottom() + 70, 14, s.bottom());
        });
        sheets.stream().filter(s -> s.frays()).findFirst().ifPresent(s ->
                fall(views, "waterfall-spray", s, 150, 40, s.end() + 40, 10, s.end() + 50));
        sheets.stream().filter(Waterfalls.Sheet::rapid).max(java.util.Comparator.comparingDouble(Waterfalls.Sheet::startHalfWidth)).ifPresent(s ->
                fall(views, "waterfall-steps", s, 16, 12, s.top() + 7, 0, s.bottom()));
    }

    /** From {@code out} blocks in front of a fall's lip and {@code side} beside it, to a point {@code to} blocks in front. */
    private static void fall(List<View> views, String name, Waterfalls.Sheet s, double out, double side, double y, double to, double ty) {
        look(views, name, s.ox() + s.ux() * out + s.px() * side, y, s.oz() + s.uz() * out + s.pz() * side, s.ox() + s.ux() * to, ty,
                s.oz() + s.uz() * to, 10);
    }

    /** The town and the port, wherever the plan put them: from above, and at a building's door, a few blocks off. */
    private static List<View> townViews() {
        List<View> views = new ArrayList<>();
        above(views, "town-above", TownPlan.Kind.TOWN_HALL, 190, 120);
        above(views, "town-hall", TownPlan.Kind.TOWN_HALL, 48, 9);
        above(views, "town-square", TownPlan.Kind.SQUARE, 11, 6);
        above(views, "town-yard", TownPlan.Kind.YARD, 26, 9);
        above(views, "port-above", TownPlan.Kind.WAREHOUSE, 150, 80);
        for (TownPlan.Kind kind : TownPlan.Kind.values()) {
            if (!kind.open && kind != TownPlan.Kind.TOWN_HALL) {
                above(views, "building-" + kind.name().toLowerCase(Locale.ROOT).replace('_', '-'), kind, 13, 3.5f);
            }
        }
        for (boolean stone : new boolean[]{false, true}) {
            int n = 0;
            for (int[] p : Town.onLegs(AbyssGame.SEED, stone)) {
                above(views, "legs-" + (stone ? "stone-" : "timber-") + ++n, p, 15, 0.5f);
            }
        }
        shoreRocks(views);
        ways(views);
        lifts(views);
        life(views);
        inside(views, "inside-inn", TownPlan.Kind.INN);
        // What is open, with a wall right behind the camera, so that they stand low on the screen or under it.
        for (int[] p : Town.places(AbyssGame.SEED, TownPlan.Kind.INN).stream().limit(1).toList()) {
            float yaw = (float) Math.toDegrees(Math.atan2(-p[4], -p[3]));
            for (String what : new String[]{"bag", "chest"}) {
                views.add(new View("hands-" + what + "-low-behind", p[0] + p[3] * 3.8f, p[1], p[2] + p[4] * 3.8f, yaw, -14, Kind.HANDS));
                views.add(new View("hands-" + what + "-under-behind", p[0] + p[3] * 2.6f, p[1], p[2] + p[4] * 2.6f, yaw, 14, Kind.HANDS));
            }
        }
        inside(views, "inside-house", TownPlan.Kind.HOUSE);
        inside(views, "inside-hall", TownPlan.Kind.TOWN_HALL);
        headquarters(views);
        // Up an ordinary flight of stairs, and into the tower with the winding ones.
        TownMap map = TownMap.of(AbyssGame.SEED);
        for (TownMap.Building b : map.all(TownPlan.Kind.INN).stream().limit(1).toList()) {
            at(views, "inside-stairs", map, TownPlan.Kind.INN, b.front() - 24, 9, 8, b.front() - 8, 20, 8);
        }
        for (TownMap.Building b : map.all(TownPlan.Kind.MAP_HOUSE).stream().limit(1).toList()) {
            at(views, "inside-tower", map, TownPlan.Kind.MAP_HOUSE, b.front() - 20, b.deep() - 10.5, 7, b.front() - 7, b.deep() - 10, 9);
        }
        return views;
    }

    /**
     * The shore near the port where the most ground lies exactly level with the sea, from the land side: the sea's
     * surface once flickered through the tops of those rocks.
     */
    private static void shoreRocks(List<View> views) {
        IslandShape shape = new IslandShape(AbyssGame.SEED);
        IslandSites.Spot quay = TownMap.of(AbyssGame.SEED).site.quay();
        int most = 0;
        int bx = 0;
        int bz = 0;
        for (int x = quay.x() - 240; x < quay.x() + 240; x += 12) {
            for (int z = quay.z() - 240; z < quay.z() + 240; z += 12) {
                int level = 0;
                for (int i = 0; i < 24 * 24; i += 2) {
                    if ((int) Math.floor(shape.height(x + i % 24, z + i / 24)) == IslandShape.SEA_LEVEL - 1) {
                        level++;
                    }
                }
                if (level > most) {
                    most = level;
                    bx = x + 12;
                    bz = z + 12;
                }
            }
        }
        double r = Math.hypot(bx, bz);
        look(views, "port-rocks", bx - bx / r * 26, 20, bz - bz / r * 26, bx, 0, bz, 10);
    }

    /** Looks at the first building of a kind from {@code back} blocks in front of its middle and {@code up} over its floor. */
    private static void above(List<View> views, String name, TownPlan.Kind kind, float back, float up) {
        for (int[] p : Town.places(AbyssGame.SEED, kind).stream().limit(1).toList()) {
            above(views, name, p, back, up);
        }
    }

    private static void above(List<View> views, String name, int[] p, float back, float up) {
        // A little to one side, to see two walls.
        float dx = p[3] * back + p[4] * back * 0.5f;
        float dz = p[4] * back + p[3] * back * 0.5f;
        views.add(new View(name, p[0] + dx, p[1] + up - 1.6f, p[2] + dz, (float) Math.toDegrees(Math.atan2(-dz, -dx)),
                -(float) Math.toDegrees(Math.atan2(up - 3, Math.hypot(dx, dz)))));
    }

    /** People at their work, from as near as somebody who walks by; and a lift through a round of loading. */
    private static void life(List<View> views) {
        TownMap map = TownMap.of(AbyssGame.SEED);
        at(views, "life-square", map, TownPlan.Kind.SQUARE, 62, 8, 9, 50, 50, 4);
        at(views, "life-stall", map, TownPlan.Kind.SQUARE, 26, -8, 7, 12, 14, 5);
        at(views, "life-smithy", map, TownPlan.Kind.SMITHY, 38, -4, 7, 22, 14, 4);
        at(views, "life-sawmill", map, TownPlan.Kind.SAWMILL, 70, -10, 14, 36, 30, 8);
        at(views, "life-timber-yard", map, TownPlan.Kind.SAWMILL, 40, -34, 22, 28, 28, 6);
        at(views, "life-cutting", map, TownPlan.Kind.CUTTING, 44, -30, 18, 44, 40, 4);
        at(views, "life-wall-of-names", map, TownPlan.Kind.WALL_OF_NAMES, 66, -10, 9, 34, 20, 3);
        at(views, "life-wash-house", map, TownPlan.Kind.WASH_HOUSE, 38, -8, 9, 16, 16, 4);
        at(views, "life-bakery", map, TownPlan.Kind.BAKERY, 28, 14, 7, 10, 14, 5);
        at(views, "life-inn", map, TownPlan.Kind.INN, 38, 10, 7, 18, 26, 4);
        at(views, "life-tavern", map, TownPlan.Kind.TAVERN, 38, 10, 7, 18, 26, 4);
        ropeStations(views, map);
        at(views, "life-hall", map, TownPlan.Kind.TOWN_HALL, 72, 40, 7, 60, 100, 6);
        at(views, "life-hall-front", map, TownPlan.Kind.TOWN_HALL, 40, -40, 7, 72, 0, 7);
        for (TownMap.Building b : map.all(TownPlan.Kind.TOWN_HALL).stream().limit(1).toList()) {
            // Before the seat; from the door; and behind the curtain, along what there is of him.
            double cx = b.front() / 2.0;
            at(views, "life-leader", map, TownPlan.Kind.TOWN_HALL, cx - 5, 72, 15, cx, 92, 13);
            at(views, "life-leader-side", map, TownPlan.Kind.TOWN_HALL, cx + 15, 80, 16, cx, 93, 13);
            for (TownMap.Door d : map.doors) {
                if (d.locked()) {
                    look(views, "inside-hall-door", d.x() + d.alongX() * 0.6 + d.outX() * 5 - d.alongX() * 2, d.y() + 2.2, d.z() + d.alongZ() * 0.6 + d.outZ() * 5 - d.alongZ() * 2,
                            d.x() + d.alongX() * 0.6, d.y() + 1.2, d.z() + d.alongZ() * 0.6, 10);
                }
            }
            at(views, "town-hall-roots", map, TownPlan.Kind.TOWN_HALL, -26, 84, 40, -2, 122, 8);
            at(views, "life-throne", map, TownPlan.Kind.TOWN_HALL, cx, 30, 10, cx, 92, 12);
            List<double[]> eyes = map.eyes;
            double[] in = b.at(cx + 42, 118);
            double[] mid = b.at(cx - 6, 150);
            double y = eyes.stream().mapToDouble(e -> e[1]).min().orElse(b.y()) + 0.4;
            look(views, "inside-behind", in[0], y, in[1], mid[0], y + 1.5, mid[1], 10);
        }
        at(views, "life-hoist", map, TownPlan.Kind.HOIST_HOUSE, 18, -18, 9, 15, 9, 4);
        at(views, "life-field", map, TownPlan.Kind.FIELD, 74, 20, 14, 58, 37, 9);
        at(views, "life-boat-shed", map, TownPlan.Kind.BOAT_SHED, 40, 0, 9, 14, 36, 6);
        at(views, "life-fish-racks", map, TownPlan.Kind.FISH_RACKS, 44, -10, 8, 20, 14, 5);
        at(views, "life-warehouse", map, TownPlan.Kind.WAREHOUSE, 40, -26, 8, 20, 10, 5);
        for (Lift l : map.lifts.stream().limit(1).toList()) {
            for (int k = 0; k < 6; k++) {
                // Counted from when the first car comes in.
                float t = (float) (3 + k * 3.3 + l.cycle() - l.at(0));
                lift(views, "life-lift-top-" + k, l, 4, -4.4f, 2.6f, 0.4f, 1.8f, l.topY, t);
                lift(views, "life-lift-foot-" + k, l, l.length - 4, 4.4f, 2.6f, l.length - 0.4f, -1.8f, l.footY, t);
            }
            look(views, "life-lift-ride", l.x(2.5, 1.6), l.topY + 2.2, l.z(2.5, 1.6), l.x(28, 0), l.topY - 13, l.z(28, 0), (float) (l.pause() + 9 + l.cycle() - l.at(0)));
        }
        // The jetty from the quay, and a stretch of the path.
        double dx = map.site.mooring().x() - map.site.quay().x();
        double dz = map.site.mooring().z() - map.site.quay().z();
        double d = Math.hypot(dx, dz);
        views.add(new View("life-jetty", (float) (map.site.quay().x() - dx / d * 6), 5, (float) (map.site.quay().z() - dz / d * 6), (float) Math.toDegrees(Math.atan2(dz, dx)), -7));
        ship(views, "life-ship-far", map, dx / d, dz / d, 0, 40, 8, 420);
        ship(views, "life-ship-near", map, dx / d, dz / d, -10, 26, 7, 575);
        ship(views, "life-ship-moored", map, dx / d, dz / d, -18, 14, 7, 740);
        ship(views, "life-ship-deck", map, dx / d, dz / d, 5, 13, 7.6f, 700);
        views.add(new View("life-ship-side", (float) (map.site.mooring().x() + dx / d * 5 - dz / d * 45), 9, (float) (map.site.mooring().z() + dz / d * 5 + dx / d * 45),
                (float) Math.toDegrees(Math.atan2(-dx, dz)), -4, Kind.FREE, 740));
        at(views, "life-market", map, TownPlan.Kind.MARKET, 100, -30, 22, 44, 25, 5);
        at(views, "life-market-inside", map, TownPlan.Kind.MARKET, 84, 32, 12, 30, 24, 4);
        at(views, "life-market-counter", map, TownPlan.Kind.MARKET, 30, -4, 9, 45, 17, 5);
        at(views, "life-well", map, TownPlan.Kind.WELL, 33, -5, 9, 14, 12, 4);
        at(views, "life-mill", map, TownPlan.Kind.MILL, 46, -26, 14, 36, 24, 5);
        at(views, "life-threshing", map, TownPlan.Kind.MILL, 30, -8, 9, 17, 22, 4);
        at(views, "life-lodge", map, TownPlan.Kind.LODGE, 47, -9, 9, 28, 7, 3);
        at(views, "life-building-site", map, TownPlan.Kind.BUILDING_SITE, 66, -30, 20, 24, 20, 9);
        at(views, "life-quarry", map, TownPlan.Kind.QUARRY, 60, -26, 20, 28, 18, 6);
        at(views, "life-reaping", map, TownPlan.Kind.FIELD, 74, -8, 12, 58, 24, 3);
        at(views, "life-strong-store", map, TownPlan.Kind.WAREHOUSE, 24, 8, 9, 25, 44, 3);
        at(views, "life-packing", map, TownPlan.Kind.TOWN_HALL, 72, 34, 8, 92, 60, 4);
        at(views, "life-yard", map, TownPlan.Kind.YARD, 70, 34, 10, 46, 8, 4);
        at(views, "life-larder", map, TownPlan.Kind.INN, 44, -22, 8, 32, 2, 4);
        ship(views, "life-dockers", map, dx / d, dz / d, -13, 3, 5.5f, 760);
        at(views, "life-farm", map, TownPlan.Kind.FARM, 60, -26, 7, 34, -4, 1);
        IslandShape shape = new IslandShape(AbyssGame.SEED);
        map.all(TownPlan.Kind.FIELD).stream().max(java.util.Comparator.comparingInt(TownMap.Building::y)).ifPresent(f -> {
            double[] to = f.at(f.front() / 2.0, f.deep() + 40);
            double[] from = f.at(f.front() / 2.0 + 40, f.deep() + 40);
            for (double off : new double[]{26, 12}) {
                double[] near = f.at(f.front() / 2.0 + off, f.deep() + 40 + off * 0.2);
                look(views, off > 20 ? "eyes-goats" : "eyes-goats-near", near[0], shape.height((float) near[0], (float) near[1]) + 2.2, near[1], to[0], shape.height((float) to[0], (float) to[1]) + 0.8, to[1], 10);
            }
            look(views, "life-goats", from[0], shape.height((float) from[0], (float) from[1]) + 4.5, from[1], to[0], shape.height((float) to[0], (float) to[1]) + 1.5, to[1], 10);
        });
        ship(views, "life-gulls", map, dx / d, dz / d, -20, 3.5, 5, 60);
        ship(views, "life-unload", map, dx / d, dz / d, -9, 5, 5.5f, 655);
        for (Lift l : map.lifts.stream().limit(1).toList()) {
            look(views, "life-rim", l.x(-18, 6), l.topY + 9, l.z(-18, 6), l.x(90, -10), l.topY + 12, l.z(90, -10), 10);
        }
    }

    /** Both stations of the long rope, a few times while a crate stands there, from the corner next to it; and those who work far apart. */
    private static void ropeStations(List<View> views, TownMap map) {
        for (TownMap.Building b : map.rope == null ? List.<TownMap.Building>of() : map.all(TownPlan.Kind.ROPE_STATION)) {
            double[] end = map.rope.end(b.inPort());
            double[] middle = b.at(b.front() / 2.0, b.deep() / 2.0);
            double ox = (end[0] - middle[0]) / 3.5;
            double oz = (end[2] - middle[1]) / 3.5;
            for (int k = 0; k < 4; k++) {
                look(views, "life-rope-" + (b.inPort() ? "port-" : "town-") + k, end[0] + ox * 4.6 - oz * 5, b.y() + 2.6, end[2] + oz * 4.6 + ox * 5,
                        end[0] - ox, b.y() + 1.2, end[2] - oz, (float) map.rope.every() + 2 + k * 4);
            }
        }
        with(views, "carter", 4, 2.2f, 3.6f, 600);
        with(views, "log-carter", 3, 2.6f, 4, 300);
        with(views, "carter-2", 3, 2.4f, 3.4f, 60);
        with(views, "lumberjack", -2.4f, 2, 2.6f, 12);
        with(views, "lumberjack-2", -2.4f, 2, 2.6f, 40);
        with(views, "sawyer", 1.5f, 1.6f, 5, 4);
        with(views, "old-delver", -3, 2, 2.4f, 300);
        with(views, "guest", 2.2f, 2, 1.8f, 10);
        with(views, "guest-3", 2.6f, 1.8f, 1.6f, 10);
        with(views, "boatman", 0.6f, 1.6f, 2.2f, 4);
        with(views, "bearer-2", 5, 1.5f, 3.4f, 900);
        with(views, "hunter", 2.6f, 1.2f, 2.2f, 22);
        with(views, "hunter-2", 2.6f, 1.2f, 2.2f, 200);
        with(views, "fisher-2", 1.6f, 1.2f, 2.2f, 10);
        with(views, "reaper", 2, 1.2f, 2, 20);
        with(views, "sower", 2, 1.2f, 2, 20);
        with(views, "water-carrier", 2.4f, 1.2f, 1.8f, 100);
        with(views, "sheaf-carrier", 2.4f, 1.2f, 1.8f, 40);
        with(views, "goatherd", 1.2f, 1.6f, 2.4f, 5);
        with(views, "well-keeper", 1.1f, 1.6f, -2.3f, 23);
        with(views, "well-keeper-2", -1.6f, 1.9f, 2.4f, 40);
        with(views, "butcher", 1.8f, 1.8f, 2, 5);
        with(views, "net-fisher", -1.2f, 2, 2.6f, 5);
        with(views, "boat-builder-2", -1.4f, 1.6f, 2.2f, 5);
        with(views, "tanner", -0.8f, 1.7f, 2.4f, 5);
        with(views, "smith's-boy", 0.6f, 1.8f, 2.6f, 5);
        with(views, "quarryman", -1, 1.8f, 2.6f, 5);
        with(views, "carpenter-2", -1, 1.4f, 2.2f, 5);
        with(views, "cook-3", -0.6f, 1.7f, -1.5f, 5);
        with(views, "stone-porter", 2.4f, 1.2f, 1.8f, 60);
        with(views, "mourner-2", 1.2f, 1.2f, 2.0f, 20);
        // For the night: @1 for those asleep, @19.6 for the lamplighters.
        with(views, "smith", 1.4f, 1.7f, 0.9f, 20);
        with(views, "delver-2", 1.2f, 1.8f, 1.2f, 20);
        with(views, "guest-3", 1.3f, 1.6f, 1.1f, 20);
        with(views, "lamplighter", -1.6f, 1.9f, 3f, 20);
        with(views, "lamplighter-5", -1.6f, 1.9f, 3f, 20);
        for (int k : new int[]{4, 6, 8, 12}) {
            with(views, "guard-" + k, 2.8f, 1.5f, 1.6f, 20);
        }
        with(views, "porter-2", 2.8f, 1.5f, 1.6f, 20);
        with(views, "capstan-hand-2", 2.6f, 1.9f, 1.6f, 20);
        with(views, "townsperson-4", 2.2f, 1.6f, 1.4f, 20);
        for (int k = 1; k <= 6; k++) {
            with(views, "young-delver-" + k, 3.2f, 2.2f, 2.4f, 100 * k);
        }
    }

    private static void with(List<View> views, String who, float ahead, float up, float right, float time) {
        views.add(new View("life-with-" + who, ahead, up, right, 0, 0, Kind.WITH, time));
    }

    /** Towards the jetty's head from {@code along} blocks beyond it, some blocks aside. */
    private static void ship(List<View> views, String name, TownMap map, double dx, double dz, double along, double side, float up, float time) {
        double x = map.site.mooring().x();
        double z = map.site.mooring().z();
        look(views, name, x + dx * along - dz * side, up, z + dz * along + dx * side, x + dx * 6, 5, z + dz * 6, time);
    }

    /** The delvers' house: from the street, in at the door, what is on either side, the notices, the ledger, and the relic behind it. */
    private static void headquarters(List<View> views) {
        TownMap map = TownMap.of(AbyssGame.SEED);
        TownPlan.Kind hq = TownPlan.Kind.HEADQUARTERS;
        at(views, "hq-street", map, hq, 20, -62, 12, 58, 20, 18);
        at(views, "hq-side", map, hq, 190, -30, 60, 56, 50, 16);
        at(views, "hq-behind", map, hq, 150, 170, 70, 56, 60, 16);
        at(views, "hq-door", map, hq, 55, 1, 7, 55, 60, 9);
        at(views, "hq-hearth", map, hq, 66, 58, 8, 14, 34, 4);
        at(views, "hq-table", map, hq, 48, 60, 8, 92, 26, 4);
        at(views, "hq-bunks", map, hq, 66, 24, 8, 102, 56, 5);
        at(views, "hq-back", map, hq, 70, 20, 8, 22, 70, 8);
        at(views, "hq-front", map, hq, 56, 62, 8, 55, 8, 12);
        at(views, "hq-notices", map, hq, 26, 27, 7, 28, 10, 9);
        at(views, "hq-ledger", map, hq, 55, 22, 8, 55.5, 44, 5);
        at(views, "hq-arch", map, hq, 55.5, 56, 7.5, 55.5, 86, 9);
        at(views, "hq-relic", map, hq, 63, 74, 8, 54, 87, 7);
        at(views, "hq-woken", map, hq, 55.5, 82, 10, 55.5, 50, 7);
        at(views, "hq-roof", map, hq, 55, 30, 7, 55, 60, 40);
    }

    /** From one spot in a building to another: quarter blocks along its front, back from it, and up. */
    private static void at(List<View> views, String name, TownMap map, TownPlan.Kind kind, double u, double v, double up, double tu, double tv, double tup) {
        for (TownMap.Building b : map.all(kind).stream().limit(1).toList()) {
            double[] from = b.at(u, v);
            double[] to = b.at(tu, tv);
            look(views, name, from[0], b.y() + up / 4, from[1], to[0], b.y() + tup / 4, to[1], 10);
        }
    }

    private static void lift(List<View> views, String name, Lift l, float s, float side, float up, float toS, float toSide, float floor, float time) {
        look(views, name, l.x(s, side), floor + up, l.z(s, side), l.x(toS, toSide), floor + 0.8, l.z(toS, toSide), time);
    }

    private static void look(List<View> views, String name, double x, double y, double z, double tx, double ty, double tz, float time) {
        views.add(new View(name, (float) x, (float) y - 1.6f, (float) z, (float) Math.toDegrees(Math.atan2(tz - z, tx - x)),
                (float) Math.toDegrees(Math.atan2(ty - y, Math.hypot(tx - x, tz - z))), Kind.FREE, time));
    }

    /** Each ropeway down from the lip: its upper station from the pit, the way up to it, and its lower station. */
    private static void lifts(List<View> views) {
        for (Lift l : Town.lifts(AbyssGame.SEED)) {
            from(views, "lift-" + l.number + "-top", l, 17, 13, 6, l.topY, 0);
            from(views, "lift-" + l.number + "-path", l, -24, 7, 5, l.topY, 0);
            from(views, "lift-" + l.number + "-foot", l, l.length - 17, 14, 7, l.footY, l.length);
            from(views, "lift-" + l.number + "-down", l, -1, 0, 1.4f, l.topY, 60);
        }
    }

    /** A view from a place by a lift's line, {@code up} over a floor, to the middle of the line somewhere along it. */
    private static void from(List<View> views, String name, Lift l, float along, float side, float up, float floor, float to) {
        double x = l.x(along, side);
        double z = l.z(along, side);
        double dx = l.x(to, 0) - x;
        double dz = l.z(to, 0) - z;
        double y = floor + up;
        double at = to == 60 ? l.rope(60) - Lift.HANG : floor + 2.5;
        views.add(new View(name, (float) x, (float) y, (float) z, (float) Math.toDegrees(Math.atan2(dz, dx)),
                (float) Math.toDegrees(Math.atan2(at - y - 1.6, Math.hypot(dx, dz)))));
    }

    /** The path between the town and the port, walked: climbing, at a hairpin, a bridge and a tunnel; and the ropeway beside a tower. */
    private static void ways(List<View> views) {
        List<float[]> way = Town.way(AbyssGame.SEED);
        for (int k = 1; k <= 4; k++) {
            along(views, "path-" + k, way, way.size() * k / 5);
        }
        for (int kind = 1; kind <= 2; kind++) {
            // The longest stretch of its kind, from a few steps before it.
            int best = -1;
            int most = 0;
            for (int i = 0; i < way.size(); i++) {
                int from = i;
                while (i < way.size() && way.get(i)[3] == kind) {
                    i++;
                }
                if (i - from > most) {
                    most = i - from;
                    best = from;
                }
            }
            if (best >= 0) {
                along(views, kind == 1 ? "path-bridge" : "path-tunnel", way, Math.max(0, best - 9));
            }
        }
        List<int[]> towers = Town.towers(AbyssGame.SEED);
        for (int k = 1; k < towers.size(); k += Math.max(1, towers.size() / 4)) {
            int[] at = towers.get(k);
            int[] to = towers.get(k - 1);
            double away = Math.hypot(to[0] - at[0], to[2] - at[2]);
            float dx = (float) ((to[0] - at[0]) / away);
            float dz = (float) ((to[2] - at[2]) / away);
            // Beside the line, at the height of the rope, looking along it past the tower.
            views.add(new View("ropeway-" + k, at[0] - dx * 34 - dz * 16, at[1] + at[3] - 4, at[2] - dz * 34 + dx * 16,
                    (float) Math.toDegrees(Math.atan2(dz, dx)) - 18, -8));
        }
    }

    private static void along(List<View> views, String name, List<float[]> way, int i) {
        float[] at = way.get(i);
        float[] to = way.get(Math.min(way.size() - 1, i + 14));
        views.add(new View(name, at[0], at[1] + 0.6f, at[2], (float) Math.toDegrees(Math.atan2(to[2] - at[2], to[0] - at[0])),
                (float) Math.toDegrees(Math.atan2(to[1] - at[1], 14)) - 6));
    }

    /** Stands just inside a building's door. */
    private static void inside(List<View> views, String name, TownPlan.Kind kind) {
        for (int[] p : Town.places(AbyssGame.SEED, kind).stream().limit(1).toList()) {
            float back = kind == TownPlan.Kind.TOWN_HALL ? 21 : 2.6f;
            views.add(new View(name, p[0] + p[3] * back, p[1], p[2] + p[4] * back,
                    (float) Math.toDegrees(Math.atan2(-p[4], -p[3])), -6));
        }
    }

    /** Frames in a row the scene must be fully loaded before it counts as finished. */
    private static final int STABLE_FRAMES = 10;
    private static final float MIN_SECONDS = 1.5f;
    private static final float TIMEOUT_SECONDS = 300f;
    /** A channel that moved more than this counts the pixel as changed. */
    private static final int PIXEL_TOLERANCE = 24;
    /** More changed pixels than this fraction fails the comparison. */
    private static final double MAX_CHANGED_FRACTION = 0.02;

    private final List<View> views;
    private final Path outDir;
    private final Path baselineDir;
    private final List<String> report = new ArrayList<>();

    private int index;
    /** The current view's player feet (for EYE and THIRD views), found once per view. */
    private float[] feet;
    private int feetIndex = -1;
    /** How far a view that has to be played has come: gone to, played. */
    private int met;
    private ProceduralGenerator generator;
    private Life life;
    private Finds finds;
    private final Map<Long, VoxelData> chunks = new HashMap<>();
    private float elapsed;
    private int stableFrames;
    private boolean failed;

    ViewCapture(List<View> views, Path outDir, Path baselineDir) {
        this.views = new ArrayList<>(views);
        this.outDir = outDir;
        this.baselineDir = baselineDir;
    }

    /** The exit code once finished: 0, or 1 if a view timed out or differed from its baseline. */
    int exitCode() {
        return failed ? 1 : 0;
    }

    /** The generator to find the ground with, for views that stand on it. */
    void useGenerator(ProceduralGenerator generator) {
        this.generator = generator;
    }

    /** Where the model of a {@link Kind#MODEL} view stands, and its yaw; null for other views. */
    float[] model() {
        View view = views.get(index);
        if (view.kind() != Kind.MODEL || feet == null || feetIndex != index) {
            return null;
        }
        return new float[] {feet[0], feet[1], feet[2], view.yaw() + 180f};
    }

    /** What has to be in the hands, or null. */
    String scene() {
        return views.get(index).kind() == Kind.HANDS ? views.get(index).place() : null;
    }

    /** Whether the current view is from behind the player, as in third person. */
    boolean behind() {
        return views.get(index).kind() == Kind.BEHIND;
    }

    /** Where the current view's player stands, or null when it has none. */
    float[] stands() {
        return views.get(index).kind() == Kind.FREE || feetIndex != index ? null : feet;
    }

    /** What lies about to be looked at in {@link Kind#FIND} views. */
    void useFinds(Finds finds) {
        this.finds = finds;
    }

    /** A view of a find, from where one stands free and can see it. */
    private View found(View view) {
        Finds.Find f = finds.nearest(view.x(), view.y(), view.z(), 7, i -> i.kind().artifact());
        if (f == null) {
            System.out.printf("[capture] %s: nothing lies there%n", view.name());
            return new View(view.name(), view.x(), view.y(), view.z(), 0, 0);
        }
        System.out.printf(Locale.ROOT, "[capture] %s: %s at %.0f %.0f %.0f%n", view.name(), f.kind(), f.x(), f.y(), f.z());
        List<View> out = new ArrayList<>();
        for (double away = 2.6; away > 1; away -= 0.8) {
            for (int k = 0; k < 16; k++) {
                double a = k * Math.PI / 8;
                boolean free = true;
                for (double t = 0.15; t <= 1.15 && free; t += 0.05) {
                    for (int side = -1; side <= 1; side++) {
                        double w = side * (0.25 + 0.3 * t);
                        free &= !solid((int) Math.floor(f.x() + Math.cos(a) * away * t - Math.sin(a) * w), (int) Math.floor(f.y() + 0.3 + 0.95 * t),
                                (int) Math.floor(f.z() + Math.sin(a) * away * t + Math.cos(a) * w));
                    }
                }
                if (free) {
                    look(out, view.name(), f.x() + Math.cos(a) * away, f.y() + 1.25, f.z() + Math.sin(a) * away, f.x(), f.y() + 0.35, f.z(), view.time());
                    return out.getFirst();
                }
            }
        }
        look(out, view.name(), f.x() + 0.6, f.y() + 1.6, f.z(), f.x(), f.y() + 0.3, f.z(), view.time());
        return out.getFirst();
    }

    /** The {@link Kind#MEET} view that is still to be gone to, or still to be played, or null; {@link #put} says it is. */
    View meets() {
        return views.get(index).kind() == Kind.MEET && met < 2 ? views.get(index) : null;
    }

    boolean gone() {
        return met == 1;
    }

    void put(View view) {
        views.set(index, view);
        met++;
        elapsed = 0;
        stableFrames = 0;
    }

    /** Whether what is drawn over the scene belongs in the picture. */
    /** Whether somebody holds a lantern where it is taken from: to see what shines back. */
    boolean lantern() {
        String name = views.get(index).name();
        // Whoever stands before a hut or a puddle in a dark cave has their lamp with them, and so does who has gone down to the bottom of a pool.
        boolean dark = (name.startsWith("hut-") || name.startsWith("puddle-")) && !name.contains("inside") && !name.endsWith("-mouth");
        return name.startsWith("eyes-") || name.equals("puddle-inside-floor") || name.startsWith("sea-near-") || dark;
    }

    boolean words() {
        return views.get(index).kind() == Kind.MEET;
    }

    /** The feet of the figure to draw in the current view, or null when there is none. */
    float[] figure() {
        return views.get(index).kind() == Kind.THIRD ? feet : null;
    }

    View view() {
        return views.get(index);
    }

    /** What time it is for the people in the current view. */
    float time() {
        return views.get(index).time();
    }

    /** Those to look at in {@link Kind#WITH} views. */
    void useLife(Life life) {
        this.life = life;
    }

    /** The current view, once the people are there to be looked at, as one from a fixed place. */
    private View met(View view) {
        String who = view.place().substring("life-with-".length());
        int which = 0;
        if (Character.isDigit(who.charAt(who.length() - 1))) {
            which = who.charAt(who.length() - 1) - '1';
            who = who.substring(0, who.length() - 2);
        }
        double[] at = life.whereIs(who.replace('-', ' '), which, life.days(view.time(), view.time()));
        if (at == null) {
            System.out.printf("[capture] %s: nobody like that%n", view.name());
            return new View(view.name(), 0, 200, 0, 0, 0);
        }
        double cos = Math.cos(at[3]);
        double sin = Math.sin(at[3]);
        List<View> out = new ArrayList<>();
        look(out, view.name(), at[0] + cos * view.x() - sin * view.z(), at[1] + view.y(), at[2] + sin * view.x() + cos * view.z(), at[0], at[1] + 0.9, at[2], view.time());
        return out.getFirst();
    }

    /** Puts the player at the current view; call every frame before streaming. */
    void placePlayer(Player player) {
        if (views.get(index).kind() == Kind.WITH && life != null && life.ready()) {
            views.set(index, met(views.get(index)));
        }
        if (views.get(index).kind() == Kind.FIND) {
            views.set(index, found(views.get(index)));
        }
        if (views.get(index).kind() == Kind.PLACE) {
            views.set(index, new PlaceViews(generator, this::solid).find(views.get(index)));
        }
        View view = views.get(index);
        player.flying = true;
        player.noclip = true;
        if (view.kind() == Kind.FREE || view.kind() == Kind.MEET) {
            player.teleport(view.x(), view.y(), view.z());
        } else if (view.kind() == Kind.WITH) {
            player.teleport(0, 200, 0); // until they are there
        } else {
            if (feetIndex != index) {
                feet = ground(view);
                feetIndex = index;
            }
            if (view.kind() == Kind.EYE || view.kind() == Kind.HANDS || view.kind() == Kind.BEHIND) {
                player.teleport(feet[0], feet[1], feet[2]);
            } else {
                double yaw = Math.toRadians(view.yaw());
                player.teleport(feet[0] - Math.cos(yaw) * THIRD_BACK,
                        feet[1] + THIRD_UP - Player.EYE_HEIGHT,
                        feet[2] - Math.sin(yaw) * THIRD_BACK);
            }
        }
        player.prevX = player.x;
        player.prevY = player.y;
        player.prevZ = player.z;
        player.vx = 0;
        player.vy = 0;
        player.vz = 0;
        player.yaw = view.yaw();
        player.pitch = view.pitch();
    }

    /**
     * Where a player stands under the view's point: on the first solid block with two blocks
     * of open space over it, looking down from the view's y (or up, if that is inside rock).
     */
    private float[] ground(View view) {
        int x = (int) Math.floor(view.x());
        int z = (int) Math.floor(view.z());
        int y = (int) Math.floor(view.y());
        if (solid(x, y, z)) {
            for (int k = 0; k < GROUND_SEARCH && solid(x, y, z); k++) {
                y++;
            }
            return new float[] {x + 0.5f, y, z + 0.5f};
        }
        for (int k = 0; k < GROUND_SEARCH; k++, y--) {
            if (solid(x, y - 1, z)) {
                return new float[] {x + 0.5f, y, z + 0.5f};
            }
        }
        System.out.printf("[capture] %s: no ground within %d blocks below%n", view.name(), GROUND_SEARCH);
        return new float[] {view.x(), view.y(), view.z()};
    }

    private boolean solid(int x, int y, int z) {
        int cx = Math.floorDiv(x, Chunk.SIZE);
        int cy = Math.floorDiv(y, Chunk.SIZE);
        int cz = Math.floorDiv(z, Chunk.SIZE);
        long key = ((long) cx & 0x1FFFFF) << 42 | ((long) cy & 0x1FFFFF) << 21 | ((long) cz & 0x1FFFFF);
        VoxelData data = chunks.computeIfAbsent(key, k -> generator.generateChunk(cx, cy, cz));
        VoxelType t = data.getType(Math.floorMod(x, Chunk.SIZE), Math.floorMod(y, Chunk.SIZE), Math.floorMod(z, Chunk.SIZE));
        return (t.isSolid() || t == VoxelType.FINE) && t != VoxelType.CLOUD;
    }

    /**
     * Whether the view has finished loading and should be drawn and saved now. Call every frame.
     *
     * @param loaded true when nothing is left to generate, mesh or upload
     */
    boolean shouldCapture(float dt, boolean loaded) {
        elapsed += dt;
        stableFrames = loaded ? stableFrames + 1 : 0;
        if (elapsed >= MIN_SECONDS && stableFrames >= STABLE_FRAMES) {
            return true;
        }
        if (elapsed >= TIMEOUT_SECONDS) {
            System.out.printf("[capture] %s: terrain still loading after %.0f s, capturing anyway%n",
                    views.get(index).name(), elapsed);
            failed = true;
            return true;
        }
        return false;
    }

    /**
     * Saves the frame read back from the scene and moves to the next view.
     *
     * @return true when every view is done
     */
    boolean save(Pixmap frame, RenderStats stats) {
        View view = views.get(index);
        FileHandle file = Gdx.files.absolute(outDir.resolve(view.name() + ".png").toString());
        PixmapIO.writePNG(file, frame, -1, false);
        String line = String.format(Locale.ROOT,
                "%-20s %6.1f s   near %4d chunks %6.1f MB %,9d quads   distant %4d chunks %5.1f MB %,9d quads",
                view.name(), elapsed, stats.drawnChunks(), stats.gpuBytes() / 1048576.0, stats.drawnQuads(),
                stats.lodDrawnChunks(), stats.lodGpuBytes() / 1048576.0, stats.lodDrawnQuads());
        if (baselineDir != null) {
            line += "   " + compare(view, frame);
        }
        System.out.println("[capture] " + line);
        report.add(line);
        index++;
        met = 0;
        chunks.clear();
        elapsed = 0;
        stableFrames = 0;
        boolean done = index >= views.size();
        if (done) {
            writeReport();
        }
        return done;
    }

    private String compare(View view, Pixmap frame) {
        Path path = baselineDir.resolve(view.name() + ".png");
        if (!Files.exists(path)) {
            failed = true;
            return "NO BASELINE";
        }
        Pixmap base = new Pixmap(Gdx.files.absolute(path.toString()));
        try {
            if (base.getWidth() != frame.getWidth() || base.getHeight() != frame.getHeight()) {
                failed = true;
                return String.format(Locale.ROOT, "SIZE DIFFERS (baseline %dx%d)", base.getWidth(), base.getHeight());
            }
            double changed = changedFraction(base, frame);
            boolean ok = changed <= MAX_CHANGED_FRACTION;
            failed |= !ok;
            return String.format(Locale.ROOT, "%s %.2f%% of pixels changed", ok ? "ok" : "CHANGED", changed * 100);
        } finally {
            base.dispose();
        }
    }

    private static double changedFraction(Pixmap a, Pixmap b) {
        int changed = 0;
        int width = a.getWidth();
        int height = a.getHeight();
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int pa = a.getPixel(x, y);
                int pb = b.getPixel(x, y);
                for (int shift = 8; shift <= 24; shift += 8) {
                    if (Math.abs(((pa >>> shift) & 0xFF) - ((pb >>> shift) & 0xFF)) > PIXEL_TOLERANCE) {
                        changed++;
                        break;
                    }
                }
            }
        }
        return changed / (double) (width * height);
    }

    private void writeReport() {
        Path file = outDir.resolve("report.txt");
        try (PrintWriter out = new PrintWriter(Files.newBufferedWriter(file))) {
            for (String line : report) {
                out.println(line);
            }
        } catch (IOException e) {
            System.out.println("[capture] could not write " + file + ": " + e.getMessage());
        }
        System.out.println("[capture] " + (failed ? "FAILED" : "done") + ": " + views.size()
                + " views in " + outDir.toAbsolutePath());
    }

    /** Reads the currently bound framebuffer into a top-down RGBA pixmap. */
    static Pixmap readFrame(int width, int height) {
        Pixmap pixmap = new Pixmap(width, height, Pixmap.Format.RGBA8888);
        ByteBuffer pixels = pixmap.getPixels();
        Gdx.gl.glPixelStorei(com.badlogic.gdx.graphics.GL20.GL_PACK_ALIGNMENT, 1);
        Gdx.gl.glReadPixels(0, 0, width, height, com.badlogic.gdx.graphics.GL20.GL_RGBA,
                com.badlogic.gdx.graphics.GL20.GL_UNSIGNED_BYTE, pixels);
        // OpenGL rows start at the bottom; flip, and force alpha opaque.
        int rowBytes = width * 4;
        byte[] row = new byte[rowBytes];
        byte[] other = new byte[rowBytes];
        for (int y = 0; y < height / 2; y++) {
            int top = y * rowBytes;
            int bottom = (height - 1 - y) * rowBytes;
            pixels.position(top);
            pixels.get(row);
            pixels.position(bottom);
            pixels.get(other);
            pixels.position(top);
            pixels.put(other);
            pixels.position(bottom);
            pixels.put(row);
        }
        for (int i = 3; i < width * height * 4; i += 4) {
            pixels.put(i, (byte) 0xFF);
        }
        pixels.position(0);
        return pixmap;
    }
}
