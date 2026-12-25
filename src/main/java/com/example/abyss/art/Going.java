package com.example.abyss.art;

import com.example.abyss.life.Stage;
import com.example.abyss.light.Lights;

/** Something an artifact has going on in the world: a knife that hovers, a line that hangs in the air, a moon on its chain. */
public interface Going {

    /** A step on. False once it is over. */
    boolean tick(float dt);

    /** Shows itself, seen from (cx, cy, cz). */
    default void show(Stage stage, double cx, double cy, double cz, double time) {
    }

    default void lights(Lights to) {
    }

    /** The world is saved or left, or whoever it is of is gone: what becomes of it. After that it isn't ticked any more. */
    default void ends() {
    }

    /** Whoever it is of is somewhere else at a stroke, through a door that leads elsewhere: what is theirs is with them. */
    default void moved() {
    }

    /** What is out there and theirs, to be theirs again when the world is loaded the next time. */
    default java.util.List<com.example.abyss.item.Item> out() {
        return java.util.List.of();
    }

    /** How fast time goes for something somewhere: less than 1 for slower. */
    default float pace(Object who, double x, double y, double z, double fast) {
        return 1;
    }
}
