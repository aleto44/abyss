package com.example.abyss.mob;

import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.water.Rafts;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** The Old One swims through the floating logs: none of them ever goes through it, and none jumps. */
class PartingTest {

    /** At low tide, when all that floats is drawn together. */
    private static final float LOW = 174;

    @Test
    void theLogsGoAsideForIt() {
        Wilds w = new Wilds(42);
        Home old = w.homes(Layer.OCEANIA).get(Home.Kind.OLDONE).getFirst();
        Roams.Round way = w.pit.dens.roams.of(old.key());
        Rafts rafts = new Rafts(42);
        Parting parting = new Parting(w.pit);
        rafts.wake = parting;
        parting.settle();
        double[] p = new double[4];
        int moved = 0;
        double fastest = 0;
        double deepest = 0;
        String worst = "";
        // A stretch of its way, a good part of a day of it.
        for (double age = 20000; age < 26000; age += 5) {
            way.place(way.along(age), p);
            parting.at(LOW, age);
            List<Rafts.Log> near = new ArrayList<>();
            rafts.floatingNear((float) p[0], (float) p[2], 400, near);
            for (Rafts.Log log : near) {
                Rafts.Log a = rafts.now(log, LOW);
                Rafts.Log b = rafts.now(log, LOW + 0.5f);
                if (!rafts.aside(log, LOW)) {
                    continue;
                }
                moved++;
                double k = Parting.drifts(p[0], p[2], LOW);
                double half = log.length() / 2;
                for (int end = -1; end <= 1; end += 2) { // its ends go fastest
                    double v = Math.hypot(b.x() + b.dirX() * end * half - a.x() - a.dirX() * end * half, b.z() + b.dirZ() * end * half - a.z() - a.dirZ() * end * half) / 0.5;
                    if (v > fastest) {
                        fastest = v;
                        worst = log + " at " + age;
                    }
                }
                for (double s = -half; s <= half; s += 3) {
                    double x = a.x() + a.dirX() * s - p[0] * k;
                    double z = a.z() + a.dirZ() * s - p[2] * k;
                    double ahead = x * Math.cos(p[3]) + z * Math.sin(p[3]);
                    double aside = Math.abs(-x * Math.sin(p[3]) + z * Math.cos(p[3]));
                    deepest = Math.max(deepest, Math.abs(ahead) > 112 ? 0 : SeaBodies.beam((float) ahead) - aside);
                }
            }
        }
        String all = String.format(Locale.ROOT, "%d looks at logs it moves; the fastest end %.1f blocks a second (%s); deepest into it %.1f", moved, fastest, worst, deepest);
        System.out.println(all);
        assertTrue(moved > 50, all);
        assertTrue(fastest < 6, all);
        assertTrue(deepest < 2.5, all);
    }

    private static boolean cross(Rafts.Log a, Rafts.Log b) {
        for (double s = -a.length() / 2; s <= a.length() / 2; s += 2) {
            double x = a.x() + a.dirX() * s - b.x();
            double z = a.z() + a.dirZ() * s - b.z();
            double along = x * b.dirX() + z * b.dirZ();
            if (Math.abs(along) < b.length() / 2 && Math.abs(-x * b.dirZ() + z * b.dirX()) < (a.radius() + b.radius()) * 0.6) {
                return true;
            }
        }
        return false;
    }

    @Test
    void theyDontGoThroughOneAnother() {
        Wilds w = new Wilds(42);
        Home old = w.homes(Layer.OCEANIA).get(Home.Kind.OLDONE).getFirst();
        Roams.Round way = w.pit.dens.roams.of(old.key());
        Rafts rafts = new Rafts(42);
        Parting parting = new Parting(w.pit);
        rafts.wake = parting;
        parting.settle();
        double[] p = new double[4];
        int before = 0;
        int after = 0;
        int looks = 0;
        int moved = 0;
        for (double age = 20000; age < 34000; age += 60) {
            way.place(way.along(age), p);
            parting.at(LOW, age);
            List<Rafts.Log> near = new ArrayList<>();
            rafts.floatingNear((float) p[0], (float) p[2], 330, near);
            looks++;
            for (int i = 0; i < near.size(); i++) {
                Rafts.Log a = rafts.now(near.get(i), LOW);
                moved += rafts.aside(near.get(i), LOW) ? 1 : 0;
                for (int j = 0; j < i; j++) {
                    before += cross(near.get(i), near.get(j)) ? 1 : 0;
                    Rafts.Log b = rafts.now(near.get(j), LOW);
                    if (cross(a, b)) {
                        after++;
                    }
                }
            }
        }
        String all = String.format(Locale.ROOT, "%d looks, %d logs moved, %d pairs in one another as they lie, %d as they are moved", looks, moved, before, after);
        System.out.println(all);
        assertTrue(after <= before + looks / 20, all);
    }
}
