package com.example.abyss.core;

import com.example.abyss.core.ViewCapture.Kind;
import com.example.abyss.core.ViewCapture.View;
import com.example.abyss.world.air.Breath;
import com.example.abyss.world.gen.dome.DomeGenerator;
import com.example.abyss.world.gen.dome.Islands;
import com.example.abyss.world.water.Drift;
import com.example.abyss.world.water.OceaniaSea;
import com.example.abyss.world.water.Rafts;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Pictures of Oceania's sea at different times of the breath, of what floats on it and what lies under it, and of the Throat while it breathes. Unlike all others, these are
 * taken at their own time of the abyss's clock ({@link #timed}).
 */
final class SeaScenes {

    /** Low tide and high, and a time of the surge. */
    private static final float LOW = 174;
    private static final float HIGH = 24;

    private SeaScenes() {
    }

    /** Whether the wind and the sea are at the view's own time in it. */
    static boolean timed(String name) {
        return name.startsWith("sea-") || name.startsWith("breath-");
    }

    static List<View> views() {
        List<View> out = new ArrayList<>();
        long seed = AbyssGame.SEED;
        DomeGenerator dome = new DomeGenerator(seed);
        float sea = OceaniaSea.LEVEL;
        List<Islands.Island> isles = Islands.of(DomeGenerator.raftSeed(seed));
        Islands.Island bare = isles.stream().filter(i -> !i.holds()).max(Comparator.comparingDouble(Islands.Island::top)).orElseThrow();
        Islands.Island holds = isles.stream().filter(Islands.Island::holds).max(Comparator.comparingDouble(Islands.Island::radius)).orElseThrow();
        for (float t : new float[]{LOW, HIGH}) {
            String when = t == LOW ? "low" : "high";
            look(out, "sea-island-" + when, bare.x() + 66, sea + 9, bare.z() + 40, bare.x(), sea - 3, bare.z(), t);
            look(out, "sea-island-far-" + when, holds.x() + 210, sea + 45, holds.z() + 90, holds.x(), sea - 3, holds.z(), t);
        }
        look(out, "sea-island-on", holds.x() + 12, sea + 1, holds.z() - 13, holds.x() - 5, sea - 3.5, holds.z() + 4, LOW);
        look(out, "sea-island-under", bare.x() + 150, sea - 130, bare.z() + 120, bare.x() + bare.leanX() * 0.6f, sea - 250, bare.z() + bare.leanZ() * 0.6f, 60);
        // The beach: where the tide has been, and what it left.
        double a = 2.1;
        float[] shore = dome.shore(DomeGenerator.BEACH, (float) a);
        for (float t : new float[]{LOW, HIGH}) {
            double r = shore[0] - 0.45 * shore[1];
            double b = a + 0.012;
            look(out, "sea-beach-" + (t == LOW ? "low" : "high"), Math.cos(a) * r, sea + 14, Math.sin(a) * r, Math.cos(b) * (r - 12), sea + 2, Math.sin(b) * (r - 12), t);
        }
        float[] wood = dome.driftwood();
        double w = Math.atan2(wood[2], wood[0]);
        double wr = Math.hypot(wood[0], wood[2]);
        look(out, "sea-driftwood", Math.cos(w - 0.006) * (wr - 6), wood[1] + 9, Math.sin(w - 0.006) * (wr - 6), wood[0], wood[1], wood[2], LOW);
        logs(out, new Rafts(seed), sea);
        // The bed: the mother tree's crown, fallen trees, a drowned grove, and what hangs on the brine.
        float[] c = dome.crownEnd();
        double cx = Math.cos(c[3]);
        double cz = Math.sin(c[3]);
        look(out, "sea-crown-mouth", c[0] - cx * 45 - cz * 40, c[1] + 10, c[2] - cz * 45 + cx * 40, c[0] + cx * 160, c[1] + 20, c[2] + cz * 160, 60);
        look(out, "sea-crown-side", c[0] + cx * 120 - cz * 300, c[1] + 150, c[2] + cz * 120 + cx * 300, c[0] + cx * 280, c[1] + 40, c[2] + cz * 280, 60);
        look(out, "sea-near-crown", c[0] + cx * 210 + cz * 262, c[1] + 40, c[2] + cz * 210 - cx * 262, c[0] + cx * 290 + cz * 150, c[1] + 20, c[2] + cz * 290 - cx * 150, 60);
        look(out, "sea-near-bed", 1535, dome.bedAt(1535, 1935, 2470) + 8, 1935, 1580, dome.bedAt(1580, 1980, 2535) + 3, 1980, 60);
        look(out, "sea-geyser-falls", 210, sea + 20, 60, 40, sea + 70, 0, 26);
        look(out, "sea-crown-inside", c[0] + cx * 400, c[1] - 50, c[2] + cz * 400, c[0] + cx * 200, c[1] + 25, c[2] + cz * 200, 60);
        look(out, "sea-crown-limbs", c[0] + cx * 560 - cz * 230, DomeGenerator.HALOCLINE + 70, c[2] + cz * 560 + cx * 230, c[0] + cx * 420, DomeGenerator.HALOCLINE + 5, c[2] + cz * 420, 60);
        float[] g = dome.grove(0, -2500);
        float ground = dome.bedAt(g[0], g[1], (float) Math.hypot(g[0], g[1]));
        look(out, "sea-grove", g[0] + 190, ground + 60, g[1] + 60, g[0], ground + 90, g[1], 60);
        look(out, "sea-bed", 1500, dome.bedAt(1500, 1900, 2421) + 45, 1900, 1580, dome.bedAt(1580, 1980, 2535) + 6, 1980, 60);
        look(out, "sea-bed-bare", 330, dome.bedAt(330, -330, 467) + 50, -330, 160, dome.bedAt(160, -160, 226), -160, 60);
        float[] hangs = dome.timber();
        look(out, "sea-brine-timber", hangs[0] - 170, DomeGenerator.HALOCLINE + 60, hangs[1] - 90, hangs[0], DomeGenerator.HALOCLINE, hangs[1], 60);
        look(out, "sea-surge", 640, sea + 24, 0, 300, sea, 40, 9 + 13);
        // Just under the surface, which is seen from its edge at the horizon: no bright dots there.
        look(out, "sea-skimming", 1500, sea - 2.7, 1200, 1500 + 100 * Math.cos(13), sea - 14, 1200 + 100 * Math.sin(13), 64.81f);
        // The breath in the Throat: out, the lull, and in.
        look(out, "breath-out", 18, -3300, 6, -14, -3372, 14, 0.12f * Breath.PERIOD);
        look(out, "breath-lull", 18, -3300, 6, -14, -3372, 14, 0.47f * Breath.PERIOD);
        look(out, "breath-in", 18, -3300, 6, -14, -3372, 14, 0.7f * Breath.PERIOD);
        return out;
    }

    /** Driftwood off the southern shore, where the most of it lies together, when the views are taken. */
    static View rafts() {
        float t = 10;
        Rafts rafts = new Rafts(AbyssGame.SEED);
        List<View> out = new ArrayList<>();
        about(out, "oceania-rafts", rafts.now(jam(rafts, -430, -4700, 700), t), 60, 16, 1.2, t, OceaniaSea.LEVEL);
        return out.getFirst();
    }

    /** The log near a place that has the most others round it. */
    private static Rafts.Log jam(Rafts rafts, float x, float z, float within) {
        List<Rafts.Log> all = new ArrayList<>();
        rafts.floatingNear(x, z, within, all);
        return all.stream().max(Comparator.comparingLong(l -> all.stream().filter(o -> Math.hypot(o.x() - l.x(), o.z() - l.z()) < 75).count())).orElseThrow();
    }

    /** Along a foam line, a jam, one with its roots, one that stands, and one of each age from near by. */
    private static void logs(List<View> out, Rafts rafts, float sea) {
        float t = 60;
        List<Rafts.Log> all = new ArrayList<>();
        rafts.floatingNear(0, -2500, 1700, all);
        Rafts.Log most = jam(rafts, 0, -2500, 1700);
        about(out, "sea-jam", rafts.now(most, t), 75, 20, 1.2, t, sea);
        about(out, "sea-line", rafts.now(most, t), 330, 110, 1.5, t, sea);
        for (Drift.Kind kind : Drift.Kind.values()) {
            all.stream().filter(l -> l.looks().kind == kind).min(Comparator.comparingDouble(l -> Math.hypot(l.x(), l.z() + 2500)))
                    .ifPresent(l -> about(out, "sea-" + kind.name().toLowerCase(java.util.Locale.ROOT), rafts.now(l, t), kind == Drift.Kind.UPRIGHT ? 17 : 14 + l.looks().reach * 0.75, 7 + l.looks().reach * 0.12, 1.1, t, sea));
        }
    }

    private static void about(List<View> out, String name, Rafts.Log l, double far, double up, double turn, float t, float sea) {
        double a = l.angle() + turn;
        look(out, name, l.x() + Math.cos(a) * far, sea + up, l.z() + Math.sin(a) * far, l.x(), sea + 1, l.z(), t);
    }

    private static void look(List<View> out, String name, double x, double y, double z, double tx, double ty, double tz, float t) {
        out.add(new View(name, (float) x, (float) y, (float) z, (float) Math.toDegrees(Math.atan2(tz - z, tx - x)),
                (float) Math.toDegrees(Math.atan2(ty - y, Math.hypot(tx - x, tz - z))), Kind.FREE, t));
    }
}
