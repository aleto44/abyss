package com.example.abyss.art;

import com.example.abyss.item.Numbers;
import com.example.abyss.life.Weapon;
import com.example.abyss.world.power.Fell;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** What was cut through and falls comes down on whoever stands there, a trunk or a piece of a wall in one, and rubble stone by stone. It is always there. */
public final class Falling implements Going {

    /** How far from the middle of what falls anybody is looked for. */
    private static final double NEAR = 14;

    private final Field field;
    private final User whose;
    private final Map<Object, Set<Object>> met = new IdentityHashMap<>();
    private final Map<Object, Double> stones = new IdentityHashMap<>();
    private double t;
    private int ticks;

    /** @param whose who cuts things here, and is to blame */
    public Falling(Field field, User whose) {
        this.field = field;
        this.whose = whose;
    }

    @Override
    public boolean tick(float dt) {
        t += dt;
        ticks++;
        List<Fell> all = field.powers().fell();
        if (all.isEmpty()) {
            met.clear();
        }
        for (Fell f : all) {
            Set<Object> done = met.computeIfAbsent(f, k -> Collections.newSetFromMap(new IdentityHashMap<>()));
            for (Being b : field.near(f.x, f.y, f.z, NEAR)) {
                if (b.self() == whose.self() || done.contains(b.self())) {
                    continue; // they feel it themselves
                }
                double most = 0;
                for (double up = 0.15; up <= b.tall(); up += 0.4) {
                    most = Math.max(most, f.strikes(b.x(), b.y() + up, b.z()));
                }
                if (most > Numbers.RUBBLE_FROM) {
                    done.add(b.self());
                    lands(b, whose, (float) (most / Numbers.RUBBLE_FROM * Math.min(1.6, 0.6 + f.weight() * 0.1)));
                }
            }
        }
        if (ticks % 3 == 0 && field.powers().debris().falls()) {
            for (Being b : field.near(whose.x(), whose.y(), whose.z(), 30)) {
                if (b.self() == whose.self() || t - stones.getOrDefault(b.self(), -9.0) < 0.5) {
                    continue;
                }
                float fast = field.powers().debris().strikes(b.x(), b.y(), b.z(), b.wide(), b.tall());
                if (fast > Numbers.RUBBLE_FROM) {
                    stones.put(b.self(), t);
                    lands(b, null, fast / Numbers.RUBBLE_FROM * 0.6f);
                }
            }
            if (stones.size() > 40) {
                stones.values().removeIf(at -> t - at > 1);
            }
        }
        return true;
    }

    private static final float[] DOWN = {0, -1, 0};

    private void lands(Being b, User by, float hard) {
        Field.Met on = field.touch(b.x(), b.y() + b.tall() + 0.7, b.z(), DOWN, b.tall() + 0.7, List.of());
        if (on != null && on.who().self() == b.self()) {
            field.lands(by, new Field.Blow(Weapon.STONE, hard > 1.2f, false, 1, Math.min(4, hard * 1.6f), true), on, b.x(), b.y() + b.tall() + 0.7, b.z(), DOWN, DOWN);
            double away = Math.random() * 6.283;
            b.flings(Math.cos(away) * 1.5 * hard, 0, Math.sin(away) * 1.5 * hard, Math.min(3, hard));
        }
    }

    @Override
    public void show(com.example.abyss.life.Stage stage, double cx, double cy, double cz, double time) {
    }
}
