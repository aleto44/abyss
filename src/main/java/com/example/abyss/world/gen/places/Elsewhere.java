package com.example.abyss.world.gen.places;

import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.gen.places.Hollow.Shape;
import com.example.abyss.world.gen.places.Place.Works;
import com.example.abyss.world.gen.places.Spot.Lie;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * What is bigger inside than out, because its inside is somewhere else: the old hut, whose doors all lead into one room, and the deep puddles, each with a lake
 * under it. The insides are as real as all else, only so far out in the rock that nobody comes there on foot: a room and some caves full of water with nothing
 * round them but stone. So whatever is built, dropped, burnt or dug in there works as it does anywhere.
 * <p>
 * This says where the insides are and which spots get a way in; {@link Places} builds both like everything else that people left.
 */
public final class Elsewhere {

    /** The layer whose depth the insides are at: neither hot nor cold, and rock for hundreds of blocks round. */
    static final Layer DEPTH = Layer.FOREST_DEPTHS;
    /** Further out than this there is nothing but the insides, in blocks along x. */
    private static final int OUT = 11000;
    private static final double ROOM_X = 12016;
    /** Under the lowest of the sea bed out there, which is at about -1360. */
    private static final double ROOM_Y = -1424;
    private static final double ROOM_Z = 16;
    /** Which way the room's doorway looks, in radians: a little off the square, like the hut. */
    private static final double ROOM_FACING = 0.09;
    /** From one inside to the next, along z, and how far off the walls of one are at most. */
    private static final double NEXT = 512;
    private static final double WALLS = 30;

    /** How many doors a layer has, and how many puddles a world. */
    static final int DOORS = 2;
    static final int PUDDLES = 4;
    /** How many spots are tried at most, and how far from the middle those are that come first, in blocks. */
    private static final int TRIES = 20;
    private static final double NEAR = 1500;

    private static final Story OLD = new Story(Story.Maker.TOWN, Story.Ending.LEFT, 0.5, 0.1);
    static final Sort HUT = new Sort("old hut", 24, 14, 12, 8, OldHut::outside, new Hollow.Want(5.6, 5.6, 4.6, Shape.ALCOVE, Shape.CAVERN, Shape.SINK)).within(Sort.REACH);
    static final Sort ROOM = new Sort("old hut's room", 14, 10, 6, 1, OldHut::room).within(Sort.REACH);
    static final Sort PUDDLE = new Sort("deep puddle", 20, 10, 12, 1, Puddle::outside, new Hollow.Want(4.4, 4.4, 3.4, Shape.ALCOVE, Shape.CAVERN, Shape.CLEFT, Shape.SINK)).within(Sort.REACH);
    static final Sort POOL = new Sort("deep pool", 30, 6, 40, 1, Puddle::pool).within(Sort.REACH);
    /** The layers that may have a puddle: with ground that holds water and room for one more thing in it, and neither too hot for it nor under the sea. */
    private static final Layer[] WET = {Layer.THE_EDGE, Layer.FOREST_DEPTHS, Layer.HANGING_GARDENS, Layer.CLOUD_FLOOR, Layer.UPSIDE_DOWN_FOREST};

    private Elsewhere() {
    }

    /** Whether something is out there with the insides, and not in the world one walks through. */
    public static boolean in(double x) {
        return x > OUT;
    }

    /** Which of the insides somebody out there is in: a pool's number, or {@link #IN_ROOM}. */
    public static int which(double z) {
        return Math.clamp(Math.round((z - ROOM_Z) / NEXT), 0, PUDDLES) - 1;
    }

    /** The {@link #which} of the room. */
    public static final int IN_ROOM = -1;

    /** Which of the insides a way in leads to. */
    public static int behind(Place.Moving gate) {
        return gate.what() == Works.HIDE ? IN_ROOM : (int) gate.size();
    }

    /** The chunks one of the insides is in: from the first of x, y and z to the last. */
    public static int[] chunks(int which) {
        double half = which == IN_ROOM ? 7 : WALLS;
        double z = ROOM_Z + (which + 1) * NEXT;
        return new int[]{chunk(ROOM_X - half), chunk(ROOM_Y - (which == IN_ROOM ? 3 : 42)), chunk(z - half), chunk(ROOM_X + half), chunk(ROOM_Y + 8), chunk(z + half)};
    }

    private static int chunk(double at) {
        return Math.floorDiv((int) Math.floor(at), VoxelData.SIZE);
    }

    /** The huts of a layer, or none, built if they aren't yet. */
    public static List<Place> huts(long seed, Layer layer, ProceduralGenerator generator) {
        return Places.of(seed).elsewhere(layer, HUT, generator);
    }

    /** The deep puddles of a layer: one, or none. */
    public static List<Place> puddles(long seed, Layer layer, ProceduralGenerator generator) {
        return Places.of(seed).elsewhere(layer, PUDDLE, generator);
    }

    /** The one room behind every hut's door. */
    public static Place room(long seed, ProceduralGenerator generator) {
        return Places.of(seed).elsewhere(DEPTH, ROOM, generator).getFirst();
    }

    /** What is under the puddle of a number. */
    public static Place pool(long seed, int number, ProceduralGenerator generator) {
        return Places.of(seed).elsewhere(DEPTH, POOL, generator).get(number);
    }

    /** What one goes through there to be somewhere else, or null if a place is all where it is. */
    public static Place.Moving gate(Place place) {
        Place.Moving first = place.moving.isEmpty() ? null : place.moving.getFirst();
        return first != null && (first.what() == Works.HIDE || first.what() == Works.DEEP) ? first : null;
    }

    /** Where the chest of the hut's room stands, x, y and z in the middle of its foot, and which way it looks; null for any other place. */
    public static double[] chest(Place room) {
        if (!in(room.x) || which(room.z) != IN_ROOM) {
            return null;
        }
        Place.Moving g = gate(room);
        double c = Math.cos(g.facing());
        double s = Math.sin(g.facing());
        return new double[]{g.x() + OldHut.CHEST_X * s - OldHut.CHEST_IN * c, g.y(), g.z() - OldHut.CHEST_X * c - OldHut.CHEST_IN * s, g.facing()};
    }

    /** Where that leads in from outside: the room, or the pool; null for a place that is one of those, or neither. */
    public static Place inside(long seed, Place place, ProceduralGenerator generator) {
        Place.Moving gate = in(place.x) ? null : gate(place);
        return gate == null ? null : gate.what() == Works.HIDE ? room(seed, generator) : pool(seed, (int) gate.size(), generator);
    }

    /** A sort of way in that a layer gets: so many of it, on the first of these spots that take it. */
    record Want(Sort sort, Story story, int many, List<Spot> spots) {
    }

    /** What a layer gets, with the spots it could have it on, in the order in which they are tried. */
    static List<Want> wants(long seed, Layer layer, List<Spot> spots) {
        List<Want> out = new ArrayList<>();
        if (layer.ordinal() < Layer.THE_EDGE.ordinal() || layer.ordinal() >= Layer.THE_SOURCE.ordinal()) {
            return out;
        }
        out.add(new Want(HUT, OLD, DOORS, shuffled(seed, spots, 0x4075L).stream().filter(s -> dry(s.lie())).toList()));
        int number = number(seed, layer);
        if (number >= 0) {
            out.add(new Want(PUDDLE, OLD, 1, shuffled(seed, spots, 0x9DD1EL).stream().filter(s -> dry(s.lie())).map(s -> s.on(number)).toList()));
        }
        return out;
    }

    /** Which of the world's puddles a layer has, or -1. */
    private static int number(long seed, Layer layer) {
        return wet(seed).indexOf(layer);
    }

    /** The layers that have one, in the order of their numbers. */
    private static List<Layer> wet(long seed) {
        List<Layer> wet = new ArrayList<>(List.of(WET));
        wet.sort(Comparator.comparingLong(l -> Dice.of(seed, 0x9DD1E2L, l.ordinal(), 0)));
        return wet.subList(0, PUDDLES);
    }

    /** How many of its spots are looked at. */
    static int tries(Want w) {
        // In the Drain most of the wall has the stream before it.
        return w.many == 1 ? 2 * TRIES : w.spots.stream().anyMatch(s -> s.lie() == Lie.WINDING) ? 3 * TRIES : TRIES;
    }

    /** In no order but for this: those near the way down come before all that are further from the middle than anybody goes without a reason. */
    private static List<Spot> shuffled(long seed, List<Spot> spots, long what) {
        return spots.stream().sorted(Comparator.comparing((Spot s) -> Math.hypot(s.x(), s.z()) > NEAR).thenComparingLong(s -> Dice.of(seed, what, s.hash(), 0))).toList();
    }

    /** Where a hut could stand: with a wall at its back or in a cave, and not under water. */
    private static boolean dry(Lie lie) {
        return switch (lie) {
            case WALL, TERRACE, CAVE, LAND, GORGE, ISLE, TUNNEL, SHELF, BOUGH, SHORE, WINDING, OBSIDIAN, BASALT, CRYSTALS -> true;
            default -> false;
        };
    }

    /** The insides that are at a layer's depth: always there, whether or not a way leads into them. */
    static List<Want> insides(long seed, Layer layer) {
        List<Want> out = new ArrayList<>();
        if (layer == DEPTH) {
            Spot room = new Spot(Lie.CAVE, layer, ROOM_X, ROOM_Y, ROOM_Z, ROOM_FACING, 8, Dice.of(seed, 0x4006L, 0, 0), null);
            out.add(new Want(ROOM, Story.KEPT, 1, List.of(room)));
            List<Layer> wet = wet(seed);
            for (int k = 0; k < wet.size(); k++) {
                // In the stone of the layer its puddle is in, and with what may lie there.
                Spot pool = new Spot(Lie.CAVE, wet.get(k), ROOM_X + 0.5, ROOM_Y + 2, ROOM_Z + (k + 1) * NEXT + 0.5, 0, WALLS, Dice.of(seed, 0x9001L, k, 0), k);
                out.add(new Want(POOL, Story.KEPT, 1, List.of(pool)));
            }
        }
        return out;
    }
}
