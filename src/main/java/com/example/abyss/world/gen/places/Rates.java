package com.example.abyss.world.gen.places;

import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.places.Spot.Lie;
import com.example.abyss.world.gen.places.Story.Ending;
import com.example.abyss.world.gen.places.Story.Maker;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static com.example.abyss.world.gen.Layer.*;

/**
 * How often people left something, what, and what came of it: every such number is here. {@code ./gradlew places} says what they
 * come to: how many there are in a layer, and how many a delver comes across on the way down.
 */
final class Rates {

    private Rates() {
    }

    /** No two in a layer are nearer each other than this, in blocks, but for those that belong together. */
    static final double APART = 110;
    /** Nor this near one of the nine shelters. */
    static final double FROM_SHELTERS = 130;

    /** Of all spots of a sort that {@link Lies} finds in a layer, how many have something; {@code far} is how far from the shaft's axis they are. */
    static double share(Layer layer, Lie lie, double far) {
        return switch (layer) {
            case THE_EDGE -> lie == Lie.CAVE ? 0.4 : 0.18;
            case FOREST_DEPTHS -> lie == Lie.CAVE ? 0.36 : 0.18;
            case HANGING_GARDENS -> 0.165;
            // Five caves, and a wall where hardly anybody would stay.
            case THE_THROAT -> lie == Lie.CAVE ? 0.45 : 0.013;
            // Wide layers: most of it near the way through.
            case CLOUD_FLOOR -> lie == Lie.SPIRE ? 0 : (lie == Lie.WALL ? 1.6 : 1) * (far < 900 ? 1 : 0.22);
            case THE_SPLINTERS -> 1;
            case UPSIDE_DOWN_FOREST -> lie == Lie.SHELF ? 0.8 : (lie == Lie.LIMB ? 2 : 1) * (far < 1200 ? 0.45 : 0.2);
            case OCEANIA -> lie == Lie.BED ? 0.5 : lie == Lie.SHELF ? 0.8 : lie == Lie.BOUGH ? 0.5 : lie == Lie.DROWNED ? 0.1 : 0.31;
            case THE_DRAIN -> 0.8;
            case THE_BOILER -> 0.1;
            default -> 0;
        };
    }

    // ------------------------------------------------------------------ who

    /** How much each of the four left in a layer, beside the others: the town's delvers near the top, only the first few ones far down. */
    static double left(Maker maker, Layer layer) {
        return switch (maker) {
            case TOWN -> by(layer, 1, 1, 0.9, 0.7, 0.5, 0.35, 0.2, 0.12, 0.08, 0, 0, 0);
            case COMPANY -> by(layer, 0, 0.35, 0.6, 0.7, 0.7, 0.8, 0.8, 0.8, 0.6, 0.12, 0, 0);
            case FIRST -> by(layer, 0, 0.12, 0.15, 0.2, 0.25, 0.3, 0.3, 0.3, 0.5, 1, 1, 1);
            case ELDER -> by(layer, 0, 0.3, 0.3, 0.35, 0.3, 0.35, 0.3, 0.3, 0.6, 0.5, 0.5, 0);
        };
    }

    private static double by(Layer layer, double... each) {
        return each[layer.ordinal()];
    }

    /** How long ago somebody left something there, from 0 to 1. */
    private static double old(Maker maker, Layer layer, Dice d) {
        return switch (maker) {
            // The fresher the nearer to the town.
            case TOWN -> d.between(0.03, 0.42) + 0.02 * layer.ordinal();
            case COMPANY -> d.between(0.5, 0.78);
            case FIRST -> d.between(0.72, 1);
            // Oldest at the top, for they went down as the core did.
            case ELDER -> Math.clamp(1.08 - 0.095 * layer.ordinal() + d.between(-0.06, 0.06), 0.05, 1.0);
        };
    }

    // ------------------------------------------------------------------ what

    private record Share(Kind kind, double share) {
    }

    /** What may stand at a sort of spot, beside the others there. */
    static double fits(Kind kind, Layer layer, Lie lie) {
        boolean cave = lie == Lie.CAVE;
        boolean tunnel = lie == Lie.TUNNEL;
        // At the foot of a wall, where a hollow goes in, and on the ground, where one goes down.
        boolean shore = lie == Lie.SHORE || lie == Lie.BEACH;
        // In a crack hardly any wall is thick enough, but its floor is.
        boolean land = lie == Lie.LAND || lie == Lie.GORGE || tunnel && layer == Layer.THE_SPLINTERS;
        boolean wall = lie == Lie.WALL || lie == Lie.TERRACE || lie == Lie.SHELF || lie == Lie.CRYSTALS || shore;
        boolean ground = land || lie == Lie.ISLE || lie == Lie.OBSIDIAN || lie == Lie.BASALT || lie == Lie.BOUGH;
        boolean dry = wall || ground;
        return switch (kind) {
            case ALONE -> lie == Lie.FACE ? 1 : dry || cave || tunnel ? 0.4 : 0;
            case HOLE -> lie == Lie.FACE ? 3 : 0;
            case GRAVES -> dry || cave ? 0.25 : tunnel ? 0.15 : 0;
            case CACHE -> dry || cave || tunnel ? 0.4 : 0;
            case CAMP -> dry ? 0.7 : cave || tunnel ? 0.6 : 0;
            case LEAN_TO -> dry ? 0.4 : tunnel ? 0.5 : 0;
            case BOAT -> lie == Lie.BEACH ? 6 : 0;
            case HUT -> wall || land || lie == Lie.ISLE ? 0.8 : 0;
            case STATION -> wall ? 0.8 : 0;
            case BASKET -> lie == Lie.LIMB ? 1 : 0;
            case CELL -> wall ? 0.7 : lie == Lie.WINDING ? 0.8 : 0;
            case WALLED -> cave ? 2 : tunnel && layer == Layer.UPSIDE_DOWN_FOREST ? 1 : wall ? 0.7 : 0;
            case CLIFF_HOUSE -> wall ? 1.4 : 0;
            case CAVE_HOUSE -> wall ? 1.3 : cave ? 1.2 : tunnel && layer == Layer.UPSIDE_DOWN_FOREST ? 0.7 : 0;
            case LOFT -> wall ? 0.8 : 0;
            case DIGGING -> wall ? 0.8 : 0;
            case NICHES -> dry ? 0.35 : 0;
            case HALL -> wall ? 0.6 : 0;
            case STONE_HUTS -> dry ? 0.7 : 0;
            case RING -> wall || lie == Lie.DROWNED ? 0.8 : cave ? 0.2 : 0;
            case SUNK_HOUSE -> wall || ground ? 0.8 : lie == Lie.DROWNED ? 1.3 : 0;
            case STAIR -> wall ? 0.5 : lie == Lie.DROWNED ? 0.7 : 0;
            case ABOUT -> lie == Lie.BED ? 1 : 0;
        };
    }

    /** What stands there and what came of it: the best guess first, then others in case the ground won't take it. */
    static List<Choice> choices(Spot spot) {
        Dice d = new Dice(Dice.of(spot.hash(), 0xC401CEL, 0, 0));
        List<Choice> out = new ArrayList<>();
        Set<Kind> had = EnumSet.noneOf(Kind.class);
        for (int k = 0; k < 3; k++) {
            List<Share> all = new ArrayList<>();
            double sum = 0;
            for (Kind kind : Kind.values()) {
                double makers = 0;
                for (Maker m : kind.makers) {
                    makers = Math.max(makers, left(m, spot.layer()));
                }
                double s = fits(kind, spot.layer(), spot.lie()) * makers;
                if (s > 0 && !had.contains(kind)) {
                    all.add(new Share(kind, s));
                    sum += s;
                }
            }
            if (all.isEmpty()) {
                break;
            }
            double at = d.unit() * sum;
            Kind chosen = all.getLast().kind;
            for (Share s : all) {
                at -= s.share;
                if (at < 0) {
                    chosen = s.kind;
                    break;
                }
            }
            had.add(chosen);
            out.add(new Choice(chosen.sort, story(chosen, spot, d.fork(k))));
        }
        return out;
    }

    /** Something that could stand at a spot. */
    record Choice(Sort sort, Story story) {
    }

    private static Story story(Kind kind, Spot spot, Dice d) {
        double sum = 0;
        for (Maker m : kind.makers) {
            sum += left(m, spot.layer());
        }
        double at = d.unit() * sum;
        Maker maker = null;
        for (Maker m : kind.makers) {
            maker = m;
            at -= left(m, spot.layer());
            if (at < 0) {
                break;
            }
        }
        double old = old(maker, spot.layer(), d);
        Ending ending = ending(kind, spot, d);
        double wreck = switch (ending) {
            case KEPT -> 0;
            case LEFT, WAITED -> d.between(0, 0.2);
            case ROBBED -> d.between(0.2, 0.5);
            case FLOODED -> d.between(0.3, 0.6);
            case CRUSHED -> d.between(0.6, 1);
        };
        return new Story(maker, ending, old, wreck);
    }

    private static Ending ending(Kind kind, Spot spot, Dice d) {
        double t = d.unit();
        return switch (kind) {
            case ALONE -> Ending.WAITED;
            case GRAVES -> t < 0.8 ? Ending.LEFT : Ending.ROBBED;
            case CACHE -> t < 0.62 ? Ending.LEFT : Ending.ROBBED;
            case RING, STAIR, ABOUT -> t < 0.5 ? Ending.LEFT : Ending.ROBBED;
            case BASKET -> t < 0.45 ? Ending.LEFT : Ending.WAITED;
            case CELL, WALLED -> t < 0.36 ? Ending.LEFT : t < 0.58 ? Ending.ROBBED : t < 0.86 ? Ending.WAITED : Ending.FLOODED;
            default -> {
                // Whatever can happen in a cave: water comes where it runs, and rock comes down anywhere.
                boolean wet = switch (spot.layer()) {
                    case THE_EDGE, FOREST_DEPTHS, CLOUD_FLOOR -> true;
                    default -> false;
                };
                yield t < 0.32 ? Ending.LEFT : t < 0.56 ? Ending.ROBBED : t < 0.8 ? Ending.WAITED : wet && t < 0.9 ? Ending.FLOODED : Ending.CRUSHED;
            }
        };
    }
}
