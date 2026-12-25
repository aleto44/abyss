package com.example.abyss.life;

import com.example.abyss.item.Creature;

/** How the creatures of the layers are turned in the knowledge book's drawings, so that each shows what it is known by. */
final class Drawn {

    private Drawn() {
    }

    /** The side it shows best. */
    static float yaw(Creature c) {
        return switch (c) {
            case CLIFF_TERN, LAMPMOTH -> 0.6f;
            case SNUFFER, PACKWEARER, FOLLOWER -> 0.65f;
            case STUMP -> 0.35f;
            case MOSS_OX, LEAFWHALE, KNOCKER -> 0.75f;
            case LISTENER -> 0.5f;
            case CURTAIN_CAT, LIMPET, SEAMSNAKE, UNDERSWINGER -> 0.35f;
            case ISLEHOPPER -> 1f;
            case TUMBLER, FLOATER, PODFALL, VENT_WORMS -> 0.4f;
            case GLIDER, KITE, STILTWALKER -> 0.6f;
            case NET_SPINNER, GLASS_CRAB -> 0.5f;
            case FALSE_SHELF -> 0.55f;
            case LOGBACK, TRUNDLER -> 0.7f;
            case SECOND_SHORE -> 0.45f;
            case HOLDFAST -> -0.45f;
            case KETTLEBACK -> 0.8f;
            default -> 0.9f;
        };
    }

    /** How far from above it is seen. */
    static float pitch(Creature c) {
        return switch (c) {
            case STAIRGOAT, MOSS_OX, TUMBLER, STILTWALKER -> 0.2f;
            case CURTAIN_CAT, UNDERSWINGER -> 0.1f;
            case ISLEHOPPER, SEAMSNAKE -> 0.12f;
            case LIMPET, FLOATER, LEAFWHALE -> 0.25f;
            case LISTENER -> 0.7f;
            case GLIDER, KITE, CLIFF_TERN, LAMPMOTH -> 0.75f;
            case NET_SPINNER -> 0.62f;
            case FALSE_SHELF, LOGBACK -> 0.4f;
            case PODFALL -> 0.05f;
            case SECOND_SHORE -> 0.45f;
            case HOLDFAST -> 0.15f;
            case VENT_WORMS -> 0.3f;
            case GLASS_CRAB, TRUNDLER -> 0.35f;
            case KETTLEBACK -> 0.28f;
            default -> 0.2f;
        };
    }
}
