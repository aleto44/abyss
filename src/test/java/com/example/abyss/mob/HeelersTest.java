package com.example.abyss.mob;

import com.example.abyss.world.gen.Layer;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A pack of heelers on its own ground by its own gorge: what they do to what they live on, and to somebody who comes there. */
class HeelersTest {

    private static List<Home> packs(Wilds w) {
        return w.homes(Layer.CLOUD_FLOOR).get(Home.Kind.HEELERS);
    }

    private static Home prey(Wilds w, Home pack) {
        return w.homes(Layer.CLOUD_FLOOR).get(Home.Kind.TRUNDLERS).stream().filter(h -> Math.hypot(h.x() - pack.x(), h.z() - pack.z()) < 50).findFirst().orElse(null);
    }

    @Test
    void whatTheyLiveOnIsNeverFar() {
        Wilds w = new Wilds(42);
        List<Home> packs = packs(w);
        long with = packs.stream().filter(p -> prey(w, p) != null).count();
        assertTrue(with > packs.size() * 0.7, with + " of " + packs.size() + " have trundlers by them");
    }

    private static Heeler lead(Wilds w, Home pack) {
        return (Heeler) w.pit.mobs().stream().filter(m -> m instanceof Heeler && m.home.key() == pack.key() && !m.dead).findFirst().orElseThrow();
    }

    /** Hungry, they get one, roll it off the edge, and go down after it to eat. */
    @Test
    void theyRollATrundlerIntoTheGorge() {
        int over = 0;
        int eaten = 0;
        int tried = 0;
        StringBuilder told = new StringBuilder();
        Wilds first = new Wilds(42);
        for (Home pack : packs(first).stream().filter(p -> prey(first, p) != null).limit(6).toList()) {
            Wilds w = new Wilds(42);
            Home of = prey(w, pack);
            w.time(12);
            w.visit(new Home(of.key(), of.kind(), (of.x() + pack.x()) / 2, pack.y() + 14, (of.z() + pack.z()) / 2, 0, of.seed()), 0, 1);
            w.one.there = false;
            w.homes(Layer.CLOUD_FLOOR);
            tried++;
            for (Mob m : w.pit.mobs()) {
                if (m instanceof Heeler h && m.home.key() == pack.key()) {
                    h.food = 0.2f;
                }
            }
            boolean fell = false;
            boolean ate = false;
            Map<String, Integer> did = new TreeMap<>();
            for (int i = 0; i < 700 && !ate; i++) {
                w.run(0.25);
                for (Mob m : w.pit.mobs()) {
                    fell |= m instanceof Trundler && m.dead;
                    if (m instanceof Heeler && m.home.key() == pack.key()) {
                        did.merge(m.doing(), 1, Integer::sum);
                        ate |= fell && m.doing().equals("EATS") && m.y < pack.y() - 10 && !m.falls && m instanceof Deep d && d.prey != null && d.far(d.prey) < 3.5;
                    }
                }
            }
            over += fell ? 1 : 0;
            eaten += ate ? 1 : 0;
            told.append(String.format(Locale.ROOT, "%.0f %.0f %.0f: over %b, eaten %b, %s%n", pack.x(), pack.y(), pack.z(), fell, ate, did));
        }
        System.out.println(told);
        assertTrue(over >= tried * 0.5, over + " of " + tried + "\n" + told);
        assertTrue(eaten >= over * 0.5, eaten + " of " + over + " were eaten\n" + told);
    }

    /** @param goes whether they go where the pack wants them */
    private static float[] met(Home pack, boolean goes, StringBuilder told) {
        Wilds w = new Wilds(42);
        w.time(12);
        packs(w);
        w.visit(pack, 0, 1);
        double g = com.example.abyss.life.Footing.ground(w.world, pack.x(), pack.y(), pack.z(), 4, 4);
        w.one.x = pack.x();
        w.one.y = Double.isNaN(g) ? pack.y() : g;
        w.one.z = pack.z();
        w.one.way = Quarry.Way.GROUND;
        double c = Math.cos(pack.along());
        double s = Math.sin(pack.along());
        float at30 = 0;
        int i = 0;
        for (; i < 240 && w.one.hurt < 8; i++) {
            if (goes) {
                double nx = w.one.x + c * 0.4;
                double nz = w.one.z + s * 0.4;
                double n = com.example.abyss.life.Footing.ground(w.world, nx, w.one.y, nz, 1, 1);
                w.one.vx = w.one.vz = 0;
                if (i > 20 && !Double.isNaN(n) && Math.hypot(nx - pack.x(), nz - pack.z()) < 12) {
                    w.one.vx = c * 1.6;
                    w.one.vz = s * 1.6;
                    w.one.y = n;
                }
            }
            w.run(0.25);
            at30 = i == 120 ? w.one.hurt : at30;
        }
        told.append(String.format(Locale.ROOT, "goes %b: hurt %.1f after 30 s, %.1f by %d hits after %.0f s%n", goes, at30, w.one.hurt, w.one.hits, i * 0.25));
        assertTrue(w.one.apart.isEmpty(), w.one.apart.toString());
        return new float[]{at30, w.one.hurt};
    }

    /** They aren't only a nuisance: whoever stands there is badly hurt before the minute is out. */
    @Test
    void whoeverWontGoIsHurt() {
        Home pack = packs(new Wilds(42)).get(2);
        StringBuilder told = new StringBuilder();
        float[] stood = met(pack, false, told);
        float[] went = met(pack, true, told);
        System.out.println(told);
        assertTrue(stood[1] >= 4, told.toString());
        assertTrue(stood[0] < 6, "that was too quick: " + told);
        assertTrue(went[0] <= stood[0], told.toString());
    }

    /** One that is hurt keeps off, one that is killed ends it. */
    @Test
    void killingOneEndsIt() {
        Wilds w = new Wilds(42);
        w.time(12);
        Home pack = packs(w).get(2);
        w.visit(pack, 0, 1);
        double g = com.example.abyss.life.Footing.ground(w.world, pack.x(), pack.y(), pack.z(), 4, 4);
        w.one.y = Double.isNaN(g) ? pack.y() : g;
        w.one.way = Quarry.Way.GROUND;
        w.run(20);
        List<Mob> all = w.pit.mobs().stream().filter(m -> m instanceof Heeler && m.home.key() == pack.key()).toList();
        all.getLast().hurt(20, 1, 0, w.one);
        w.run(1);
        assertTrue(all.stream().filter(m -> !m.dead).noneMatch(m -> m.doing().equals("FLEES")), "they ran for one blow");
        all.getLast().hurt(200, 1, 0, w.one);
        w.run(1);
        assertEquals(all.size() - 1, all.stream().filter(m -> m.doing().equals("FLEES") && !m.dead).count());
    }
}
