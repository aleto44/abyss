package com.example.abyss.life;

import com.example.abyss.item.Kind;
import com.example.abyss.item.Numbers;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Every weapon by itself: that it is described, that all its blows can be swung, and that they go as such a thing goes. What is missing is named. */
class WeaponTest {

    private static final float TICK = 1 / 60f;
    /** What is held by a handle and still isn't anything to hit somebody with that would differ from a lump. */
    private static final List<Kind> LUMPS = List.of();

    @Test
    void whatHasAHandleIsDescribed() {
        List<String> missing = new ArrayList<>();
        for (Kind k : Kind.values()) {
            if (Things.of(k).grip() == Things.Grip.HAFT && !k.artifact() && Weapon.of(k) == Weapon.LUMP && !LUMPS.contains(k)) {
                missing.add(k.name());
            }
        }
        assertEquals(List.of(), missing, "held by a handle, but not in life/Weapon: add a line there (docs/engine/adding.md)");
    }

    @Test
    void itsNumbersMakeSense() {
        for (Weapon w : Weapon.values()) {
            assertTrue(w.reach >= 1.7f && w.reach <= 3.7f, w + " reaches " + w.reach);
            assertTrue(w.quick >= 0.35f && w.heavy > w.quick * 1.5f, w + ": a heavy blow takes longer than a quick one");
            assertTrue(Numbers.harm(w.kind) > 0, w + " does something");
            assertTrue(!w.guards() || w.grown() || w.item() != null && Steel.is(w.item().kind()), w + " is held up, so it has to be in the way of something");
            assertTrue(w.ways().length >= 3, w + " has more than one blow");
            assertTrue(w.spares() || w.swung != Cut.Way.BLUNT || w.thrust != Cut.Way.BLUNT, w + " kills or spares");
        }
        assertTrue(Weapon.SPEAR.reach > Weapon.SWORD.reach && Weapon.SWORD.reach > Weapon.KNIFE.reach);
        assertTrue(Weapon.KNIFE.quick < Weapon.SWORD.quick && Weapon.SWORD.quick < Weapon.AXE.quick && Weapon.AXE.quick < Weapon.FLAIL.quick);
    }

    /** Every blow of every weapon, quick and heavy, from the first tick to the last. */
    @Test
    void everyBlowCanBeSwungAndNothingJumps() {
        for (Weapon w : Weapon.values()) {
            for (boolean left : new boolean[]{false, true}) {
                for (float[] way : new float[][]{null, {1, 0}, {-1, 0}, {0, -1}, {0, 1}, {0.7f, -0.7f}, {-0.7f, 0.7f}}) {
                    for (boolean heavy : new boolean[]{false, true}) {
                        String what = w + (heavy ? " heavy " : " quick ") + java.util.Arrays.toString(way);
                        Swing s = new Swing();
                        s.with(w, left);
                        s.draw();
                        if (heavy) {
                            s.hold();
                            for (int i = 0; i < 40; i++) {
                                s.tick(TICK);
                            }
                            s.let(way);
                        } else {
                            s.aim(way);
                        }
                        runs(s, what, true);
                    }
                }
            }
        }
    }

    @Test
    void itIsShovedThrownThrownBackAndHeldUp() {
        for (Weapon w : Weapon.values()) {
            Swing s = new Swing();
            s.with(w, false);
            s.shove();
            runs(s, w + " shoving", false);
            if (w.flies != Weapon.Flies.NOT) {
                s = new Swing();
                s.with(w, false);
                s.pitch();
                for (int i = 0; i < 30; i++) {
                    s.tick(TICK);
                }
                s.let(null);
                runs(s, w + " thrown", false);
            }
            s = new Swing();
            s.with(w, false);
            s.draw();
            s.aim(new float[]{1, 0});
            for (int i = 0; i < 90 && !s.cuts(); i++) {
                s.tick(TICK);
            }
            s.bounces();
            runs(s, w + " thrown back", false);
            if (w.guards()) {
                s = new Swing();
                s.with(w, false);
                s.ward(true);
                for (int i = 0; i < 30; i++) {
                    s.tick(TICK);
                }
                assertTrue(s.wards(), w + " is held up");
                fine(s, w + " held up");
                s.ward(false);
                runs(s, w + " let down", false);
            }
        }
    }

    private static void runs(Swing s, String what, boolean cuts) {
        float[] was = null;
        boolean cut = false;
        int i = 0;
        for (; i < 300 && s.on(); i++) {
            s.tick(TICK);
            cut |= s.cuts();
            float[] p = fine(s, what);
            if (was != null && was[Swing.SHARE] > 0.05f) {
                double far = Math.sqrt(Math.pow(p[0] - was[0], 2) + Math.pow(p[1] - was[1], 2) + Math.pow(p[2] - was[2], 2));
                assertTrue(far < 11, what + ": the hand went " + far + " units in a tick");
            }
            was = p;
        }
        assertTrue(i < 300, what + " never ends");
        assertTrue(cut || !cuts, what + " meets nothing");
    }

    private static float[] fine(Swing s, String what) {
        float[] p = new float[Swing.SIZE];
        s.pose(1, p);
        for (float v : p) {
            assertTrue(Float.isFinite(v), what);
        }
        double n = Math.sqrt(p[Swing.BLADE] * p[Swing.BLADE] + p[Swing.BLADE + 1] * p[Swing.BLADE + 1] + p[Swing.BLADE + 2] * p[Swing.BLADE + 2]);
        assertTrue(p[Swing.SHARE] < 0.02f || Math.abs(n - 1) < 0.02, what + ": it points nowhere, " + n);
        return p;
    }

    /** What each does to each surface: thrown back or not, and felt or not, are two things. */
    @Test
    void whatIsHitAnswersByWhatItIsMadeOf() {
        for (Hide h : Hide.values()) {
            for (Cut.Way way : Cut.Way.values()) {
                for (boolean heavy : new boolean[]{false, true}) {
                    Hide.Answer a = h.answer(way, heavy, 0.5f);
                    String what = way + " on " + h;
                    assertTrue(a.felt() > 0 && a.felt() <= 1, what);
                    assertTrue(!a.bounces() || h.hard(), what + " is thrown back by something soft");
                }
            }
        }
        for (Hide h : new Hide[]{Hide.PLATE, Hide.SHELL}) {
            Hide.Answer hammer = h.answer(Cut.Way.WEIGHT, true, 1);
            assertTrue(hammer.bounces() && hammer.felt() > 0.9f, "a hammer bangs off " + h + " and hurts who is under it");
            assertTrue(h.answer(Cut.Way.EDGE, true, 0).felt() < 0.15f, "a blade doesn't");
            assertTrue(!h.answer(Cut.Way.PICK, false, 1).bounces(), "a pick goes through");
        }
        assertEquals(Hide.Trace.DENT, Hide.PLATE.answer(Cut.Way.WEIGHT, false, 1).trace());
        assertEquals(Hide.Trace.PUNCHED, Hide.PLATE.answer(Cut.Way.PICK, false, 1).trace());
        assertEquals(Hide.Trace.CRACK, Hide.SHELL.answer(Cut.Way.WEIGHT, true, 1).trace());
    }

    @Test
    void aFlickIsTakenAsFarAsTheWeaponGoesThatWay() {
        assertTrue(Weapon.SPEAR.goes(new float[]{0, -1}).stab(), "a spear goes straight, over the hand");
        assertTrue(!Weapon.SPEAR.goes(new float[]{1, 0}).stab(), "but its haft can be swept");
        assertTrue(Weapon.SPEAR.goes(null).stab() && Weapon.KNIFE.goes(null).stab());
        for (Weapon w : new Weapon[]{Weapon.HAMMER, Weapon.AXE, Weapon.PICK, Weapon.FLAIL}) {
            assertTrue(!w.goes(null).stab() && w.goes(null).up() < -0.9f, w + " comes down by itself");
        }
        assertTrue(Weapon.SICKLE.goes(null).left() > 0.8f, "a sickle comes round and in");
    }
}
