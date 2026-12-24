package com.example.abyss.mob;

import com.example.abyss.item.Kind;
import com.example.abyss.life.Cut;
import com.example.abyss.life.Strewn;
import com.example.abyss.life.Touch;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What a blade does to a creature, by where it meets it. */
class CutTest {

    private final Arena a = new Arena(-20, 2);
    private final Strewn strewn = new Strewn();

    /** Something that looks along x, with somebody at its left side, a little way off. */
    private Mob put(String kind) {
        a.pit.empty();
        a.pit.put(kind, 0, a.floor, 0, 0, 3);
        a.pit.bold(true);
        while (a.pit.mobs().size() > 1) {
            a.pit.mobs().removeLast();
        }
        a.pit.turn(0, 0);
        a.one.x = 30;
        a.run(0.5);
        return a.pit.mobs().getFirst();
    }

    /** A blow along z at a place on it, counted from where it stands: ahead and up. */
    private Cut cuts(Mob m, double ahead, double up, boolean heavy, boolean stab) {
        double x = m.x + ahead;
        double y = m.y + up;
        double z = m.z - 2.5;
        Pit.Met met = a.pit.touch(x, y, z, 0, 0, 1, 4, Set.of());
        assertNotNull(met, () -> "nothing there: " + m.x + " " + m.y + " " + m.z + " yaw " + m.yaw + " solid " + m.solid() + " gone " + m.gone() + " floor " + a.floor + " dead " + m.dead + " hurt " + m.hurt);
        Cut c = new Cut(Kind.SWORD, heavy, stab, 1, stab ? new float[]{0, 0, 1} : new float[]{1, 0, 0}, new float[]{0, 0, 1}, x, y, z, met.spot(), strewn);
        a.pit.cut(met, c, a.one);
        return c;
    }

    @Test
    void aHeavyCutTakesALegOffAndItGoesOnWithThree() {
        Mob cat = put("CAT");
        float hurt = cat.hurt;
        Cut c = cuts(cat, 0.5, 0.22, true, false);
        assertTrue(c.severed);
        assertFalse(cat.dead, "nothing dies of a leg");
        assertTrue(cat.hurt > hurt);
        assertTrue(cat.lame() < 0.5f && cat.lame() > 0.1f);
        assertEquals(1, strewn.pieces());
        double x = cat.x;
        double z = cat.z;
        a.run(2);
        double far = Math.hypot(cat.x - x, cat.z - z);
        assertTrue(far > 2 && far < 9, "it gets away, but slowly: " + far);
    }

    @Test
    void aQuickCutOrAStabNeverTakesAnythingOff() {
        Mob cat = put("CAT");
        assertFalse(cuts(cat, 0.5, 0.22, false, false).severed);
        cat = put("CAT");
        assertFalse(cuts(cat, 0.5, 0.22, true, true).severed);
        assertEquals(0, strewn.pieces());
    }

    @Test
    void anOxsLegIsThick() {
        Mob ox = put("OXEN");
        double at = ox.pose(ox.x, ox.y, ox.z, 1).where(Bodies.LEG + 1, 0, 0, 0)[0];
        float[] foot = ((Beast) ox).soles()[0];
        double ahead = foot[2] * ((Beast) ox).scale;
        assertFalse(cuts(ox, ahead, 0.3, true, false).severed, "one isn't enough");
        assertTrue(Double.isFinite(at));
    }

    /** A blow with anything on one piece of it, wherever that is. */
    private Cut lands(Mob m, Kind with, int joint, float[] at, boolean heavy) {
        Cut c = new Cut(with, heavy, false, 1, new float[]{1, 0, 0}, new float[]{0, 0, 1}, m.x, m.y + 0.5, m.z, new Touch.Spot(joint, 1, at[0], at[1], at[2]), strewn);
        a.pit.cut(new Pit.Met(m, c.spot), c, a.one);
        return c;
    }

    @Test
    void aShellThrowsABladeBackButNotAHammerOrAPick() {
        float[] claw = {14, 15, 22};
        float all = 0;
        for (Kind k : new Kind[]{Kind.SWORD, Kind.SPEAR, Kind.AXE, Kind.HAMMER, Kind.PICK}) {
            Mob crab = put("PACKWEARER");
            float hurt = crab.hurt;
            Cut c = lands(crab, k, Bodies.CLAW + 1, claw, false);
            assertEquals(k != Kind.HAMMER && k != Kind.PICK, c.glanced, k + " bounces");
            assertFalse(c.severed);
            float felt = (crab.hurt - hurt) / com.example.abyss.item.Numbers.harm(k);
            assertTrue(c.glanced ? felt < 0.6f : felt > 0.9f, k + " is felt: " + felt);
            all += felt;
        }
        assertTrue(all > 0);
        assertTrue(lands(put("PACKWEARER"), Kind.SWORD, Bodies.CRAB_LEG + 1, new float[]{19, 12, 8}, true).severed, "its legs are thin");
        Mob crab = put("PACKWEARER");
        lands(crab, Kind.SWORD, Bodies.PACK, new float[]{0, 25, -14}, true);
        assertFalse(crab.flesh != null && crab.flesh.marked(), "a pack doesn't bleed");
    }

    @Test
    void whatIsDeadComesApartAndBleedsLessAndLess() {
        Mob cat = put("CAT");
        for (int i = 0; i < 9 && !cat.dead; i++) {
            cuts(cat, 0, 0.75, true, false);
        }
        assertTrue(cat.dead);
        int bled = bleeds(cat);
        assertTrue(bled >= 10, "as if it lived: " + bled);
        cat.diedAt -= 100;
        int later = bleeds(cat);
        assertTrue(later > 0 && later < bled, "less: " + later);
        cat.diedAt -= 300;
        assertEquals(0, bleeds(cat), "and in the end not at all");
        int pieces = strewn.pieces();
        float hurt = cat.hurt;
        assertTrue(lands(cat, Kind.AXE, Bodies.LEG, new float[]{4, 14, 8}, false).severed, "a whole leg");
        assertTrue(cat.flesh.gone(Bodies.LEG) && cat.flesh.gone(Bodies.LEG + 1));
        assertTrue(lands(cat, Kind.SWORD, Bodies.HEAD, new float[]{0, 20, 20}, true).severed, "and the head");
        assertFalse(lands(cat, Kind.SPEAR, Bodies.LEG + 3, new float[]{-4, 5, 8}, true).severed, "but not with a spear");
        assertEquals(pieces + 2, strewn.pieces());
        assertEquals(hurt, cat.hurt, 1e-6f, "it feels nothing");
    }

    private int bleeds(Mob m) {
        int before = strewn.drops();
        lands(m, Kind.SWORD, Bodies.BODY, new float[]{0, 20, 0}, true);
        return strewn.drops() - before;
    }

    @Test
    void itFallsTheWayTheBlowWentAndLiesOnTheGround() {
        Mob cat = put("CAT");
        for (int i = 0; i < 9 && !cat.dead; i++) {
            cuts(cat, 0, 0.75, true, false);
        }
        assertTrue(cat.dead);
        a.run(2);
        Rig r = cat.pose(cat.x, cat.y, cat.z, 1);
        assertTrue(r.at[0].y > 0.1f, "its middle is over the ground: " + r.at[0].y);
    }
}
