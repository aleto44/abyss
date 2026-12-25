package com.example.abyss.art;

import com.example.abyss.life.Pace;
import com.example.abyss.life.Stage;
import com.example.abyss.light.Lights;

import java.util.ArrayList;
import java.util.List;

/**
 * Everything artifacts have going on in the world just now, whoever set it off. It is stepped and shown from here; what each does is in a class of its own next to this one,
 * made with a {@link Field} and a {@link User}.
 */
public final class Art implements Pace {

    public final Field field;
    private final List<Going> all = new ArrayList<>();
    private final List<Going> later = new ArrayList<>();
    private boolean ticks;
    /** What slows time, of all that; most of the time none. */
    private final List<Going> slows = new ArrayList<>();

    public Art(Field field) {
        this.field = field;
    }

    public <G extends Going> G add(G g) {
        (ticks ? later : all).add(g);
        return g;
    }

    /** Something else that slows time, for as long as it is on this list. */
    public void slows(Going g, boolean does) {
        slows.remove(g);
        if (does) {
            slows.add(g);
        }
    }

    public List<Going> all() {
        return all;
    }

    public void tick(float dt) {
        ticks = true;
        for (int i = all.size() - 1; i >= 0; i--) {
            Going g = all.get(i);
            if (!g.tick(dt)) {
                all.remove(g);
                slows.remove(g);
            }
        }
        ticks = false;
        all.addAll(later);
        later.clear();
    }

    public void show(Stage stage, double cx, double cy, double cz, double time) {
        for (Going g : all) {
            g.show(stage, cx, cy, cz, time);
        }
    }

    public void lights(Lights to) {
        for (Going g : all) {
            g.lights(to);
        }
    }

    /** Whoever has them is somewhere else at a stroke. */
    public void moved() {
        for (Going g : all) {
            g.moved();
        }
    }

    /** Whoever had them is dead: things of theirs that are out there fall, and lie where they are. */
    public void falls() {
        for (Going g : List.copyOf(all)) {
            if (!g.out().isEmpty()) {
                g.ends();
                all.remove(g);
                slows.remove(g);
            }
        }
    }

    /** Whatever is out there comes to an end: the world is saved or left. */
    public void ends() {
        for (Going g : List.copyOf(all)) {
            g.ends();
        }
        all.clear();
        slows.clear();
    }

    @Override
    public float at(Object who, double x, double y, double z, double fast) {
        if (slows.isEmpty()) {
            return 1;
        }
        float k = 1;
        for (Going g : slows) {
            k = Math.min(k, g.pace(who, x, y, z, fast));
        }
        return k;
    }
}
