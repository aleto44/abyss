package com.example.abyss.mob;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.throat.ThroatGenerator;
import com.example.abyss.world.gen.throat.Weave;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Large birds and the nets across the Throat: they know what those are, and what happens to one that forgets it. */
class SnareTest {

    private static final List<Weave> NETS = new ThroatGenerator(42).nets();

    private static Wilds at(Weave w, double hour) {
        Wilds a = new Wilds(42);
        a.time(hour);
        a.one.there = true;
        a.one.way = Quarry.Way.AIR;
        a.visit(a.homes(Layer.THE_THROAT).get(Home.Kind.NETSPINNER).stream().min(java.util.Comparator.comparingDouble(h -> Math.abs(h.y() - w.rim))).orElseThrow(), 25, 2);
        a.one.y = w.rim + 30;
        return a;
    }

    private static Weave kept() {
        return NETS.stream().filter(w -> w.kept && w.spun >= 1).findFirst().orElseThrow();
    }

    private static Deep put(Wilds a, Home.Kind kind, double up, int slot) {
        Weave w = kept();
        double r = ThroatGenerator.wallAt((int) (w.rim + up), 0.4f + slot) - 1.5;
        Home h = new Home(9000 + slot, kind, Math.cos(0.4 + slot) * r, w.rim + up, Math.sin(0.4 + slot) * r, 0.4 + slot, 77 + slot);
        Deep m = kind == Home.Kind.KITES ? new Kite(a.pit, h, slot) : new Glider(a.pit, h, slot);
        assertTrue(m.place(), "no room for it");
        a.pit.mobs().add(m);
        return m;
    }

    /** Whether they live right over one or right under it, and whichever side their way lies on, they go round it. */
    @ParameterizedTest
    @ValueSource(strings = {"KITES 14", "KITES -26", "GLIDERS 6", "GLIDERS -20"})
    void theyFlyRoundIt(String who) {
        Home.Kind kind = Home.Kind.valueOf(who.split(" ")[0]);
        Weave w = kept();
        Wilds a = at(w, kind == Home.Kind.KITES ? 10 : 21);
        a.breath = kind == Home.Kind.KITES ? 120 : 100; // kites sit out the wind, and gliders the worst of it
        List<Deep> all = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            all.add(put(a, kind, Double.parseDouble(who.split(" ")[1]), i));
        }
        double nearest = 99;
        int flies = 0;
        int over = 0;
        int crossed = 0;
        double[] side = new double[4];
        for (int i = 0; i < 60 * 150; i++) {
            a.run(1 / 60.0);
            for (Deep m : all) {
                double r = Math.hypot(m.x - w.x, m.z - w.z);
                double off = m.y - w.high(m.x, m.z);
                if (r < Weave.FRAME && !m.rests()) {
                    flies++;
                    over += off > 0 ? 1 : 0;
                    nearest = Math.min(nearest, Math.abs(off));
                }
                double s = Math.signum(m.y - w.rim);
                crossed += r > Weave.FRAME && side[m.slot] * s < 0 ? 1 : 0;
                side[m.slot] = r > Weave.FRAME ? s : 0;
                assertTrue(m.snare == null || m.careless > -3, m.doing() + " flew into it at " + m.x + " " + m.y + " " + m.z + ", " + r + " from its middle");
            }
        }
        System.out.printf("[snare] %s: %d%% of the time in the air before the net, %d%% of that over it, %.1f from it at the nearest, past it %d times%n", who, 100 * flies / (4 * 9000), 100 * over / Math.max(1, flies), nearest, crossed);
        assertTrue(flies > 1000, "they hardly flew");
    }

    /** One that comes down through a net hangs in it, beats, and brings the spinner; that winds it in, bites, and leaves it hanging. */
    @ParameterizedTest
    @ValueSource(strings = {"KITES", "GLIDERS"})
    void oneThatFliesIntoItIsWoundIn(String kind) {
        Weave w = kept();
        Wilds a = at(w, 10);
        Deep m = put(a, Home.Kind.valueOf(kind), 14, 0);
        falls(m, w, 15, 4);
        double hung = Double.NaN;
        double wound = Double.NaN;
        double died = Double.NaN;
        double was = 0;
        for (int i = 0; i < 60 * 120 && Double.isNaN(died); i++) {
            m.careless = m.snare == null ? 5 : 0;
            if (m.snare == null) {
                assertTrue(Double.isNaN(hung), "it got away after " + i / 60.0);
                m.vy = -14;
            }
            a.run(1 / 60.0);
            if (m.snare != null) {
                hung = Double.isNaN(hung) ? i / 60.0 : hung;
                assertTrue(m.snare.swathed >= was, "its silk came off");
                assertTrue(Math.abs(m.y - w.high(m.x, m.z)) < 3, "it hangs " + (m.y - w.high(m.x, m.z)) + " over the net");
                was = m.snare.swathed;
                wound = was >= 1 && Double.isNaN(wound) ? i / 60.0 : wound;
            }
            died = m.dead ? i / 60.0 : died;
        }
        System.out.printf("[snare] %s: in the net after %.1f s, wound in after %.1f, dead after %.1f%n", kind, hung, wound, died);
        assertTrue(!Double.isNaN(died), "it lives: hung " + hung + ", wound " + wound);
        double x = m.x;
        a.run(20);
        assertTrue(m.gone() || m.snare != null && Math.abs(m.x - x) < 1.5 && Math.abs(m.y - w.high(m.x, m.z)) < 3, "it fell out of it");
    }

    /** Wherever in the net that is: hardly one gets off before the spinner is there. */
    @ParameterizedTest
    @ValueSource(strings = {"KITES", "GLIDERS"})
    void hardlyOneGetsAway(String kind) {
        Weave w = kept();
        int wound = 0;
        int through = 0;
        StringBuilder all = new StringBuilder();
        for (int n = 0; n < 8; n++) {
            Wilds a = at(w, 10);
            Deep m = put(a, Home.Kind.valueOf(kind), 14, 0);
            double far = 9 + n * 3;
            falls(m, w, Math.cos(n * 2.4) * far, Math.sin(n * 2.4) * far);
            boolean hung = false;
            double fromX = m.x;
            double fromZ = m.z;
            int i = 0;
            for (; i < 60 * 60 && !(hung && m.snare == null) && (m.snare == null || m.snare.swathed < 1); i++) {
                if (m.snare == null) {
                    // Straight down, whatever it would rather do.
                    m.careless = 5;
                    m.x = fromX;
                    m.z = fromZ;
                    m.vx = m.vz = 0;
                    m.vy = -14;
                }
                a.run(1 / 60.0);
                hung |= m.snare != null;
                if (!hung && m.y < w.high(fromX, fromZ) - 1.5) {
                    break;
                }
            }
            wound += m.snare != null && m.snare.swathed >= 1 ? 1 : 0;
            if (!hung) {
                // Through a gap that is wider than it is: then nothing of the net touched it.
                through++;
                assertTrue(m.brushed <= 0, kind + " went through it " + far + " from the middle, and touched it");
            }
            all.append(String.format(" %.0f from the middle: %s after %.0f s,", far, !hung ? "through a gap" : m.snare == null ? "off" : m.snare.swathed >= 1 ? "wound in" : "hangs", i / 60.0));
        }
        System.out.printf("[snare] %s:%s%n", kind, all);
        assertTrue(through <= (kind.equals("KITES") ? 0 : 3), through + " fell through a gap");
        assertTrue(wound >= 6 - through, "only " + wound + " of 8:" + all);
    }

    /** Whoever cuts what holds it sets it free. */
    @Test
    void oneThatIsCutLooseFliesOff() {
        Weave w = kept();
        Wilds a = at(w, 10);
        Deep m = put(a, Home.Kind.KITES, 14, 0);
        falls(m, w, 34, -20);
        for (int i = 0; i < 60 * 6 && m.snare == null; i++) {
            m.careless = 5;
            m.vy = -14;
            a.run(1 / 60.0);
        }
        assertNotNull(m.snare);
        a.pit.nets.clears(m.x, m.y, m.z, 4);
        a.run(1);
        assertEquals(null, m.snare);
        double y = m.y;
        a.run(4);
        assertTrue(m.snare == null && !m.dead && m.wings, "it was caught again");
        assertTrue(Deep.far(m.vx, m.vy, m.vz) > 2, "it doesn't fly");
        assertTrue(m.y > y - 14 || m.y < y, m.y + "");
    }

    private static void falls(Deep m, Weave w, double x, double z) {
        m.x = m.wasX = w.x + x;
        m.z = m.wasZ = w.z + z;
        m.y = m.wasY = w.high(m.x, m.z) + 5;
        m.careless = 5;
        m.loosed();
        m.vy = -14;
    }
}
