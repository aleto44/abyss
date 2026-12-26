package com.example.abyss.play;

import com.example.abyss.delve.Careers;
import com.example.abyss.delve.Life;
import com.example.abyss.delve.Terrain;
import com.example.abyss.delve.Who;
import com.example.abyss.entity.Player;
import com.example.abyss.item.Bag;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Numbers;
import com.example.abyss.life.Person;
import com.example.abyss.world.gen.Layer;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Lives become the delvers one meets, and go on from whatever came of that. */
class LivesTest extends Floor {

    private Life some(Predicate<Life> which) {
        return play.others.careers().all().stream().filter(l -> !l.dead() && !l.home() && which.test(l)).findFirst().orElseThrow();
    }

    private Other near(Life l) {
        return play.others.near(l, new double[]{player.x + 6, Y, player.z});
    }

    private void hours(double h) {
        Careers c = play.others.careers();
        c.until(Careers.hour(air.now() / com.example.abyss.world.air.Day.HOUR) + h);
    }

    @Test
    void whoStandsThereIsWhoTheyWereInTheirLife() {
        Life l = some(k -> k.rank() > 2 && !k.grown().isEmpty());
        Other o = near(l);
        Person p = o.self.person();
        assertEquals(l.name, p.name());
        assertEquals(l.rank(), p.delver());
        assertEquals(l.hooks().stream().map(Item::kind).toList(), p.hooks().stream().map(Item::kind).toList());
        l.grown().forEach((k, g) -> assertEquals(g, o.self.grown(k), 0.01, k.label));
        for (Kind k : l.sells()) {
            assertTrue(folk.pockets(p).has(k), () -> k.label + " isn't in their bag");
        }
    }

    @Test
    void timeStandsStillForWhoeverIsNearAndWhatIsTakenOffThemIsGone() {
        Life l = some(k -> k.rank() > 1);
        int told = l.story().size();
        Other o = near(l);
        int steps = l.steps();
        hours(300);
        assertEquals(steps, l.steps(), "something happened to them out of nowhere");
        assertEquals(told, l.story().size());
        o.self.person().hooks().removeIf(i -> i.kind() != Kind.LAMP);
        play.others.leaves(o);
        assertEquals(List.of(Kind.LAMP), l.hooks().stream().map(Item::kind).distinct().toList());
        hours(400);
        assertTrue(l.steps() > steps, "nothing goes on for them any more");
    }

    @Test
    void whoIsKilledIsDeadForGoodAndLiesThere() {
        Life l = some(k -> k.rank() < 2);
        Other o = near(l);
        for (int i = 0; i < 20 && !o.self.person().dead(); i++) {
            folk.strike(town, o.self.person(), 90, 1, 0);
        }
        run(0.2);
        List<Kind> had = o.self.person().hooks().stream().map(Item::kind).toList();
        play.others.leaves(o);
        assertTrue(l.dead());
        assertTrue(l.story().getLast().what().contains("killed by you"), () -> l.story().getLast().what());
        hours(500);
        Other again = near(l);
        assertTrue(again.self.person().dead());
        assertEquals(had, again.self.person().hooks().stream().map(Item::kind).toList());
    }

    @Test
    void helpMakesAFriendAndAnAttackLosesOne() {
        Life wary = some(k -> k.temper == Who.Temper.WARY);
        Other o = near(wary);
        o.past.helped = true;
        play.others.leaves(o);
        assertEquals(Who.Temper.FRIEND, wary.temper);
        Life friend = some(k -> k.temper == Who.Temper.FRIEND && k != wary);
        Other f = near(friend);
        f.past.unasked = true;
        play.others.leaves(f);
        assertEquals(Who.Temper.WARY, friend.temper);
    }

    @Test
    void whoStandsThereWhenItIsSavedStandsThereWhenItIsLoaded() throws IOException {
        Life l = some(k -> k.rank() > 0);
        near(l).past.met = true;
        hours(200); // long enough for something to be overdue
        double now = 200 + air.now() / com.example.abyss.world.air.Day.HOUR;
        play.others.read(new DataInputStream(new ByteArrayInputStream(saved())));
        Careers c = play.others.careers();
        c.until(Careers.hour(now + 1));
        Life again = c.all().stream().filter(k -> k.name.equals(l.name) && k.dice == l.dice).findFirst().orElseThrow();
        assertEquals(l.steps(), again.steps());
    }

    @Test
    void theirLivesAreKeptWhetherTheyAreReadBeforeThePeopleComeOrAfter() throws IOException {
        Life l = some(k -> k.rank() > 0);
        play.others.careers().killed(l);
        byte[] saved = saved();
        Play early = new Play(world, new Player(0, 0, 0), air, powers, SEED);
        try {
            ByteArrayOutputStream nobody = new ByteArrayOutputStream();
            early.others.write(new DataOutputStream(nobody));
            early.others.read(new DataInputStream(new ByteArrayInputStream(nobody.toByteArray())));
            early.others.read(new DataInputStream(new ByteArrayInputStream(saved)));
            early.others.arrive(SEED);
            assertTrue(early.others.careers().all().stream().anyMatch(k -> k.dead() && k.name.equals(l.name) && k.dice == l.dice), "they are other people now");
        } finally {
            early.finds.close();
        }
    }

    @Test
    void whoWasHelpedAndThenAttackedStaysWary() throws IOException {
        Life wary = some(k -> k.temper == Who.Temper.WARY);
        Other o = near(wary);
        o.past.helped = true;
        saved();
        assertEquals(Who.Temper.FRIEND, wary.temper);
        o.past.unasked = true;
        for (int i = 0; i < 3; i++) {
            saved();
            assertEquals(Who.Temper.WARY, wary.temper);
        }
    }

    @Test
    void whatTheyTellIsWhatTheySawThemselvesAndMostlyThatIsNothing() {
        int none = 0;
        int all = 0;
        java.util.Set<String> some = new java.util.TreeSet<>();
        for (int seed = 0; seed < 12; seed++) {
            Careers c = Careers.of(seed);
            for (Life l : c.all()) {
                if (l.dead() || l.temper == Who.Temper.ROBBER || l.temper == Who.Temper.FALSE) {
                    continue;
                }
                all++;
                String news = c.news(l, 0);
                none += news == null ? 1 : 0;
                for (int nr = 0; news != null; news = c.news(l, ++nr)) {
                    some.add(news);
                    assertTrue(news.matches("(?s).*\\b(I|me|my)\\b.*"), news);
                }
            }
        }
        System.out.println("NEWS none " + none + " of " + all + "\n" + String.join("\n", some.stream().limit(40).toList()));
        assertTrue(none > all / 2 && none < all, none + " of " + all);
    }

    @Test
    void theirLivesAreSavedAndGoOnTheSameWay() throws IOException {
        Life l = some(k -> k.rank() > 0);
        near(l).past.met = true;
        run(0.2);
        byte[] saved = saved();
        play.others.read(new DataInputStream(new ByteArrayInputStream(saved)));
        assertArrayEquals(saved, savedAlone());
        Careers one = play.others.careers();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        one.write(new DataOutputStream(out));
        Careers two = Careers.read(new DataInputStream(new ByteArrayInputStream(out.toByteArray())));
        one.until(Careers.hour(2000));
        two.until(Careers.hour(2000));
        out.reset();
        one.write(new DataOutputStream(out));
        ByteArrayOutputStream other = new ByteArrayOutputStream();
        two.write(new DataOutputStream(other));
        assertArrayEquals(out.toByteArray(), other.toByteArray());
    }

    private byte[] saved() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        play.others.write(new DataOutputStream(out));
        return out.toByteArray();
    }

    /** With nobody near, who would change what is written. */
    private byte[] savedAlone() throws IOException {
        List<Other> were = List.copyOf(play.others.near);
        play.others.near.clear();
        byte[] b = saved();
        play.others.near.addAll(were);
        return b;
    }

    /** From right across the abyss somebody's light can be seen to move, and whoever goes there finds them where it was; nobody comes out of nothing. */
    @Test
    @org.junit.jupiter.api.Tag("slow")
    void theyGoAboutWhereOneSeesTheirLightFromAfar() throws Exception {
        Terrain land = new Terrain(SEED);
        Player me = new Player(0, 0, 0);
        me.flying = true;
        Play below = new Play(land.world, me, air, powers, SEED);
        below.arrive(folk, SEED);
        try {
            Careers c = below.others.careers();
            me.teleport(0, Layer.FOREST_DEPTHS.getYStart() - 300, 0);
            List<Life> there = List.of();
            for (int i = 0; i < 3000 && (there.isEmpty() || there.stream().anyMatch(l -> below.others.afar(l) == null)); i++) {
                below.others.tick(TICK);
                air.tick(TICK);
                Thread.sleep(5);
                there = c.all().stream().filter(k -> !k.dead() && !k.home() && k.at() == Layer.FOREST_DEPTHS).toList();
            }
            assertTrue(there.size() > 2);
            java.util.Map<Life, double[]> were = new java.util.HashMap<>();
            there.forEach(l -> were.put(l, below.others.afar(l)));
            assertTrue(were.values().stream().allMatch(java.util.Objects::nonNull), "somebody isn't to be seen");
            int[] jumps = {0};
            for (int i = 0; i < 40 * 60; i++) {
                List<double[]> before = there.stream().map(below.others::afar).toList();
                below.others.tick(TICK);
                air.tick(TICK);
                for (int k = 0; k < before.size(); k++) {
                    double[] now = below.others.afar(there.get(k));
                    jumps[0] += now != null && before.get(k) != null && Math.hypot(now[0] - before.get(k)[0], now[2] - before.get(k)[2]) > 0.2 ? 1 : 0;
                }
            }
            assertTrue(jumps[0] < 3, "they jump: " + jumps[0]); // now and then one has gone on somewhere else, far from here
            List<Life> all = there.stream().filter(k -> below.others.afar(k) != null).toList();
            long moved = all.stream().filter(l -> Math.hypot(below.others.afar(l)[0] - were.get(l)[0], below.others.afar(l)[2] - were.get(l)[2]) > 4).count();
            System.out.println("AFAR " + moved + " of " + all.size() + " have moved");
            assertTrue(moved * 2 >= all.size(), moved + " of " + all.size() + " go anywhere");
            Life l = all.stream().max(java.util.Comparator.comparingDouble(k -> Math.hypot(below.others.afar(k)[0], below.others.afar(k)[2]))).orElseThrow();
            double[] at = below.others.afar(l);
            land.round(at[0], at[1], at[2], 2, 2, 2);
            me.teleport(at[0] + 80, at[1] + 10, at[2]);
            for (int i = 0; i < 300 && below.others.near.stream().noneMatch(n -> n.life == l); i++) {
                double[] a = below.others.afar(l);
                at = a == null ? at : a;
                below.others.tick(TICK);
                air.tick(TICK);
                Thread.sleep(5);
            }
            Other o = below.others.near.stream().filter(n -> n.life == l).findFirst().orElseThrow();
            Person q = o.self.person();
            assertTrue(Math.hypot(q.x() - at[0], q.z() - at[2]) < 3 && Math.abs(q.y() - at[1]) < 3, "they are somewhere else than their light was");
            assertTrue(o.lamp(), "it went out though nobody was seen");
            // One who dies in sight lies where they were, and the world can be saved and loaded after that.
            List<Life> alive = all.stream().filter(k -> k != l && !k.dead() && below.others.afar(k) != null).toList();
            Life dies = alive.getFirst();
            double[] fell = below.others.afar(dies);
            me.teleport(fell[0] + 200, fell[1], fell[2]);
            c.killed(dies);
            for (int i = 0; i < 60; i++) {
                below.others.tick(TICK);
            }
            double[] lies = below.others.afar(dies);
            assertTrue(Math.hypot(lies[0] - fell[0], lies[2] - fell[2]) < 3, "they fell somewhere else");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            below.others.write(new DataOutputStream(out));
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(out.toByteArray()));
            Play loaded = new Play(land.world, new Player(0, 0, 0), air, powers, SEED);
            loaded.others.read(in);
            assertEquals(0, in.available(), "not all of it was read");
            assertTrue(loaded.others.careers().all().stream().anyMatch(k -> k.dead() && k.name.equals(dies.name)));
            loaded.finds.close();
            me.teleport(at[0] + 80, at[1] + 10, at[2]);
            // Things happen to somebody else while one is near: they don't vanish before one's eyes.
            below.others.leaves(o);
            me.teleport(at[0] + 200, at[1] + 10, at[2]);
            for (int i = 0; i < 90; i++) {
                below.others.tick(TICK);
            }
            double[] left = below.others.afar(l);
            c.until(Careers.hour(air.now() / com.example.abyss.world.air.Day.HOUR) + 60);
            for (int i = 0; i < 90; i++) {
                below.others.tick(TICK);
            }
            double[] still = below.others.afar(l);
            assertNotNull(still, "gone before one's eyes");
            assertTrue(Math.hypot(still[0] - left[0], still[2] - left[2]) < 60);
            me.teleport(at[0] + 1500, at[1] + 10, at[2]);
            for (int i = 0; i < 90; i++) {
                below.others.tick(TICK);
            }
            double[] on = below.others.afar(l);
            assertTrue(on == null || Math.hypot(on[0] - left[0], on[2] - left[2]) > 1, "they are still there");
        } finally {
            List.copyOf(below.others.near).forEach(below.others::leaves);
            folk.leave(below.town);
            below.finds.close();
        }
    }

    /** In the abyss as it is: they come when somebody is near, are the same a moment later, and have moved on after days. */
    @Test
    @org.junit.jupiter.api.Tag("slow")
    void oneMeetsThemBelow() throws Exception {
        Terrain land = new Terrain(SEED);
        Player was = player;
        Player me = new Player(0, 0, 0);
        me.flying = true;
        Play below = new Play(land.world, me, air, powers, SEED);
        below.arrive(folk, SEED);
        try {
            List<double[]> spots = com.example.abyss.world.gen.places.Places.of(SEED).spots(Layer.FOREST_DEPTHS, land.generator());
            Careers c = below.others.careers();
            c.until(Careers.hour(air.now() / com.example.abyss.world.air.Day.HOUR));
            Other o = null;
            for (Life l : c.all().stream().filter(k -> !k.dead() && !k.home() && k.at() == Layer.FOREST_DEPTHS).toList()) {
                double[] at = spots.get(Math.floorMod(l.spot(), spots.size()));
                me.teleport(at[0] + 25, at[1] + 10, at[2]);
                land.round(at[0], at[1], at[2], 3, 2, 3);
                for (int i = 0; i < 600 && below.others.near.stream().noneMatch(n -> n.life == l); i++) {
                    below.others.tick(TICK);
                    Thread.sleep(i > 60 ? 10 : 1);
                }
                o = below.others.near.stream().filter(n -> n.life == l).findFirst().orElse(null);
                if (o != null) {
                    break;
                }
            }
            assertNotNull(o, "nobody of theirs came");
            Life l = o.life;
            o.past.met = true;
            double[] stood = {me.x, me.y, me.z};
            me.teleport(stood[0] + 4000, stood[1], stood[2]);
            for (int i = 0; i < 40; i++) {
                below.others.tick(TICK);
            }
            assertTrue(below.others.near.stream().noneMatch(n -> n.life == l), "they are still held");
            me.teleport(stood[0], stood[1], stood[2]);
            for (int i = 0; i < 600 && below.others.near.stream().noneMatch(n -> n.life == l); i++) {
                below.others.tick(TICK);
                Thread.sleep(2);
            }
            assertTrue(below.others.near.stream().anyMatch(n -> n.life == l), "a moment later they are somewhere else");
            me.teleport(stood[0] + 4000, stood[1], stood[2]);
            for (int i = 0; i < 40; i++) {
                below.others.tick(TICK);
            }
            int steps = l.steps();
            c.until(Careers.hour(air.now() / com.example.abyss.world.air.Day.HOUR) + 100);
            assertTrue(l.steps() > steps);
        } finally {
            player = was;
            List.copyOf(below.others.near).forEach(below.others::leaves);
            folk.leave(below.town);
            below.finds.close();
        }
    }
}
