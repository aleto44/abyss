package com.example.abyss.mob;

import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.life.Cut;
import com.example.abyss.life.Flesh;
import com.example.abyss.life.Hide;
import com.example.abyss.life.Strewn;
import com.example.abyss.life.Touch;
import com.example.abyss.life.Weapon;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every creature against every weapon: each piece of it that can be hit is hit with everything there is, quick, heavy and thrust, and each has to be answered. A new
 * creature or weapon is in here by itself; what it lacks is named, and {@code docs/engine/adding.md} says where that is put.
 */
class WeaponInteractionTest {

    private static final String WHERE = " (see \"Adding a creature\" in docs/engine/adding.md)";

    private final Arena a = new Arena(-20, 2);
    private final Strewn strewn = new Strewn();

    private Mob put(Home.Kind kind) {
        a.pit.empty();
        // Some sit on walls, and nowhere else.
        for (int y = 0; y < 9; y++) {
            for (int z = -3; z <= 3; z++) {
                a.world.setBlock(2, a.floor + y, z, kind == Home.Kind.MOTHS ? VoxelType.STONE : VoxelType.AIR);
            }
        }
        a.pit.put(kind.name(), 0, a.floor, 0, 0, 3);
        a.pit.bold(true);
        while (a.pit.mobs().size() > 1) {
            a.pit.mobs().removeLast();
        }
        a.pit.turn(0, 0);
        a.one.x = 30;
        a.run(0.3);
        return a.pit.mobs().getFirst();
    }

    /** One place on every piece of it that a line can meet, from the sides, ahead, behind and above. */
    private Map<Integer, Touch.Spot> pieces(Mob m) {
        Map<Integer, Touch.Spot> out = new TreeMap<>();
        double r = m.reach() + 0.5;
        Rig rig = m.pose(m.x, m.y, m.z, 1);
        double step = Math.max(0.05, r / 30);
        float[][] ways = {{0, 0, 1}, {0, 0, -1}, {1, 0, 0}, {-1, 0, 0}, {0, -1, 0}, {0.6f, -0.5f, 0.6245f}};
        for (float[] w : ways) {
            for (double u = -r; u <= r; u += step) {
                for (double v = -r; v <= r; v += step) {
                    // A net of lines square to the way they go.
                    double[] at = w[1] < -0.9f ? new double[]{u, 0, v} : new double[]{-w[2] * u, v + r / 2, w[0] * u};
                    Touch.Spot s = Touch.of(rig.figure, rig.at, rig.at.length, (float) at[0] - w[0] * 3, (float) at[1] - w[1] * 3, (float) at[2] - w[2] * 3, w[0], w[1], w[2], 6);
                    if (s != null) {
                        out.putIfAbsent(s.joint(), s);
                    }
                }
            }
        }
        return out;
    }

    @ParameterizedTest
    @EnumSource(Home.Kind.class)
    void everyPieceOfItAnswersEveryWeapon(Home.Kind kind) {
        Mob m = put(kind);
        List<String> wrong = new ArrayList<>();
        Map<Integer, Touch.Spot> pieces = pieces(m);
        assertTrue(pieces.size() > 1 || kind == Home.Kind.GLIMS, kind + " can hardly be hit: " + pieces.keySet());
        for (Map.Entry<Integer, Touch.Spot> piece : pieces.entrySet()) {
            Touch.Spot s = piece.getValue();
            Hide hide = m.hide(s);
            if (hide == null) {
                wrong.add("joint " + s.joint() + ": hide() doesn't say what it is made of");
                continue;
            }
            for (Weapon w : Weapon.values()) {
                for (int how = 0; how < 3; how++) {
                    boolean heavy = how == 1;
                    boolean stab = how == 2;
                    String what = kind + ", joint " + s.joint() + " (" + hide + "), " + w + (heavy ? " heavy" : stab ? " thrust" : " quick") + ": ";
                    m.flesh = null;
                    m.dead = false;
                    m.hurt = 0;
                    Cut c = new Cut(w.kind, heavy, stab, 1, stab ? new float[]{0, 0, 1} : new float[]{1, 0, 0}, new float[]{0, 0, 1}, m.x, m.y + 0.3, m.z, s, strewn);
                    try {
                        a.pit.cut(new Pit.Met(m, s), c, a.one);
                    } catch (RuntimeException e) {
                        wrong.add(what + e);
                        continue;
                    }
                    if (c.answer == null) {
                        wrong.add(what + "nothing answered");
                    } else {
                        if (m.hurt <= 0) {
                            wrong.add(what + "nothing is felt");
                        }
                        if (c.answer.trace() != Hide.Trace.NONE && !m.flesh.marked() && !c.severed && !m.dead) {
                            wrong.add(what + "leaves no " + c.answer.trace());
                        }
                        if (c.severed && (c.way != Cut.Way.EDGE && c.way != Cut.Way.AXE && c.way != Cut.Way.KEEN && c.way != Cut.Way.BURN || stab)) {
                            wrong.add(what + "took something off");
                        }
                        if (hide.hard() && c.way == Cut.Way.WEIGHT && !c.glanced) {
                            wrong.add(what + "isn't thrown back");
                        }
                    }
                }
            }
        }
        strewn.clear();
        assertEquals(List.of(), wrong, wrong.size() + " wrong" + WHERE);
    }

    @ParameterizedTest
    @EnumSource(Home.Kind.class)
    void whatComesOffAndWhatItDoesWithoutIsSaid(Home.Kind kind) {
        Mob m = put(kind);
        List<String> wrong = new ArrayList<>();
        int joints = m.pose(0, 0, 0, 1).at.length;
        Map<Integer, Touch.Spot> pieces = pieces(m);
        for (int j : pieces.keySet()) {
            int part = m.part(j);
            if (part < 0 || part >= 24) {
                wrong.add("joint " + j + ": part() says " + part);
            }
            int[] hangs = m.hangs(j);
            if (part >= Hurtable.LEGS && hangs == null) {
                wrong.add("joint " + j + ": a leg or a wing that never comes off, hangs() is null");
            }
            if (hangs != null && (Arrays.stream(hangs).noneMatch(k -> k == j) || Arrays.stream(hangs).anyMatch(k -> k < 0 || k >= joints))) {
                wrong.add("joint " + j + ": hangs() has to name the joint itself and what goes along with it: " + Arrays.toString(hangs));
            }
            if (j != 0 && m.holds(j) < 0 || m.holds(j) >= joints) {
                wrong.add("joint " + j + ": holds() says " + m.holds(j));
            }
        }
        if (Math.abs(m.lame() - 1) > 1e-4) {
            wrong.add("lame() isn't 1 while nothing is wrong with it");
        }
        for (Attack at : m.attacks()) {
            if (at.joint() < 0 || at.joint() >= joints || at.steps() <= 0 || at.name().isBlank() || at.words().isBlank() || at.way() == null || at.stopped() == null) {
                wrong.add("the attack " + at + " isn't whole");
            }
        }
        // It loses a leg, and goes on in its way: standing, lying or running, but somewhere.
        pieces.values().stream().filter(s -> m.part(s.joint()) >= Hurtable.LEGS && !m.hide(s).hard()).findFirst().ifPresent(s -> {
            for (int i = 0; i < 4 && (m.flesh == null || !m.flesh.gone(s.joint())); i++) {
                lands(m, Kind.AXE, s, true);
            }
            if (!m.flesh.gone(s.joint())) {
                wrong.add("joint " + s.joint() + ": four heavy blows with an axe don't take it off");
            }
            if (m.dead) {
                wrong.add("it died of a limb");
            }
            a.run(3);
            if (!Double.isFinite(m.x + m.y + m.z)) {
                wrong.add("without it, it is nowhere");
            }
        });
        strewn.clear();
        assertEquals(List.of(), wrong, kind + WHERE);
    }

    private Cut lands(Mob m, Kind with, Touch.Spot s, boolean heavy) {
        Cut c = new Cut(with, heavy, false, 1, new float[]{1, 0, 0}, new float[]{0, 0, 1}, m.x, m.y + 0.3, m.z, s, strewn);
        if (m.flesh == null) {
            m.flesh = new Flesh();
        }
        a.pit.cut(new Pit.Met(m, s), c, a.one);
        return c;
    }

    /** Whatever they have, a weapon in its way turns it or takes half out of it; without one it lands. */
    @ParameterizedTest
    @EnumSource(Home.Kind.class)
    void aWeaponInItsWayStopsWhatItDoes(Home.Kind kind) {
        for (Attack at : put(kind).attacks()) {
            Mob m = put(kind);
            assertTrue(a.pit.hit(m, a.one, at), kind + " " + at.name() + " lands");
            m = put(kind);
            a.one.ward = new Quarry.Ward(Kind.STAFF, false, strewn);
            assertEquals(at.stopped() == Attack.Stopped.SLOWED, a.pit.hit(m, a.one, at), kind + " " + at.name() + " against a staff");
            m = put(kind);
            a.one.ward = new Quarry.Ward(Kind.SPEAR, true, strewn);
            float before = m.hurt;
            assertFalse(a.pit.hit(m, a.one, at), kind + " " + at.name() + " against a spear that is braced");
            assertTrue(m.hurt > before, kind + " runs onto the point");
            a.one.ward = null;
            m = put(kind);
            m.flesh = new Flesh();
            Mob lost = m;
            if (m.hangs(at.joint()) != null) {
                m.flesh.sever(m.hangs(at.joint()), 0, new float[3], 1, new float[]{0, 1, 0}, false, 1);
                assertFalse(a.pit.hit(lost, a.one, at), kind + " does " + at.name() + " with what is gone");
            }
        }
    }

    /** An ox that ran onto a spear has had enough: it stands dazed, and then it is off. */
    @Test
    void anOxThatRanOntoASpearRunsOff() {
        Mob ox = put(Home.Kind.OXEN);
        a.one.ward = new Quarry.Ward(Kind.SPEAR, true, strewn);
        Attack charge = ox.attacks().stream().filter(b -> b.name().equals("charge")).findFirst().orElseThrow();
        assertFalse(a.pit.hit(ox, a.one, charge));
        double near = Math.hypot(ox.x - a.one.x, ox.z - a.one.z);
        int hits = a.one.hits;
        a.run(5);
        assertTrue(Math.hypot(ox.x - a.one.x, ox.z - a.one.z) > near + 6, "it is still there");
        assertEquals(hits, a.one.hits, "it came again at once");
        a.one.ward = null;
    }

    /** Whichever of the herd is on its way to them already breaks off too. */
    @Test
    void theHerdRunsWithIt() {
        put(Home.Kind.OXEN);
        a.pit.empty();
        a.pit.put("OXEN", 0, a.floor, 0, 0, 3);
        a.pit.bold(false);
        List<Mob> herd = List.copyOf(a.pit.mobs());
        assertTrue(herd.size() > 1);
        Mob first = herd.getFirst();
        a.one.x = first.x - 3;
        a.one.z = first.z;
        a.one.ward = new Quarry.Ward(Kind.SPEAR, true, strewn);
        a.pit.hit(first, a.one, first.attacks().getFirst());
        a.run(5);
        for (Mob m : herd) {
            assertTrue(m.dead || Math.hypot(m.x - a.one.x, m.z - a.one.z) > 7, m.doing() + (m == first ? ", the one that was hit, is there still" : " is there still"));
        }
        a.one.ward = null;
    }

    // ------------------------------------------------------------------ what flies, pushes and stays

    private Pit.Met side(Mob m, double up) {
        Pit.Met met = null;
        for (double ahead = 0; ahead < 0.9 && met == null; ahead += 0.05) {
            met = a.pit.touch(m.x + ahead, m.y + up, m.z - 2.5, 0, 0, 1, 4, Set.of());
        }
        assertNotNull(met, "nothing there");
        return met;
    }

    private Cut flies(Mob m, Kind k, Pit.Met met) {
        Cut c = new Cut(k, k == Kind.SPEAR, true, 1, new float[]{0, 0, 1}, new float[]{0, 0, 1}, m.x, m.y + 0.5, m.z, met.spot(), strewn);
        c.flew = true;
        c.thrown = new Item(k);
        a.pit.cut(met, c, a.one);
        return c;
    }

    @Test
    void anArrowStaysInItAndIsPulledOutOfTheDead() {
        Mob cat = put(Home.Kind.CAT);
        assertTrue(flies(cat, Kind.ARROW, side(cat, 0.75)).stuck);
        assertEquals(1, cat.flesh.stuck());
        a.run(6);
        assertEquals(1, cat.flesh.stuck(), "an arrow stays");
        Mob ox = put(Home.Kind.OXEN);
        assertTrue(flies(ox, Kind.SPEAR, side(ox, 1)).stuck);
        a.run(6);
        assertEquals(0, ox.flesh.stuck(), "a spear is too heavy to stay in something that moves");
        assertTrue(a.lying.all().stream().anyMatch(l -> l.item.kind() == Kind.SPEAR), "and lies there");
    }

    @Test
    void aShellThrowsAnArrowBack() {
        Mob crab = put(Home.Kind.PACKWEARER);
        Touch.Spot shell = new Touch.Spot(Bodies.CLAW + 1, 1, 14, 15, 22);
        Cut c = flies(crab, Kind.ARROW, new Pit.Met(crab, shell));
        assertTrue(c.glanced && !c.stuck);
    }

    @Test
    void aShoveSendsBackWhatWeighsNoMoreThanTheyDo() {
        Mob goat = put(Home.Kind.GOATS);
        double z = goat.z;
        float back = a.pit.shoves(side(goat, 0.5), 0, 1, 1, a.one);
        a.run(0.6);
        assertTrue(goat.z - z > 0.7, "it goes " + (goat.z - z));
        Mob ox = put(Home.Kind.OXEN);
        z = ox.z;
        float more = a.pit.shoves(side(ox, 1), 0, 1, 1, a.one);
        a.run(0.3);
        assertTrue(Math.abs(ox.z - z) < 0.5, "an ox hardly");
        assertTrue(more > back, "whoever pushes that goes back themselves");
    }

    @Test
    void whatWasDoneToItIsKept() throws IOException {
        Mob cat = put(Home.Kind.CAT);
        lands(cat, Kind.SWORD, side(cat, 0.22).spot(), true);
        flies(cat, Kind.ARROW, side(cat, 0.75));
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        cat.flesh.write(new DataOutputStream(out));
        Flesh again = Flesh.read(new DataInputStream(new ByteArrayInputStream(out.toByteArray())));
        assertEquals(cat.flesh.stuck(), again.stuck());
        assertTrue(again.marked());
        for (int j = 0; j < 16; j++) {
            assertEquals(cat.flesh.gone(j), again.gone(j));
        }
        ByteArrayOutputStream pit = new ByteArrayOutputStream();
        a.pit.write(new DataOutputStream(pit));
        a.pit.read(new DataInputStream(new ByteArrayInputStream(pit.toByteArray())));
    }
}
