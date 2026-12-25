package com.example.abyss.mob;

import static com.example.abyss.life.Sculpt.ball;
import static com.example.abyss.life.Sculpt.egg;
import static com.example.abyss.life.Sculpt.hash;
import static com.example.abyss.life.Sculpt.rod;

import com.example.abyss.item.Creature;
import com.example.abyss.life.Figure;
import com.example.abyss.life.Sculpt;

/** Those below the forest, and the two that are everywhere, as somebody would draw them into a book: their own bodies, holding still. */
final class Portraits {

    private Portraits() {
    }

    static Figure of(Creature c) {
        return switch (c) {
            case KNOCKER -> GardenBodies.knocker().figure();
            case RISERS -> risers();
            case SWEEPS -> sweeps();
            case ISLEHOPPER -> GardenBodies.hopper().figure();
            case TUMBLER -> GardenBodies.tumbler().figure();
            case LIMPET -> ThroatBodies.limpet().figure();
            case GLIDER -> ThroatBodies.glider().figure();
            case KITE -> ThroatBodies.kite().figure();
            case NET_SPINNER -> ThroatBodies.spinner().figure();
            case FLOATER -> CloudBodies.floater().figure();
            case LISTENER -> CloudBodies.listener().figure();
            case HEELERS -> CloudBodies.heeler().figure();
            case TRUNDLER -> CloudBodies.trundler().figure();
            case STILTWALKER -> CloudBodies.stilt().figure();
            case SEAMSNAKE -> SplinterBodies.seamsnake().figure();
            case FALSE_SHELF -> SplinterBodies.falseshelf().figure();
            case BORERS -> SplinterBodies.borer().figure();
            case UNDERSWINGER -> CanopyBodies.swinger().figure();
            case PODFALL -> CanopyBodies.podfall().figure();
            case UNDERSHADOW -> CanopyBodies.undershadow().figure();
            case LOGBACK -> SeaBodies.logback().figure();
            case LEAFWHALE -> SeaBodies.leafwhale().figure();
            case SECOND_SHORE -> SeaBodies.eel().figure();
            case OLD_ONE -> SeaBodies.oldone(true).figure();
            case CLIMBERS -> SeaBodies.climber().figure();
            case HOLDFAST -> SeaBodies.lily().figure();
            case VENT_WORMS -> BoilerBodies.ventworms().figure();
            case GLASS_CRAB -> BoilerBodies.crab().figure();
            case KETTLEBACK -> BoilerBodies.kettle().figure();
            default -> throw new IllegalArgumentException("not one of these: " + c);
        };
    }

    /** A handful out of a flock, at every angle of the wing. */
    private static Figure sweeps() {
        Sculpt q = new Sculpt();
        q.joint(0, 0, 0);
        for (int i = 0; i < 30; i++) {
            float x = i * 3.1f - 46 + 7 * hash(i, 1, 3);
            float y = (float) Math.sin(i * 0.24) * 15 + 13 * hash(i, 2, 3);
            float z = 26 * hash(i, 3, 3);
            float up = 4.6f * (float) Math.sin(i * 2.1);
            q.put(egg(x, y, z, 2.6f, 1.2f, 1.2f), Inks.NAVY).put(rod(x - 2, y, z, x - 5, y + 0.4f, z, 0.9f, 0.4f), Inks.NAVY);
            for (int s = -1; s <= 1; s += 2) {
                q.put(rod(x + 0.6f, y + 0.5f, z, x, y + up * 0.7f, z + s * 3.6f, 0.8f, 0.7f), Inks.NAVY).put(rod(x, y + up * 0.7f, z + s * 3.6f, x - 2.4f, y + up, z + s * 7, 0.7f, 0.4f), Inks.NAVY);
            }
        }
        return q.finish(0.7f);
    }

    /** Some of those that rise: bells, darts and chains of beads, most no bigger than a thumb. */
    private static Figure risers() {
        Sculpt q = new Sculpt();
        q.joint(0, 0, 0);
        for (int i = 0; i < 22; i++) {
            float x = 74 * hash(i, 1, 5) - 37;
            float y = i * 3.4f - 37;
            float z = 40 * hash(i, 3, 5) - 20;
            float big = 1.1f + 3.4f * hash(i, 4, 5) * hash(i, 5, 5);
            switch (i % 3) {
                case 0 -> {
                    q.put(egg(x, y, z, big * 1.5f, big * 1.2f, big * 1.5f).where((a, b, c) -> b > y - big * 0.4f), Inks.ICEGLASS);
                    for (int k = -1; k <= 1; k++) {
                        q.put(rod(x + k * big, y - big * 0.4f, z, x + k * big * 0.8f, y - big * 3, z + k, 0.5f, 0.4f), Inks.ICEGLASS);
                    }
                }
                case 1 -> q.put(egg(x, y, z, big * 0.6f, big * 1.6f, big * 0.6f), Inks.CREAM).put(rod(x, y - big, z, x + big, y - big * 2.6f, z, 0.5f, 0.4f), Inks.CREAM);
                default -> {
                    for (int k = 0; k < 4; k++) {
                        q.put(ball(x + (float) Math.sin(k + i) * big * 0.6f, y - k * big * 1.1f, z, Math.max(0.7f, big * (0.75f - k * 0.13f))), Inks.SILKFINE);
                    }
                }
            }
        }
        return q.finish(0.6f);
    }
}
