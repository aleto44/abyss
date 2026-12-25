package com.example.abyss.mob;

import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.throat.ThroatGenerator;
import com.example.abyss.world.gen.throat.Weave;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The nets across the Throat as they stand in the world, and whoever spins them. */
class NetsTest {

    private static final List<Weave> NETS = new ThroatGenerator(42).nets();

    private static Weave net(boolean kept, boolean done) {
        return NETS.stream().filter(w -> w.kept == kept && w.spun < 1 != done).findFirst().orElseThrow();
    }

    private static Wilds at(Weave w) {
        Wilds a = new Wilds(42);
        a.time(12);
        a.one.there = true;
        a.visit(w.kept ? a.homes(Layer.THE_THROAT).get(Home.Kind.NETSPINNER).stream().min(java.util.Comparator.comparingDouble(h -> Math.abs(h.y() - w.rim))).orElseThrow()
                : new Home(99, Home.Kind.LIMPETS, w.x + 1, w.rim + 12, w.z, 0, 99), 25, 2);
        return a;
    }

    /** The same net as the pit knows it: each has its own. */
    private static Weave its(Wilds a, Weave w) {
        return a.pit.nets.at(w.rim - 1);
    }

    private static Spinner spinner(Wilds a) {
        return a.pit.mobs().stream().filter(m -> m instanceof Spinner).map(m -> (Spinner) m).findFirst().orElseThrow();
    }

    @Test
    void thereAreKeptOnesOldOnesAndOnesNotDoneYet() {
        for (long seed : new long[]{42, 7, 1234}) {
            List<Weave> all = new ThroatGenerator(seed).nets();
            assertTrue(all.size() >= 3, "only " + all.size() + " on " + seed);
            for (int i = 1; i < all.size(); i++) {
                assertTrue(all.get(i).highest() < all.get(i - 1).lowest(), "one goes through another on " + seed);
            }
        }
        assertNotNull(net(true, true));
        assertNotNull(net(true, false));
        assertNotNull(net(false, true));
    }

    /** One cut parts a strand from knot to knot, and leaves the others. */
    @Test
    void aStrandIsCutAsAWhole() {
        Wilds a = at(net(true, true));
        Weave w = its(a, net(true, true));
        Weave.Strand s = java.util.Arrays.stream(w.all()).filter(o -> !o.dry() && o.n() == 5 && a.pit.nets.there(w, o)).findFirst().orElseThrow();
        double mx = (s.ax() + s.bx()) / 2;
        double my = (s.ay() + s.by()) / 2;
        double mz = (s.az() + s.bz()) / 2;
        float before = a.pit.nets.whole(w);
        assertTrue(a.pit.nets.strand(mx, my, mz));
        // Somebody hews away the block at its middle.
        assertTrue(a.world.setBlock((int) Math.floor(mx), (int) Math.floor(my), (int) Math.floor(mz), VoxelType.AIR));
        a.run(0.2);
        assertTrue(!a.pit.nets.there(w, s), "it is still there");
        double u = 0.2;
        assertTrue(!a.pit.nets.strand(s.ax() + (s.bx() - s.ax()) * u, s.ay() + (s.by() - s.ay()) * u, s.az() + (s.bz() - s.az()) * u), "its end is still there");
        assertTrue(before - a.pit.nets.whole(w) < 0.004, "and others went with it");
        a.pit.nets.lays(w, s);
        assertTrue(a.pit.nets.there(w, s));
        assertTrue(a.pit.nets.strand(mx, my, mz), "it isn't back");
    }

    /** Every foot it stands on is on a strand or on the rock, whatever it is about. */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void itsFeetAreOnItsStrands(boolean done) {
        Wilds a = at(net(true, done));
        Weave w = its(a, net(true, done));
        a.one.way = Quarry.Way.AIR;
        Spinner s = spinner(a);
        Map<String, Integer> did = new TreeMap<>();
        int few = 0;
        int off = 0;
        int all = 0;
        double went = 0;
        float whole = a.pit.nets.whole(w);
        StringBuilder told = new StringBuilder();
        for (int i = 0; i < 2400; i++) {
            double x = s.x;
            double y = s.y;
            double z = s.z;
            a.run(0.1);
            went += Math.sqrt((s.x - x) * (s.x - x) + (s.y - y) * (s.y - y) + (s.z - z) * (s.z - z));
            did.merge(s.doing() + (s.onNet() ? "" : " off"), 1, Integer::sum);
            if (!s.onNet()) {
                continue;
            }
            all++;
            few += s.stands() < 5 ? 1 : 0;
            if (s.stands() < 5 && few % 40 == 1) {
                told.append(String.format(Locale.ROOT, "%s on %d at %.1f %.1f; ", s.doing(), s.stands(), s.x - w.x, s.z - w.z));
            }
            if (i % 10 == 0 && s.vx * s.vx + s.vz * s.vz < 0.01) {
                for (int k = 0; k < 8; k++) {
                    double[] f = s.feet()[k];
                    double[] h = a.pit.nets.foothold(w, f[0], f[1], f[2], 3);
                    if (h == null || Deep.far(h[0] - f[0], h[1] - f[1], h[2] - f[2]) > 0.6) {
                        off++;
                    }
                }
            }
        }
        System.out.printf(Locale.ROOT, "%s net: %s, went %.0f, whole %.3f -> %.3f, few feet %d of %d, feet off at rest %d. %s%n", done ? "kept" : "new", did, went, whole, a.pit.nets.whole(w), few, all, off, told);
        assertTrue(went > 60, "it hardly moved: " + did);
        assertTrue(few < all * 0.1, "it stands on too little: " + few + " of " + all + " " + told);
        if (!done) {
            assertTrue(a.pit.nets.whole(w) > whole + 0.01, "it didn't get on with its net: " + did);
        }
    }

    private static double[] on(Weave w, Wilds a, Spinner s, double far) {
        for (Weave.Strand o : w.all()) {
            if (!o.dry() && o.length() > 2 && a.pit.nets.there(w, o) && Math.hypot(o.ax() - s.x, o.az() - s.z) > far && Math.hypot(o.ax() - w.x, o.az() - w.z) < 40) {
                return new double[]{(o.ax() + o.bx()) / 2, (o.ay() + o.by()) / 2 - 0.4, (o.az() + o.bz()) / 2};
            }
        }
        throw new IllegalStateException();
    }

    /** However far round it has to turn, straight about too, it never does so in a jump, and it gets there. */
    @Test
    void itTurnsSmoothly() {
        java.util.Random r = new java.util.Random(3);
        for (int n = 0; n < 3000; n++) {
            double[] d = {r.nextGaussian(), n % 3 == 0 ? 0 : r.nextGaussian(), r.nextGaussian()};
            double l = Math.sqrt(d[0] * d[0] + d[1] * d[1] + d[2] * d[2]);
            d = new double[]{d[0] / l, d[1] / l, d[2] / l};
            double off = n % 2 == 0 ? 0 : Math.pow(10, -r.nextInt(6)); // about, or nearly
            double[] to = {-d[0] + off * r.nextGaussian(), -d[1] + off * r.nextGaussian(), -d[2] + off * r.nextGaussian()};
            double tl = Math.sqrt(to[0] * to[0] + to[1] * to[1] + to[2] * to[2]);
            for (int i = 0; i < 70; i++) {
                double[] was = d.clone();
                Stride.turns(d, to[0], to[1], to[2], 0.05);
                double turned = Math.sqrt(Math.pow(d[0] - was[0], 2) + Math.pow(d[1] - was[1], 2) + Math.pow(d[2] - was[2], 2));
                assertTrue(turned < 0.0502, turned + " at once, " + off + " off straight about");
            }
            assertTrue((d[0] * to[0] + d[1] * to[1] + d[2] * to[2]) / tl > 0.999, "it never got round");
        }
    }

    /** Whoever hangs in it: it feels for a moment where that came from, comes, taps them all over, winds them in, bites and goes; and it comes back. */
    @ParameterizedTest
    @ValueSource(ints = {11, 23})
    void itWindsInWhoeverIsInItsNet(int hour) {
        Wilds a = at(net(true, true));
        Weave w = its(a, net(true, true));
        a.time(hour);
        Spinner s = spinner(a);
        for (int i = 0; i < 400 && !s.onNet(); i++) {
            a.run(0.25);
        }
        double[] on = on(w, a, s, 12);
        a.one.x = on[0];
        a.one.y = on[1];
        a.one.z = on[2];
        a.one.vx = 0.001;
        double came = -1;
        double bound = -1;
        double bit = -1;
        StringBuilder told = new StringBuilder();
        for (int i = 0; i < 360 && a.one.hits < 2; i++) {
            a.run(0.25);
            told.append(String.format(Locale.ROOT, "%s %.1f %.2f, ", s.doing(), Math.hypot(s.x - a.one.x, s.z - a.one.z), a.one.silk));
            came = came < 0 && s.doing().equals("FEELS") ? i * 0.25 : came;
            bound = bound < 0 && a.one.silk >= 0.8 ? i * 0.25 : bound;
            bit = bit < 0 && a.one.hits > 0 ? i * 0.25 : bit;
        }
        System.out.printf("came after %.1f s, arms fast after %.1f, bitten after %.1f%n", came, bound, bit);
        assertTrue(came >= 0 && came < 16, "it came after " + came + " s: " + told);
        assertTrue(bound > came + 5, "they had no time: " + told);
        assertTrue(bit > bound, "it never bit: " + told);
        assertEquals(2, a.one.hits, "it never drank: " + told);
        assertTrue(a.one.apart.isEmpty(), a.one.apart.toString());
        // Then it does as it pleases: now it wanders off up the wall and feels nothing of them, now it mends the net, sits by them or goes back to the middle.
        java.util.Map<String, List<Double>> back = new java.util.TreeMap<>();
        double high = 0;
        for (int round = 0; round < 24; round++) {
            a.pit.likes = (round * 5 % 12 + 0.5f) / 12; // each of them in turn, and nothing left to chance
            a.one.silk = 1;
            a.one.struggles = 0;
            List<String> all = List.of("LEAVES", "BIDES", "WANDERS", "MENDS");
            for (int i = 0; i < 600 && (round > 0 && all.contains(s.doing())); i++) {
                a.run(0.25);
            }
            a.one.silk = 1;
            for (int i = 0; i < 400 && !all.contains(s.doing()); i++) {
                a.run(0.25);
            }
            String likes = s.doing();
            a.run(4);
            // They have got half of it off, and pull at the net.
            a.one.silk = 0.5f;
            a.one.struggles = 1;
            double mends = 99;
            for (int i = 0; i < 160 && mends == 99; i++) {
                a.run(0.25);
                high = Math.max(high, likes.equals("WANDERS") ? s.y - w.rim : 0);
                mends = a.one.silk > 0.55f ? i * 0.25 : 99;
            }
            back.computeIfAbsent(likes, k -> new java.util.ArrayList<>()).add(mends);
        }
        System.out.println("[spinner] seconds until it is back to mend: " + back + ", up to " + high + " over the rim");
        assertTrue(high > 4, "it never went up the wall");
        assertEquals(4, back.size(), "it always does the same: " + back);
        assertTrue(back.get("WANDERS").stream().allMatch(t -> t > 20), "up on the wall it felt them: " + back);
        assertTrue(back.get("MENDS").stream().filter(t -> t > 30).count() <= 1, "it mended on and on, or couldn't get back to them: " + back);
        assertTrue(back.get("BIDES").stream().allMatch(t -> t < 6), "it sat by and let them go: " + back);
        assertTrue(back.get("LEAVES").stream().allMatch(t -> t > 1 && t < 16), "from the middle it never came, or at once: " + back);
    }

    /** What only passes by a strand isn't touched by it; what brushes it is held up; and what falls into it or goes on leaning on it is caught. */
    @Test
    void onlyWhatTouchesItSticks() {
        Weave made = net(true, true);
        for (double side : new double[]{0.9, 0.62, 0.42, 0}) {
            Wilds a = at(made);
            Weave w = its(a, made);
            Weave.Strand best = null;
            for (Weave.Strand o : w.all()) {
                if (!o.dry() && o.length() > 2.4 && a.pit.nets.there(w, o) && Math.hypot(o.ax() - w.x, o.az() - w.z) > 30 && Math.hypot(o.ax() - w.x, o.az() - w.z) < 44) {
                    best = o;
                    break;
                }
            }
            // Beside it, outwards, so far from its middle.
            double mx = (best.ax() + best.bx()) / 2;
            double mz = (best.az() + best.bz()) / 2;
            double r = Math.hypot(mx - w.x, mz - w.z);
            double nx = (mx - w.x) / r;
            double nz = (mz - w.z) / r;
            double wide = 0.3 * (Math.abs(nx) + Math.abs(nz)); // how far their body reaches that way
            a.one.x = mx + nx * (side == 0 ? 0 : side - 0.3 + wide);
            a.one.z = mz + nz * (side == 0 ? 0 : side - 0.3 + wide);
            a.one.y = (best.ay() + best.by()) / 2 - 0.9;
            a.run(0.6);
            float soon = a.pit.pace(a.one.x, a.one.y, a.one.z);
            a.one.struggles = 0.2f;
            a.run(4);
            float later = a.pit.pace(a.one.x, a.one.y, a.one.z);
            System.out.printf(Locale.ROOT, "%.2f beside a strand: pace %.2f, and leaning on it %.2f, caught %s%n", side, soon, later, a.pit.held(a.one));
            if (side > 0.6) {
                assertEquals(1, later, "it sticks from " + side + " off");
            } else {
                assertTrue(soon > 0.2 && soon < 0.75, side + ": " + soon);
                assertTrue(later < 0.15 && a.pit.held(a.one), side + ": " + later);
            }
        }
    }

    /** Whoever only twists, and cuts nothing, gets out of it in the end; and doesn't without. */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void aStrandGivesToWhoeverTwists(boolean twists) {
        Wilds a = at(net(true, true));
        Weave w = its(a, net(true, true));
        double[] on = on(w, a, spinner(a), 10);
        a.one.x = on[0];
        a.one.y = on[1];
        a.one.z = on[2];
        a.run(5);
        assertTrue(a.pit.held(a.one));
        a.one.struggles = twists ? 1 : 0;
        double out = -1;
        for (int i = 0; i < 120 && out < 0; i++) {
            a.one.silk = 0; // nobody winds them in meanwhile
            a.run(0.25);
            out = a.pit.held(a.one) ? -1 : i * 0.25;
        }
        System.out.printf("%s: out after %.1f s%n", twists ? "twisting" : "still", out);
        assertTrue(twists ? out > 4 && out < 26 : out < 0, "out after " + out);
    }

    @Test
    void whoeverCutsThemselvesLooseFalls() {
        Wilds a = at(net(true, true));
        Weave w = its(a, net(true, true));
        double[] on = on(w, a, spinner(a), 10);
        a.one.x = on[0];
        a.one.y = on[1];
        a.one.z = on[2];
        a.run(5);
        assertTrue(a.pit.pace(a.one.x, a.one.y, a.one.z) < 0.2, "it doesn't hold");
        for (int i = 0; i < 12; i++) {
            double b = i * Math.PI / 6;
            a.pit.slashes(a.one.x, a.one.y + 1.2, a.one.z, Math.cos(b) * 0.8, -0.6, Math.sin(b) * 0.8, 2.2);
            a.pit.slashes(a.one.x, a.one.y + 1.2, a.one.z, Math.cos(b) * 0.4, -0.917, Math.sin(b) * 0.4, 2.2);
        }
        a.run(0.1);
        assertTrue(!a.pit.held(a.one), "something still holds them");
        a.run(4);
        assertEquals(1, a.pit.pace(a.one.x, a.one.y, a.one.z), "it still hangs on them");
    }

    /** What isn't food is cut out of it. */
    @Test
    void aStoneIsThrownOut() {
        Wilds a = at(net(true, true));
        Weave w = its(a, net(true, true));
        Spinner s = spinner(a);
        double[] on = on(w, a, s, 8);
        a.drop(new Item(Kind.HAMMER), on[0], on[1] + 0.6, on[2], 0, 0, 0);
        for (int i = 0; i < 200 && a.pit.nets.strand(on[0], on[1] + 0.4, on[2]); i++) {
            a.run(0.25);
        }
        assertTrue(!a.pit.nets.strand(on[0], on[1] + 0.4, on[2]), "it left it in there");
    }

    @Test
    void anOldOneTears() {
        Wilds a = at(net(false, true));
        Weave w = its(a, net(false, true));
        Weave.Strand o = java.util.Arrays.stream(w.all()).filter(k -> !k.dry() && a.pit.nets.there(w, k)).findFirst().orElseThrow();
        a.one.x = (o.ax() + o.bx()) / 2;
        a.one.y = o.ay() - 0.5;
        a.one.z = (o.az() + o.bz()) / 2;
        a.one.vx = 0.0001;
        for (int i = 0; i < 60 && a.pit.nets.there(w, o); i++) {
            a.one.vx = i % 2 == 0 ? 0.2 : -0.2;
            a.run(0.1);
        }
        assertTrue(!a.pit.nets.there(w, o), "it held");
    }
}
